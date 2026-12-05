package ayodong.emobilize.core.sync

import ayodong.emobilize.core.data.local.SyncedRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private data class FakeRow(
    override val id: Long,
    override val updatedAt: Long,
    override val serverUpdatedAt: Long = 0L,
    override val deleted: Boolean = false,
    override val dirty: Boolean = false,
) : SyncedRow

class SyncMergeTest {
    @Test
    fun `remote newer or equal overwrites local dirty`() {
        val remote = listOf(
            FakeRow(id = 1L, updatedAt = 200L, serverUpdatedAt = 500L),
            FakeRow(id = 2L, updatedAt = 300L, serverUpdatedAt = 600L),
        )
        val localById = mapOf(
            1L to FakeRow(id = 1L, updatedAt = 100L, dirty = true),
            2L to FakeRow(id = 2L, updatedAt = 300L, dirty = true),
        )
        val dirtyLocal = localById.values.toList()

        val plan = planMerge(remote, localById, dirtyLocal, currentCursor = 100L)

        assertEquals(listOf(1L, 2L), plan.incoming.map { it.id })
        assertTrue(plan.outgoing.isEmpty())
        assertEquals(600L, plan.nextCursor)
        assertEquals(setOf(1L, 2L), plan.remoteIds)
    }

    @Test
    fun `local dirty newer wins over remote and is queued outgoing`() {
        val remote = listOf(
            FakeRow(id = 1L, updatedAt = 150L, serverUpdatedAt = 400L),
        )
        val local = FakeRow(id = 1L, updatedAt = 250L, dirty = true)
        val unsentNew = FakeRow(id = 2L, updatedAt = 260L, dirty = true)

        val plan = planMerge(
            remote = remote,
            localById = mapOf(1L to local),
            dirtyLocal = listOf(local, unsentNew),
            currentCursor = 100L,
        )

        assertTrue(plan.incoming.isEmpty())
        assertEquals(listOf(1L, 2L), plan.outgoing.map { it.id })
        assertEquals(400L, plan.nextCursor)
    }

    @Test
    fun `remote soft delete newer than local is accepted in incoming`() {
        val remote = listOf(
            FakeRow(id = 5L, updatedAt = 500L, serverUpdatedAt = 900L, deleted = true),
        )
        val local = FakeRow(id = 5L, updatedAt = 400L, deleted = false, dirty = false)

        val plan = planMerge(
            remote = remote,
            localById = mapOf(5L to local),
            dirtyLocal = emptyList(),
            currentCursor = 200L,
        )

        assertEquals(1, plan.incoming.size)
        assertTrue(plan.incoming.first().deleted)
        assertEquals(900L, plan.nextCursor)
    }

    @Test
    fun `local soft delete is pushed in outgoing`() {
        val localTombstone = FakeRow(id = 7L, updatedAt = 800L, deleted = true, dirty = true)

        val plan = planMerge(
            remote = emptyList(),
            localById = emptyMap(),
            dirtyLocal = listOf(localTombstone),
            currentCursor = 350L,
        )

        assertTrue(plan.incoming.isEmpty())
        assertEquals(listOf(localTombstone), plan.outgoing)
        assertEquals(350L, plan.nextCursor)
    }

    @Test
    fun `needsFullResync returns true when never synced or past retention window`() {
        val now = 10_000_000_000L
        assertTrue(needsFullResync(lastSyncWallClock = 0L, nowMs = now))
        assertTrue(needsFullResync(lastSyncWallClock = now - TOMBSTONE_RETENTION_MS - 1L, nowMs = now))
        assertFalse(needsFullResync(lastSyncWallClock = now - TOMBSTONE_RETENTION_MS, nowMs = now))
        assertFalse(needsFullResync(lastSyncWallClock = now - 1_000L, nowMs = now))
    }
}
