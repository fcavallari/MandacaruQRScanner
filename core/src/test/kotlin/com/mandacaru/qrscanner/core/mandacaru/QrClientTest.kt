package com.mandacaru.qrscanner.core.mandacaru

import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.ScanResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrClientTest {

    private val transport = FakeTransport()
    private val tokens = FakeIdTokens()
    private val link = "https://exemplo.com/promo?x=ação&y=a b"

    private fun client(integrity: IntegrityTokenSource? = null, idTokens: IdTokenSource = tokens) =
        QrClient(transport, appVersion = "1.4.0", idTokens = idTokens, integrityTokens = integrity)

    private fun sentUrl(request: HttpRequest) =
        qrJson.parseToJsonElement(request.body!!).jsonObject.getValue("url").jsonPrimitive.content

    @Test
    fun submitSendsTheLinkWithSignInAndAppIdentity() = runTest {
        transport.reply(202, FakeTransport.queued("s1"))
        client().submit(link)

        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertEquals("/qr/scans", request.path)
        assertEquals(link, sentUrl(request))
        assertEquals("Bearer token-1", request.headers["Authorization"])
        assertEquals("MandacaruQRScanner/1.4.0", request.headers["User-Agent"])
        assertTrue(request.headers["Content-Type"]!!.startsWith("application/json"))
        assertNull(request.headers["X-Play-Integrity"])
    }

    @Test
    fun integrityTokenIsBoundToTheExactUrlInTheBody() = runTest {
        transport.reply(202, FakeTransport.queued("s1"))
        val askedHashes = mutableListOf<String>()
        client(integrity = { hash -> askedHashes += hash; "integrity-token" }).submit(link)

        val request = transport.requests.single()
        assertEquals("integrity-token", request.headers["X-Play-Integrity"])
        assertEquals(listOf(requestHash(sentUrl(request))), askedHashes)
    }

    @Test
    fun noIntegrityTokenMeansNoHeader() = runTest {
        transport.reply(202, FakeTransport.queued("s1")).reply(202, FakeTransport.queued("s2"))
        client(integrity = { null }).submit(link)
        client(integrity = { throw IllegalStateException("integrity API unavailable") }).submit(link)

        assertEquals(2, transport.requests.size)
        assertTrue(transport.requests.none { "X-Play-Integrity" in it.headers })
    }

    @Test
    fun acceptedScanReturnsIdAndInterval() = runTest {
        transport.reply(202, FakeTransport.queued("s1", pollAfter = 7))
        assertEquals(ScanOutcome.Pending("s1", 7), client().submit(link))
    }

    @Test
    fun immediateResultIsReturnedAtOnce() = runTest {
        transport.reply(200, FakeTransport.completed("s1", verdict = "suspicious"))
        val outcome = assertIs<ScanOutcome.Finished>(client().submit(link))
        assertEquals("s1", outcome.scanId)
        assertEquals(RemoteVerdict.SUSPICIOUS, outcome.result.verdict)
    }

    @Test
    fun oneRefusedSignInIsRenewedAndRetried() = runTest {
        transport.reply(401, """{"detail": "sign_in_required"}""").reply(202, FakeTransport.queued("s1"))
        assertEquals(ScanOutcome.Pending("s1", 5), client().submit(link))
        assertEquals(1, tokens.renewals)
        assertEquals("Bearer token-2", transport.requests.last().headers["Authorization"])
    }

    @Test
    fun twoRefusedSignInsMeanSignInAgain() = runTest {
        transport.reply(401, """{"detail": "sign_in_required"}""").reply(401, """{"detail": "sign_in_required"}""")
        assertEquals(ScanOutcome.Refused(Refusal.SignInAgain), client().submit(link))
        assertEquals(1, tokens.renewals)
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun noSilentSignInSendsNothing() = runTest {
        assertEquals(ScanOutcome.Refused(Refusal.SignInAgain), client(idTokens = FakeIdTokens(signedIn = false)).submit(link))
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun connectionErrorMeansNoInternet() = runTest {
        transport.failConnection()
        assertEquals(ScanOutcome.Refused(Refusal.NoInternet), client().submit(link))
    }

    @Test
    fun submitRefusalIsTyped() = runTest {
        transport.reply(403, """{"detail": "not_allowed"}""")
        assertEquals(ScanOutcome.Refused(Refusal.NotInvited), client().submit(link))
    }

    @Test
    fun pollFollowsTheScan() = runTest {
        transport.reply(200, FakeTransport.running("s1"))
            .reply(200, FakeTransport.completed("s1"))
            .reply(404, """{"detail": "not_found"}""")
            .reply(429, """{"detail": "rate_limited", "limit": "requests_per_minute", "retry_after": 30}""", mapOf("retry-after" to "30"))

        assertEquals(ScanOutcome.Pending("s1", ScanOutcome.DEFAULT_POLL_SECONDS), client().poll("s1"))
        assertEquals(RemoteVerdict.MALICIOUS, assertIs<ScanOutcome.Finished>(client().poll("s1")).result.verdict)
        assertEquals(ScanOutcome.Gone, client().poll("s1"))
        assertEquals(ScanOutcome.Refused(Refusal.RateLimited(30)), client().poll("s1"))

        assertTrue(transport.requests.all { it.method == "GET" && it.path == "/qr/scans/s1" && it.body == null })
    }

    @Test
    fun accountIsRead() = runTest {
        transport.reply(
            200,
            """{"email": "a@b.com", "limits": {"scans_per_hour": 30, "scans_per_day": 200}, "scans_this_hour": 1, "scans_today": 2}""",
        )
        val outcome = assertIs<AccountOutcome.Found>(client().account())
        assertEquals("a@b.com", outcome.account.email)
        assertEquals("GET", transport.requests.single().method)
        assertEquals("/qr/me", transport.requests.single().path)
    }

    @Test
    fun deletingTheAccount() = runTest {
        transport.reply(204).reply(503, """{"detail": "database_unavailable"}""", mapOf("Retry-After" to "30"))
        assertNull(client().deleteAccount())
        assertEquals(Refusal.Unavailable(30), client().deleteAccount())
        assertTrue(transport.requests.all { it.method == "DELETE" && it.path == "/qr/me" })
    }

    @Test
    fun nothingIsSentWithoutBeingAsked() {
        val dir = Files.createTempDirectory("history").toFile()
        try {
            val history = HistoryStore(dir)
            history.add(HistoryEntry.from(ScanResult.of(link), 0))
            client()
            history.load()
            assertTrue(transport.requests.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
