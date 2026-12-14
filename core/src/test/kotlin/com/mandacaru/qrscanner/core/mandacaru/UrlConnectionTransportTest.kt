package com.mandacaru.qrscanner.core.mandacaru

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Runs the real transport against a local server, so its first run is not on a phone. */
class UrlConnectionTransportTest {

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply { start() }

    // The trailing slash checks that it is not doubled before the path.
    private val transport = UrlConnectionTransport("http://127.0.0.1:${server.address.port}/")

    // Written on the server's thread.
    @Volatile private var receivedMethod: String? = null
    @Volatile private var receivedBody: String? = null
    @Volatile private var receivedAuthorization: String? = null

    @AfterTest
    fun stop() {
        server.stop(0)
    }

    private fun answer(path: String, status: Int, body: String = "", headers: Map<String, String> = emptyMap()) {
        server.createContext(path) { exchange ->
            receivedMethod = exchange.requestMethod
            receivedBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            receivedAuthorization = exchange.requestHeaders.getFirst("Authorization")
            headers.forEach { (name, value) -> exchange.responseHeaders.add(name, value) }
            val bytes = body.toByteArray(Charsets.UTF_8)
            // -1 sends no body at all, as a 204 must.
            exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
    }

    @Test
    fun postBodyArrivesAsUtf8() = runTest {
        answer("/qr/scans", 202, """{"scan_id": "s1", "status": "queued"}""")
        val body = """{"url": "https://exemplo.com/promoção"}"""

        val response = transport.send(
            HttpRequest(
                "POST",
                "/qr/scans",
                mapOf("Authorization" to "Bearer t", "Content-Type" to "application/json; charset=utf-8"),
                body,
            ),
        )

        assertEquals("POST", receivedMethod)
        assertEquals(body, receivedBody)
        assertEquals("Bearer t", receivedAuthorization)
        assertEquals(202, response.status)
        assertEquals("""{"scan_id": "s1", "status": "queued"}""", response.body)
    }

    @Test
    fun refusalBodyIsRead() = runTest {
        answer("/qr/scans/s1", 403, """{"detail": "not_allowed"}""")

        val response = transport.send(HttpRequest("GET", "/qr/scans/s1", emptyMap()))

        assertEquals(403, response.status)
        assertEquals("""{"detail": "not_allowed"}""", response.body)
    }

    @Test
    fun noContentGivesAnEmptyBody() = runTest {
        answer("/qr/me", 204)

        val response = transport.send(HttpRequest("DELETE", "/qr/me", emptyMap()))

        assertEquals("DELETE", receivedMethod)
        assertEquals(204, response.status)
        assertEquals("", response.body)
    }

    @Test
    fun retryAfterIsReadable() = runTest {
        answer("/qr/scans/s1", 429, """{"detail": "rate_limited"}""", mapOf("Retry-After" to "30"))

        val response = transport.send(HttpRequest("GET", "/qr/scans/s1", emptyMap()))

        assertEquals("30", response.header("Retry-After"))
        assertEquals(Refusal.RateLimited(30), Refusal.of(response.status, response.body, response.header("Retry-After")))
    }

    @Test
    fun closedPortFailsWithIOException() = runTest {
        val port = ServerSocket(0, 0, InetAddress.getLoopbackAddress()).use { it.localPort }
        val closed = UrlConnectionTransport("http://127.0.0.1:$port")

        assertFailsWith<IOException> { closed.send(HttpRequest("GET", "/qr/me", emptyMap())) }
    }
}
