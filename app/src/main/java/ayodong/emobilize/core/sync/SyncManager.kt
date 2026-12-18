package ayodong.emobilize.core.sync

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ayodong.emobilize.R
import ayodong.emobilize.core.data.local.LocalStore
import ayodong.emobilize.core.data.local.RoomCategoryRepository
import ayodong.emobilize.core.data.local.RoomScheduleRepository
import ayodong.emobilize.core.data.local.RoomTaskRepository
import ayodong.emobilize.core.data.local.SyncedRow
import ayodong.emobilize.core.data.remote.RemoteDataSource
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/** What the app shows about sync. pending counts rows changed on this phone and not yet pushed. */
data class SyncState(
    val signedIn: Boolean = false,
    val online: Boolean = true,
    val running: Boolean = false,
    val failed: Boolean = false,
    val pending: Int = 0,
) {
    val status: SyncStatus
        get() = when {
            !signedIn -> SyncStatus.LocalOnly
            !online -> SyncStatus.Offline
            running -> SyncStatus.Syncing
            failed -> SyncStatus.Failed
            pending > 0 -> SyncStatus.Pending
            else -> SyncStatus.Synced
        }
}

enum class SyncStatus { LocalOnly, Offline, Syncing, Failed, Pending, Synced }

@Composable
fun SyncState.label(): String = when (status) {
    SyncStatus.LocalOnly -> stringResource(R.string.sync_label_local_only)
    SyncStatus.Offline ->
        if (pending > 0) pluralStringResource(R.plurals.sync_label_offline_pending, pending, pending) else stringResource(R.string.sync_label_offline_synced)
    SyncStatus.Syncing -> stringResource(R.string.sync_label_syncing)
    SyncStatus.Failed -> stringResource(R.string.sync_label_failed)
    SyncStatus.Pending -> pluralStringResource(R.plurals.sync_label_pending, pending, pending)
    SyncStatus.Synced -> stringResource(R.string.sync_label_synced)
}

/**
 * Keeps Room and Supabase in step for the signed-in user. Room stays the source of truth, so the
 * app works offline; a sync runs after sign-in, on every local write, and when the network returns.
 * Each sync pulls the rows changed on the server since the last sync (a per-table cursor on
 * server_updated_at), keeps the newer copy of each row by updatedAt, then pushes the dirty local
 * rows that are still newer. Without a signed-in user (guest mode) nothing leaves the phone.
 *
 * Conflicts: last write wins per row, by updatedAt. A delete is a write too (deleted = true), so a
 * newer delete beats an older edit and the other way round. Rows are keyed by (user_id, id) and
 * pushed with upsert, so repeating a sync never duplicates a row. A failed sync retries with backoff,
 * and through WorkManager when the app is closed.
 */
