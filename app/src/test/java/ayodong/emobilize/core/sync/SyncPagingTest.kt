package ayodong.emobilize.core.sync

import ayodong.emobilize.core.data.local.SyncedRow
import ayodong.emobilize.core.data.remote.SYNC_OVERLAP_MS
import ayodong.emobilize.core.data.remote.fetchPages
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private data class Row(
    override val id: Long,
    override val serverUpdatedAt: Long,
    override val updatedAt: Long = 0L,
    override val deleted: Boolean = false,
    override val dirty: Boolean = false,
) : SyncedRow

/** Answers like PostgREST: rows after the (server_updated_at, id) key, ordered, capped at max_rows = 1000. */
private class FakeServer(val rows: List<Row>) {
    val calls = mutableListOf<Int>()

    fun page(afterTs: Long, afterId: Long, limit: Int): List<Row> {
        calls += limit
        return rows
            .filter { it.serverUpdatedAt > afterTs || (it.serverUpdatedAt == afterTs && it.id > afterId) }
            .sortedWith(compareBy({ it.serverUpdatedAt }, { it.id }))
            .take(minOf(limit, 1000))
    }
}

class SyncPagingTest {
    // Many rows share a timestamp, as in one bulk upsert, so paging must break ties by id.
    private val serverRows = (1L..2500L).map { Row(id = it, serverUpdatedAt = 1_000_000L + (it * 7919L % 2500L) / 3L) }

    @Test
    fun `pulls every row of a 2500-row table and cursor ends at the true max`() = runTest {
        val server = FakeServer(serverRows)

        val fetched = fetchPages(since = 0L, page = server::page)

        assertEquals(serverRows.map { it.id }.toSet(), fetched.map { it.id }.toSet())
        assertEquals(serverRows.maxOf { it.serverUpdatedAt }, planMerge(fetched, emptyMap(), emptyList(), 0L).nextCursor)
    }

    @Test
    fun `re-reads rows committed late with a server time before the cursor`() = runTest {
        val cursor = 2_000_000L
        val late = Row(id = 1L, serverUpdatedAt = cursor - SYNC_OVERLAP_MS / 2)

        val fetched = fetchPages(since = cursor, page = FakeServer(listOf(late))::page)

        assertEquals(listOf(late), fetched)
    }

    @Test
    fun `full resync over more than 1000 rows prunes only rows missing on the server`() = runTest {
        val fetched = fetchPages(since = 0L, page = FakeServer(serverRows)::page)
        val plan = planMerge(fetched, emptyMap(), emptyList(), 0L)
        val deleted = mutableListOf<Long>()

        pruneMissing(cleanIds = serverRows.map { it.id } + 9_999L, remoteIds = plan.remoteIds) { deleted += it }

        assertEquals(listOf(9_999L), deleted)
    }

    @Test
    fun `id lists reach Room in chunks of at most 500`() = runTest {
        val chunks = mutableListOf<List<Long>>()

        val result = chunkedById((1L..1200L).toList()) { ids -> chunks += ids; ids }.flatten()
        pruneMissing(cleanIds = (1L..1200L).toList(), remoteIds = emptySet()) { chunks += it }

        assertEquals(listOf(500, 500, 200, 500, 500, 200), chunks.map { it.size })
        assertEquals((1L..1200L).toList(), result)
        assertTrue(chunks.all { it.size <= MAX_SQL_IDS })
    }
}
