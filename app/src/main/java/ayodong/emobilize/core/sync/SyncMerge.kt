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