@OptIn(FlowPreview::class)
class SyncManager(
    context: Context,
    private val client: SupabaseClient?,
    private val store: LocalStore,
    private val categories: RoomCategoryRepository,
    private val tasks: RoomTaskRepository,
    private val schedule: RoomScheduleRepository,
) {
    private val requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val prefs: SharedPreferences = context.getSharedPreferences(SyncPrefsName, Context.MODE_PRIVATE)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val work = WorkManager.getInstance(context)
    private val remote = client?.let(::RemoteDataSource)
    private val _state = MutableStateFlow(SyncState(online = connectivity.activeNetwork != null))

    // Room re-counts the unsynced rows whenever one of the three tables changes.
    val state: StateFlow<SyncState> = combine(_state, store.rows.pendingCount()) { state, pending -> state.copy(pending = pending) }
        .stateIn(store.scope, SharingStarted.Eagerly, _state.value)
    private var failures = 0
    private var retry: Job? = null

    /** Email of the signed-in user, or null in guest mode. */
    val email: String? get() = client?.auth?.currentUserOrNull()?.email

    init {
        if (client != null) {
            store.onWrite = ::requestSync
            store.scope.launch {
                // Batches a burst of edits into one sync.
                requests.debounce(1_000).collect {
                    if (syncNow()) failures = 0 else retryLater()
                }
            }
            store.scope.launch {
                client.auth.sessionStatus.collect { status ->
                    val signedIn = status is SessionStatus.Authenticated
                    _state.update { it.copy(signedIn = signedIn) }
                    if (signedIn) requestSync()
                }
            }
            connectivity.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    private var validated = false

                    override fun onAvailable(network: Network) {
                        validated = false
                        _state.update { it.copy(online = true) }
                        requestSync()
                    }

                    // The sync started by onAvailable can fail while Android still checks the
                    // network, so sync again once internet access is confirmed. Online stays tied to
                    // onAvailable: some networks never report validated yet reach Supabase fine.
                    override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                        val nowValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        if (nowValidated && !validated) requestSync()
                        validated = nowValidated
                    }

                    override fun onLost(network: Network) {
                        validated = false
                        _state.update { it.copy(online = false) }
                    }
                },
            )
        }
    }

    fun requestSync() {
        requests.tryEmit(Unit)
    }

    /** Runs one sync and reports whether it worked. SyncWorker calls it too; the store lock keeps the two apart. */
    suspend fun syncNow(): Boolean {
        _state.update { it.copy(running = true) }
        val ok = runCatching { sync() }.onFailure { Log.w(Tag, "Sync failed", it) }.isSuccess
        _state.update { it.copy(running = false, failed = !ok) }
        return ok
    }

    // 30 s, then doubling up to 8 min. Offline, the network callback starts the next sync instead.
    // If the app is closed before then, WorkManager runs SyncWorker once the network is back.
    private fun retryLater() {
        work.enqueueUniqueWork(
            SyncWorkName,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
        failures = minOf(failures + 1, 5)
        retry?.cancel()
        retry = store.scope.launch {
            delay(30_000L shl (failures - 1))
            if (_state.value.online) requestSync()
        }
    }

    /** Waits for the saved session to load, so the first screen can skip sign-in. */
    suspend fun isSignedIn(): Boolean {
        val auth = client?.auth ?: return false
        auth.awaitInitialization()
        return auth.currentUserOrNull() != null
    }

    /**
     * Pushes every unsynced change, then signs out and empties this phone so the next account
     * starts clean. When the changes could not be pushed it returns false and stays signed in,
     * unless [discardUnsynced] is set: then it signs out anyway and the unsynced changes are lost.
     */
    suspend fun signOut(discardUnsynced: Boolean = false): Boolean {
        val auth = client?.auth ?: return true
        if (auth.currentUserOrNull() == null) return true
        store.flush()
        if (!discardUnsynced && runCatching { sync() }.isFailure) return false
        runCatching { auth.signOut() }.onFailure { auth.clearSession() }
        store.lock.withLock {
            store.rows.clearAll()
            prefs.edit().clear().apply()
            reload()
        }
        _state.update { it.copy(failed = false) }
        return true
    }

    private suspend fun sync() {
        val remote = remote ?: return
        val userId = client?.auth?.currentUserOrNull()?.id ?: return
        store.lock.withLock {
            val nowMs = System.currentTimeMillis()
            if (prefs.getString(KeyUserId, null) != userId) {
                prefs.edit().clear().apply()
            }
            val lastWallClock = prefs.getLong(KeyLastSyncWallClock, 0L)
            val fullResync = needsFullResync(lastWallClock, nowMs)
            val rows = store.rows

            merge(
                remote = remote,
                table = "categories",
                userId = userId,
                cursorKey = KeyCursorCategories,
                fullResync = fullResync,
                loadByIds = rows::categoriesByIds,
                loadDirty = rows::dirtyCategories,
                cleanIds = rows::cleanCategoryIds,
                deleteClean = rows::deleteCleanCategories,
                save = rows::saveCategories,
                clean = { it.copy(dirty = false) },
            )
            merge(
                remote = remote,
                table = "tasks",
                userId = userId,
                cursorKey = KeyCursorTasks,
                fullResync = fullResync,
                loadByIds = rows::tasksByIds,
                loadDirty = rows::dirtyTasks,
                cleanIds = rows::cleanTaskIds,
                deleteClean = rows::deleteCleanTasks,
                save = rows::saveTasks,
                clean = { it.copy(dirty = false) },
            )
            merge(
                remote = remote,
                table = "blocks",
                userId = userId,
                cursorKey = KeyCursorBlocks,
                fullResync = fullResync,
                loadByIds = rows::blocksByIds,
                loadDirty = rows::dirtyBlocks,
                cleanIds = rows::cleanBlockIds,
                deleteClean = rows::deleteCleanBlocks,
                save = rows::saveBlocks,
                clean = { it.copy(dirty = false) },
            )

            prefs.edit()
                .putString(KeyUserId, userId)
                .putLong(KeyLastSyncWallClock, nowMs)
                .apply()

            rows.purgeOldTombstones(nowMs - TOMBSTONE_RETENTION_MS)

            // A write queued meanwhile would be hidden by a reload; its own sync reloads later.
            if (store.idle) reload()
        }
    }

    private suspend fun reload() {
        categories.reload()
        tasks.reload()
        schedule.reload()
    }

    private suspend inline fun <reified T : SyncedRow> merge(
        remote: RemoteDataSource,
        table: String,
        userId: String,
        cursorKey: String,
        fullResync: Boolean,
        noinline loadByIds: suspend (List<Long>) -> List<T>,
        loadDirty: suspend () -> List<T>,
        cleanIds: suspend () -> List<Long>,
        noinline deleteClean: suspend (List<Long>) -> Unit,
        save: suspend (List<T>) -> Unit,
        clean: (T) -> T,
    ) {
        val currentCursor = if (fullResync) 0L else prefs.getLong(cursorKey, 0L)
        val fetched = remote.fetch<T>(table, since = currentCursor)
        val localById = chunkedById(fetched.map { it.id }, loadByIds).flatten().associateBy { it.id }
        val plan = planMerge(fetched, localById, loadDirty(), currentCursor)

        if (fullResync) {
            pruneMissing(cleanIds(), plan.remoteIds, deleteClean)
        }
        if (plan.incoming.isNotEmpty()) {
            save(plan.incoming.map(clean))
        }
        if (plan.outgoing.isNotEmpty()) {
            remote.upsert(table, userId, plan.outgoing)
            save(plan.outgoing.map(clean))
        }
        prefs.edit().putLong(cursorKey, plan.nextCursor).apply()
    }

    private companion object {
        const val Tag = "SyncManager"
        const val SyncPrefsName = "emobilize_sync"
        const val SyncWorkName = "sync"
        const val KeyUserId = "user_id"
        const val KeyLastSyncWallClock = "last_sync_wall_clock"
        const val KeyCursorCategories = "cursor_categories"
        const val KeyCursorTasks = "cursor_tasks"
        const val KeyCursorBlocks = "cursor_blocks"
    }
}
