package ayodong.emobilize.core.data.remote

import ayodong.emobilize.core.data.local.SyncedRow
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * The Supabase tables, and nothing else talks to them. Rows are the same @Serializable classes Room
 * stores (see EmobilizeDatabase.kt): both sides have the same columns, so a separate DTO would be a copy.
 * Row level security limits every call to the signed-in user's rows.
 */
class RemoteDataSource(@PublishedApi internal val client: SupabaseClient) {
    @PublishedApi internal val json = Json { encodeDefaults = true }

    /** All rows when since is 0, otherwise those the server changed after since (server_updated_at), see fetchPages. */
    suspend inline fun <reified T : SyncedRow> fetch(table: String, since: Long = 0L): List<T> =
        fetchPages(since) { afterTs, afterId, limit ->
            client.from(table).select {
                filter {
                    or {
                        gt("server_updated_at", afterTs)
                        and {
                            eq("server_updated_at", afterTs)
                            gt("id", afterId)
                        }
                    }
                }
                order("server_updated_at", Order.ASCENDING)
                order("id", Order.ASCENDING)
                limit(limit.toLong())
            }.decodeList<T>()
        }

    /** Inserts or replaces rows by (user_id, id), so pushing the same row twice never duplicates it. */
    suspend inline fun <reified T> upsert(table: String, userId: String, rows: List<T>) {
        val payload = JsonArray(
            rows.map { row ->
                JsonObject(json.encodeToJsonElement(row).jsonObject + ("user_id" to JsonPrimitive(userId)))
            },
        )
        client.from(table).upsert(payload) { onConflict = "user_id,id" }
    }
}

// Below Supabase's default max_rows (1000): a server cap under the page size would end paging early.
const val SYNC_PAGE_SIZE = 500

// server_updated_at is stamped before commit, so a slow transaction can land behind the cursor.
const val SYNC_OVERLAP_MS = 60_000L

/**
 * Pulls every row changed after since - SYNC_OVERLAP_MS, page by page in (server_updated_at, id)
 * order, until a short page. Paging by key, not offset, so a row edited mid-pull can't shift
 * another row out of the window. Overlapping rows are merged again, which changes nothing.
 */
suspend fun <T : SyncedRow> fetchPages(
    since: Long,
    page: suspend (afterTs: Long, afterId: Long, limit: Int) -> List<T>,
): List<T> {
    val all = mutableListOf<T>()
    var afterTs = since - SYNC_OVERLAP_MS
    var afterId = Long.MIN_VALUE
    do {
        val rows = page(afterTs, afterId, SYNC_PAGE_SIZE)
        all += rows
        rows.lastOrNull()?.let { afterTs = it.serverUpdatedAt; afterId = it.id }
    } while (rows.size == SYNC_PAGE_SIZE)
    return all
}
