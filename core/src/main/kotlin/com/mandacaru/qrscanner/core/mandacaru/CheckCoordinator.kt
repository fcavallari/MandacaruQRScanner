package com.mandacaru.qrscanner.core.mandacaru

import com.mandacaru.qrscanner.core.CheckStatus
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.MandacaruCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where a reading's Mandacaru check stands while the app is open. */
sealed interface CheckState {
    /** Sent; [sinceMillis] lets the screen say for how long it has been waiting. */
    data class Waiting(val sinceMillis: Long) : CheckState
    data class Done(val result: RemoteResult) : CheckState

    /**
     * The gate said no or could not be reached. A scan already accepted stays pending in the
     * history and is followed again the next time pending checks are resumed.
     */
    data class Stopped(val refusal: Refusal) : CheckState
}

/**
 * Sends each reading at most once per tap and follows it until Mandacaru answers, keeping the
 * history entry (by its id) up to date. Call it from one thread, the one [scope] runs on.
 *
 * Calls on the wire are never cancelled half-way: stopping only cuts the waits between them,
 * so whatever the gate already answered is still recorded.
 */
class CheckCoordinator(
    private val client: QrClient,
    private val history: HistoryStore,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    private val mutableStates = MutableStateFlow<Map<String, CheckState>>(emptyMap())

    /** Keyed by history entry id. */
    val states: StateFlow<Map<String, CheckState>> = mutableStates.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()

    /** While true, nothing new may reach the gate: a request after the deletion would recreate the account. */
    private var deleting = false

    /**
     * Sends [url] for the entry [entryId]. Does nothing while that entry is being checked, or when
     * the gate already accepted it: a second send costs a scan and can use up a one-time link.
     */
    fun submit(entryId: String, url: String) {
        if (history.load().any { it.id == entryId && it.check?.status == CheckStatus.PENDING }) return
        start(entryId) { send(entryId, url) }
    }

    private suspend fun send(entryId: String, url: String) {
        val pending = withContext(NonCancellable) {
            when (val outcome = client.submit(url)) {
                is ScanOutcome.Pending -> outcome.also {
                    history.updateCheck(entryId, MandacaruCheck(it.scanId, CheckStatus.PENDING))
                }
                is ScanOutcome.Finished -> null.also { finish(entryId, outcome.scanId, outcome.result) }
                is ScanOutcome.Refused -> null.also { stop(entryId, outcome.refusal) }
                // The gate answers a submit with a scan or a refusal; this can't come from it.
                ScanOutcome.Gone -> null.also { stop(entryId, Refusal.Unknown) }
            }
        } ?: return
        val interval = fromGate(pending.pollAfterSeconds)
        follow(entryId, pending.scanId, interval, firstWaitSeconds = interval)
    }

    /** Follows every check the history still has pending, asking the gate right away. */
    fun resumePending() {
        for (entry in history.pendingChecks()) {
            val id = entry.id ?: continue
            val scanId = entry.check?.scanId ?: continue
            start(id) { follow(id, scanId, ScanOutcome.DEFAULT_POLL_SECONDS, firstWaitSeconds = 0) }
        }
    }

    /** Stops everything without waiting, for when the history was cleared. */
    fun stopAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        mutableStates.value = emptyMap()
    }

    /**
     * Deletes the person's account at the gate. Waits first for any call already on the wire,
     * because an authenticated request arriving after the deletion would recreate the account.
     * On success, pending checks are marked interrupted; on failure they are followed again.
     */
    suspend fun deleteAccount(): Refusal? {
        deleting = true
        val refusal = try {
            val running = jobs.values.toList()
            jobs.clear()
            running.forEach { it.cancel() }
            running.joinAll()
            client.deleteAccount()
        } finally {
            deleting = false
        }
        if (refusal != null) {
            resumePending()
            return refusal
        }
        val interrupted = history.pendingChecks().mapNotNull { entry ->
            val id = entry.id ?: return@mapNotNull null
            val check = entry.check ?: return@mapNotNull null
            history.updateCheck(id, check.copy(status = CheckStatus.INTERRUPTED))
            id
        }
        mutableStates.update { it - interrupted.toSet() }
        return null
    }

    private fun start(entryId: String, work: suspend () -> Unit) {
        if (deleting || jobs[entryId]?.isActive == true) return
        publish(entryId, CheckState.Waiting(clock()))
        jobs[entryId] = scope.launch { work() }
    }

    private suspend fun follow(entryId: String, scanId: String, pollAfterSeconds: Int, firstWaitSeconds: Int) {
        var wait = firstWaitSeconds
        var connectionFailures = 0
        while (true) {
            delay(wait * 1000L)
            wait = withContext(NonCancellable) {
                when (val outcome = client.poll(scanId)) {
                    is ScanOutcome.Pending -> pollAfterSeconds.also { connectionFailures = 0 }
                    is ScanOutcome.Finished -> finish(entryId, scanId, outcome.result)
                    ScanOutcome.Gone -> finish(entryId, scanId, RemoteResult.UNKNOWN)
                    is ScanOutcome.Refused -> when (val refusal = outcome.refusal) {
                        Refusal.NoInternet ->
                            if (++connectionFailures < MAX_CONNECTION_FAILURES) pollAfterSeconds
                            else stop(entryId, refusal)
                        // A 429 or 503 says how long to wait; any other refusal ends the follow-up.
                        else -> refusal.retryAfterSeconds?.let(::fromGate)?.also { connectionFailures = 0 }
                            ?: stop(entryId, refusal)
                    }
                }
            } ?: return
        }
    }

    /** Records the result; returns null so the follow-up ends. */
    private fun finish(entryId: String, scanId: String, result: RemoteResult): Int? {
        history.updateCheck(entryId, MandacaruCheck(scanId, CheckStatus.DONE, result, finishedAtMillis = clock()))
        publish(entryId, CheckState.Done(result))
        return null
    }

    /** Shows the refusal; returns null so the follow-up ends. */
    private fun stop(entryId: String, refusal: Refusal): Int? {
        publish(entryId, CheckState.Stopped(refusal))
        return null
    }

    private fun publish(entryId: String, state: CheckState) = mutableStates.update { it + (entryId to state) }

    /**
     * At least one second: a zero wait would poll in a loop that nothing can cancel, since
     * calls on the wire are never cut.
     */
    private fun fromGate(seconds: Int) = seconds.coerceAtLeast(1)

    private companion object {
        const val MAX_CONNECTION_FAILURES = 3
    }
}
