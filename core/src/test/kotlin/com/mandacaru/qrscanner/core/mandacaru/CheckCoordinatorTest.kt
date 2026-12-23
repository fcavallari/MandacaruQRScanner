package com.mandacaru.qrscanner.core.mandacaru

import com.mandacaru.qrscanner.core.CheckStatus
import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.MandacaruCheck
import com.mandacaru.qrscanner.core.ScanResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class CheckCoordinatorTest {

    private val dir: File = Files.createTempDirectory("history").toFile()
    private val history = HistoryStore(dir)
    private val gate = FakeTransport()

    /** When each request reached the gate, in virtual milliseconds. */
    private val sentAt = mutableListOf<Long>()

    /** The Google account signed in on the phone. */
    private var signedInAs: String? = null

    @AfterTest
    fun cleanup() {
        dir.deleteRecursively()
    }

    private fun TestScope.coordinator(): CheckCoordinator {
        val timed = Transport { request -> sentAt += testScheduler.currentTime; gate.send(request) }
        val client = QrClient(timed, appVersion = "1.0", idTokens = FakeIdTokens())
        return CheckCoordinator(
            client,
            history,
            backgroundScope,
            clock = { testScheduler.currentTime },
            currentAccount = { signedInAs },
        )
    }

    private fun link(url: String = "https://exemplo.com/promo"): String {
        val entry = HistoryEntry.from(ScanResult.of(url), 0)
        history.add(entry)
        return entry.id!!
    }

    private fun pendingLink(scanId: String, account: String? = null): String =
        link("https://exemplo.com/$scanId").also {
            history.updateCheck(it, MandacaruCheck(scanId, CheckStatus.PENDING, account = account))
        }

    private fun check(id: String) = history.load().single { it.id == id }.check

    private fun TestScope.advanceSeconds(seconds: Long) {
        advanceTimeBy(seconds * 1000)
        runCurrent()
    }

    @Test
    fun secondSubmitOfTheSameReadingSendsNothing() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()

        assertEquals(1, gate.requests.count { it.method == "POST" })
        assertEquals(CheckState.Waiting(sinceMillis = 0), coordinator.states.value[id])
        assertEquals(MandacaruCheck("s1", CheckStatus.PENDING), check(id))
    }

    @Test
    fun refusedSubmitCanBeTriedAgain() = runTest {
        val id = link()
        gate.reply(403, """{"detail": "not_allowed"}""").reply(202, FakeTransport.queued("s1"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        assertEquals(CheckState.Stopped(Refusal.NotInvited), coordinator.states.value[id])
        assertNull(check(id))

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        assertEquals(2, gate.requests.count { it.method == "POST" })
    }

    @Test
    fun pollingWaitsAsTheGateAsksAndStoresTheResult() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1", pollAfter = 5))
            .reply(200, FakeTransport.running("s1"))
            .reply(429, """{"detail": "rate_limited", "limit": "requests_per_minute", "retry_after": 30}""", mapOf("retry-after" to "30"))
            .reply(200, FakeTransport.completed("s1"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertEquals(listOf(0L, 5_000L, 10_000L, 40_000L), sentAt)
        assertEquals("/qr/scans/s1", gate.requests.last().path)
        val done = assertIs<CheckState.Done>(coordinator.states.value[id])
        assertEquals(RemoteVerdict.MALICIOUS, done.result.verdict)
        assertEquals(MandacaruCheck("s1", CheckStatus.DONE, done.result, finishedAtMillis = 40_000), check(id))
    }

    @Test
    fun failedScanIsStoredAsUnknown() = runTest {
        endsAsUnknown { reply(200, FakeTransport.failed("s1")) }
    }

    @Test
    fun vanishedScanIsStoredAsUnknown() = runTest {
        endsAsUnknown { reply(404, """{"detail": "not_found"}""") }
    }

    @Test
    fun followUpRefusedForGoodIsStoredAsUnknown() = runTest {
        endsAsUnknown { reply(403, """{"detail": "not_allowed"}""") }
    }

    @Test
    fun followUpRefusedForIntegrityIsStoredAsUnknown() = runTest {
        endsAsUnknown { reply(403, """{"detail": "integrity_failed"}""") }
    }

    @Test
    fun unexpectedAnswerToAFollowUpIsStoredAsUnknown() = runTest {
        endsAsUnknown { reply(500, "<html>erro</html>") }
    }

    @Test
    fun lapsedSignInStopsTheFollowUpAndKeepsItPending() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1")).reply(401).reply(401)
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertEquals(3, gate.requests.size)
        assertEquals(CheckState.Stopped(Refusal.SignInAgain), coordinator.states.value[id])
        assertEquals(CheckStatus.PENDING, check(id)?.status)
    }

    private fun TestScope.endsAsUnknown(lastReply: FakeTransport.() -> Unit) {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1")).lastReply()
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertEquals(2, gate.requests.size)
        assertEquals(CheckState.Done(RemoteResult.UNKNOWN), coordinator.states.value[id])
        assertEquals(CheckStatus.DONE, check(id)?.status)
        assertEquals(RemoteResult.UNKNOWN, check(id)?.result)
    }

    @Test
    fun threeConnectionErrorsInARowStopWithNoInternet() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1")).failConnection().failConnection().failConnection()
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertEquals(listOf(0L, 5_000L, 10_000L, 15_000L), sentAt)
        assertEquals(CheckState.Stopped(Refusal.NoInternet), coordinator.states.value[id])
        assertEquals(CheckStatus.PENDING, check(id)?.status)

        // The gate already has this scan: tapping again must not send the link a second time.
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        assertEquals(1, gate.requests.count { it.method == "POST" })
    }

    @Test
    fun zeroWaitFromTheGateIsStretchedToASecond() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1", pollAfter = 0))
            .reply(200, FakeTransport.running("s1"))
            .reply(200, FakeTransport.completed("s1"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertEquals(listOf(0L, 1_000L, 2_000L), sentAt)
    }

    @Test
    fun aScanThatStaysPendingIsGivenUpAfterTenMinutes() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1"))
        repeat(200) { gate.reply(200, FakeTransport.running("s1")) }
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(599)
        assertIs<CheckState.Waiting>(coordinator.states.value[id])

        advanceSeconds(1)
        assertNull(coordinator.states.value[id])
        assertEquals(CheckStatus.PENDING, check(id)?.status)

        advanceSeconds(3600)
        assertEquals(595_000L, sentAt.last())
        assertEquals(120, gate.requests.size)
    }

    @Test
    fun aGivenUpCheckIsFollowedAgainWhenResumed() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1"))
        // One every five seconds until the follow-up gives up.
        repeat(119) { gate.reply(200, FakeTransport.running("s1")) }
        gate.reply(200, FakeTransport.completed("s1"))
        val coordinator = coordinator()
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)
        assertEquals(CheckStatus.PENDING, check(id)?.status)

        coordinator.resumePending()
        runCurrent()

        assertIs<CheckState.Done>(coordinator.states.value[id])
        assertEquals(CheckStatus.DONE, check(id)?.status)
        assertEquals(1, gate.requests.count { it.method == "POST" })
    }

    @Test
    fun aLongWaitFromTheGateIsCutToFiveMinutes() = runTest {
        val id = link()
        val tooMany = """{"detail": "rate_limited", "retry_after": 86400}"""
        gate.reply(202, FakeTransport.queued("s1"))
            .reply(429, tooMany, mapOf("Retry-After" to "86400"))
            .reply(429, tooMany, mapOf("Retry-After" to "86400"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(600)

        assertEquals(listOf(0L, 5_000L, 305_000L), sentAt)
        // The second wait would end after the ten minutes; the follow-up does not sit it out.
        assertNull(coordinator.states.value[id])
    }

    @Test
    fun twoConnectionErrorsThenAResult() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1")).failConnection().failConnection()
            .reply(200, FakeTransport.completed("s1"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertIs<CheckState.Done>(coordinator.states.value[id])
        assertEquals(CheckStatus.DONE, check(id)?.status)
    }

    @Test
    fun resumingFollowsEveryPendingEntry() = runTest {
        val first = pendingLink("a")
        val second = pendingLink("b")
        gate.reply(200, FakeTransport.completed("x")).reply(200, FakeTransport.completed("x"))
        val coordinator = coordinator()

        coordinator.resumePending()
        runCurrent()

        assertEquals(setOf("/qr/scans/a", "/qr/scans/b"), gate.requests.map { it.path }.toSet())
        assertEquals(CheckStatus.DONE, check(first)?.status)
        assertEquals(CheckStatus.DONE, check(second)?.status)
    }

    @Test
    fun aSentCheckRemembersTheAccountItWasSentWith() = runTest {
        signedInAs = "ana@exemplo.com"
        val id = link()
        gate.reply(202, FakeTransport.queued("s1"))
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()

        assertEquals(MandacaruCheck("s1", CheckStatus.PENDING, account = "ana@exemplo.com"), check(id))
    }

    @Test
    fun resumingLeavesAnotherAccountsChecksPending() = runTest {
        signedInAs = "bia@exemplo.com"
        val ana = pendingLink("a", account = "ana@exemplo.com")
        val bia = pendingLink("b", account = "bia@exemplo.com")
        // Sent before checks recorded their account: taken as the signed-in person's.
        val older = pendingLink("c")
        gate.reply(200, FakeTransport.completed("x")).reply(200, FakeTransport.completed("x"))
        val coordinator = coordinator()

        coordinator.resumePending()
        runCurrent()

        assertEquals(setOf("/qr/scans/b", "/qr/scans/c"), gate.requests.map { it.path }.toSet())
        assertEquals(CheckStatus.PENDING, check(ana)?.status)
        assertNull(coordinator.states.value[ana])
        assertEquals(CheckStatus.DONE, check(bia)?.status)
        assertEquals(CheckStatus.DONE, check(older)?.status)
    }

    @Test
    fun aFollowUpUnderWayStopsWhenAnotherAccountSignsIn() = runTest {
        signedInAs = "ana@exemplo.com"
        val id = link()
        gate.reply(202, FakeTransport.queued("s1")).reply(404, """{"detail": "not_found"}""")
        val coordinator = coordinator()
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()

        signedInAs = "bia@exemplo.com"
        advanceSeconds(3600)

        assertEquals(listOf("POST"), gate.requests.map { it.method })
        assertEquals(MandacaruCheck("s1", CheckStatus.PENDING, account = "ana@exemplo.com"), check(id))
        assertNull(coordinator.states.value[id])
    }

    @Test
    fun signedOutResumingStillAsksAboutEveryCheck() = runTest {
        pendingLink("a", account = "ana@exemplo.com")
        gate.reply(200, FakeTransport.running("a"))
        val coordinator = coordinator()

        coordinator.resumePending()
        runCurrent()

        assertEquals(listOf("/qr/scans/a"), gate.requests.map { it.path })
    }

    @Test
    fun deletingTheAccountLeavesAnotherAccountsChecksPending() = runTest {
        signedInAs = "bia@exemplo.com"
        val ana = pendingLink("a", account = "ana@exemplo.com")
        val bia = pendingLink("b", account = "bia@exemplo.com")
        gate.reply(204)
        val coordinator = coordinator()

        assertNull(coordinator.deleteAccount())

        assertEquals(listOf("DELETE"), gate.requests.map { it.method })
        assertEquals(CheckStatus.PENDING, check(ana)?.status)
        assertEquals(CheckStatus.INTERRUPTED, check(bia)?.status)
    }

    @Test
    fun deletingTheAccountWaitsForTheCallOnTheWire() = runTest {
        val id = pendingLink("s1")
        val onTheWire = CompletableDeferred<Unit>()
        gate.replyAfter(onTheWire, 200, FakeTransport.running("s1")).reply(204)
        val coordinator = coordinator()
        coordinator.resumePending()
        runCurrent()

        val deletion = async { coordinator.deleteAccount() }
        runCurrent()
        assertEquals(listOf("GET"), gate.requests.map { it.method })
        assertFalse(deletion.isCompleted)

        // Nothing new may start while the deletion is under way.
        coordinator.submit(link("https://outro.example"), "https://outro.example")
        coordinator.resumePending()
        runCurrent()
        assertEquals(listOf("GET"), gate.requests.map { it.method })

        onTheWire.complete(Unit)
        runCurrent()
        assertNull(deletion.await())
        assertEquals(listOf("GET", "DELETE"), gate.requests.map { it.method })
        assertEquals(CheckStatus.INTERRUPTED, check(id)?.status)
        assertNull(coordinator.states.value[id])

        advanceSeconds(3600)
        assertEquals(2, gate.requests.size)
    }

    @Test
    fun failedDeletionResumesTheChecks() = runTest {
        val id = pendingLink("s1")
        gate.reply(503, """{"detail": "database_unavailable"}""", mapOf("Retry-After" to "30"))
            .reply(200, FakeTransport.running("s1"))
        val coordinator = coordinator()

        assertEquals(Refusal.Unavailable(30), coordinator.deleteAccount())
        runCurrent()

        assertEquals(listOf("DELETE", "GET"), gate.requests.map { it.method })
        assertEquals(CheckStatus.PENDING, check(id)?.status)
        assertIs<CheckState.Waiting>(coordinator.states.value[id])
    }

    @Test
    fun clearingTheHistoryStopsPolling() = runTest {
        val id = link()
        gate.reply(202, FakeTransport.queued("s1"))
        val coordinator = coordinator()
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()

        history.clear()
        coordinator.stopAll()
        advanceSeconds(3600)

        assertEquals(1, gate.requests.size)
        assertEquals(emptyMap(), coordinator.states.value)
    }

    @Test
    fun unreadableHistoryMeansNothingPendingAndTheCheckStillFinishes() = runTest {
        // A directory where the file should be: every read and write fails.
        File(dir, "history.json").mkdirs()
        gate.reply(202, FakeTransport.queued("s1")).reply(200, FakeTransport.completed("s1"))
        val coordinator = coordinator()

        coordinator.resumePending()
        coordinator.submit("e1", "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)

        assertEquals(listOf("POST", "GET"), gate.requests.map { it.method })
        assertIs<CheckState.Done>(coordinator.states.value["e1"])
    }

    @Test
    fun fullStorageStillShowsTheResultAndLetsTheAccountGo() = runTest {
        val id = link()
        val waiting = pendingLink("s0")
        // Reads still work, but no new history file can be written.
        File(dir, "history.json.tmp").mkdirs()
        gate.reply(202, FakeTransport.queued("s1")).reply(200, FakeTransport.completed("s1")).reply(204)
        val coordinator = coordinator()

        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()
        advanceSeconds(3600)
        assertIs<CheckState.Done>(coordinator.states.value[id])
        assertNull(check(id))

        assertNull(coordinator.deleteAccount())
        assertEquals(listOf("POST", "GET", "DELETE"), gate.requests.map { it.method })
        assertEquals(CheckStatus.PENDING, check(waiting)?.status)
        assertNull(coordinator.states.value[waiting])
    }

    @Test
    fun deletingTheAccountAfterClearingTheHistoryStillWaitsForTheCallOnTheWire() = runTest {
        val id = link()
        val onTheWire = CompletableDeferred<Unit>()
        gate.replyAfter(onTheWire, 202, FakeTransport.queued("s1")).reply(204)
        val coordinator = coordinator()
        coordinator.submit(id, "https://exemplo.com/promo")
        runCurrent()

        history.clear()
        coordinator.stopAll()
        val deletion = async { coordinator.deleteAccount() }
        runCurrent()
        assertEquals(listOf("POST"), gate.requests.map { it.method })
        assertFalse(deletion.isCompleted)

        onTheWire.complete(Unit)
        runCurrent()
        assertNull(deletion.await())
        assertEquals(listOf("POST", "DELETE"), gate.requests.map { it.method })

        advanceSeconds(3600)
        assertEquals(2, gate.requests.size)
    }
}
