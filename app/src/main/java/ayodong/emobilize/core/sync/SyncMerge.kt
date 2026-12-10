package ayodong.emobilize.core.sync

import ayodong.emobilize.core.data.local.SyncedRow

const val TOMBSTONE_RETENTION_DAYS = 60L
const val TOMBSTONE_RETENTION_MS = TOMBSTONE_RETENTION_DAYS * 24L * 60L * 60L * 1000L

data class MergePlan<T : SyncedRow>(
    val incoming: List<T>,
    val outgoing: List<T>,
    val nextCursor: Long,
    val remoteIds: Set<Long>,
)

fun <T : SyncedRow> planMerge(
    remote: List<T>,
    localById: Map<Long, T>,
    dirtyLocal: List<T>,
    currentCursor: Long,
): MergePlan<T> {
    val incoming = remote.filter { row ->
        localById[row.id].let { it == null || row.updatedAt >= it.updatedAt }
    }
    val taken = incoming.mapTo(HashSet()) { it.id }
    val outgoing = dirtyLocal.filter { it.id !in taken }
    val nextCursor = maxOf(currentCursor, remote.maxOfOrNull { it.serverUpdatedAt } ?: currentCursor)
    val remoteIds = remote.mapTo(HashSet()) { it.id }
    return MergePlan(
        incoming = incoming,
        outgoing = outgoing,
        nextCursor = nextCursor,
        remoteIds = remoteIds,
    )
}

fun needsFullResync(
    lastSyncWallClock: Long,
    nowMs: Long,
    retentionMs: Long = TOMBSTONE_RETENTION_MS,
): Boolean = lastSyncWallClock <= 0L || (nowMs - lastSyncWallClock) > retentionMs

// SQLite on Android 9-11 allows 999 bind variables per statement.
const val MAX_SQL_IDS = 500

suspend fun <R> chunkedById(ids: List<Long>, call: suspend (List<Long>) -> R): List<R> =
    ids.chunked(MAX_SQL_IDS).map { call(it) }

/** After a full pull, deletes the clean local rows the server no longer has. */
suspend fun pruneMissing(cleanIds: List<Long>, remoteIds: Set<Long>, delete: suspend (List<Long>) -> Unit) {
    chunkedById(cleanIds.filterNot { it in remoteIds }, delete)
}
