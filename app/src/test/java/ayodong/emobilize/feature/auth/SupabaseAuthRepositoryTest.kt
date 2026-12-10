package ayodong.emobilize.feature.auth

import ayodong.emobilize.feature.auth.data.SupabaseAuthRepository
import ayodong.emobilize.feature.auth.domain.AuthError
import ayodong.emobilize.feature.auth.domain.AuthOutcome
import com.sun.net.httpserver.HttpServer
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.createSupabaseClient
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetSocketAddress
import kotlin.time.Duration.Companion.milliseconds

// Runs the real supabase-kt client against a local stub server, so failures that are not
// Supabase auth errors (gateway pages, timeouts) reach the repository the way they do on a phone.
class SupabaseAuthRepositoryTest {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { start() }

    @After
    fun stop() = server.stop(0)

    private fun repository(): SupabaseAuthRepository {
        val client = createSupabaseClient("http://127.0.0.1:${server.address.port}", "test-key") {
            requestTimeout = 300.milliseconds
            install(Auth) { minimalConfig() }
        }
        return SupabaseAuthRepository(client)
    }

    private fun respond(status: Int, delayMs: Long = 0) = server.createContext("/") { exchange ->
        Thread.sleep(delayMs)
        val body = "<html>Bad gateway</html>".toByteArray()
        exchange.sendResponseHeaders(status, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }

    @Test
    fun gatewayErrorIsReportedAsOffline() {
        respond(502)
        val outcome = runBlocking { repository().login("ayu@example.com", "secret1") }
        assertEquals(AuthOutcome.Failure(AuthError.Offline), outcome)
    }

    @Test
    fun timeoutIsReportedAsOffline() {
        respond(200, delayMs = 1_000)
        val outcome = runBlocking { repository().login("ayu@example.com", "secret1") }
        assertEquals(AuthOutcome.Failure(AuthError.Offline), outcome)
    }
}
