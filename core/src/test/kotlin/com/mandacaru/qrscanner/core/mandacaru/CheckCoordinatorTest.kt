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

    @AfterTest
    fun cleanup() {
        dir.deleteRecursively()
    }

    private fun TestScope.coordinator(): CheckCoordinator {
        val timed = Transport { request -> sentAt += testScheduler.currentTime; gate.send(request) }
        val client = QrClient(timed, appVersion = "1.0", idTokens = FakeIdTokens())
        return CheckCoordinator(client, history, backgroundScope, clock = { testScheduler.currentTime })
    }

    private fun link(url: String = "https://exemplo.com/promo"): String {
        val entry = HistoryEntry.from(ScanResult.of(url), 0)
        history.add(entry)
        return entry.id!!
    }

    private fun pendingLink(scanId: String): String =
        link("https://exemplo.com/$scanId").also { history.updateCheck(it, MandacaruCheck(scanId, CheckStatus.PENDING)) }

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
}
