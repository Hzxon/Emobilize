package ayodong.emobilize.core.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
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

    /** All rows when since is 0, otherwise only those the server changed after since (server_updated_at). */
    suspend inline fun <reified T> fetch(table: String, since: Long = 0L): List<T> =
        if (since <= 0L) {
            client.from(table).select().decodeList<T>()
        } else {
            client.from(table).select { filter { gt("server_updated_at", since) } }.decodeList<T>()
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
