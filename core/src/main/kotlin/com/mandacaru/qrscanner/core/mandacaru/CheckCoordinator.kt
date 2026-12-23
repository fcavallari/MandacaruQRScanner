package com.mandacaru.qrscanner.core.mandacaru

import com.mandacaru.qrscanner.core.CheckStatus
import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.MandacaruCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Where a reading's Mandacaru check stands while the app is open. */
sealed interface CheckState {
    /** Sent; [sinceMillis] lets the screen say for how long it has been waiting. */
    data class Waiting(val sinceMillis: Long) : CheckState
    data class Done(val result: RemoteResult) : CheckState

    /**
     * The gate said no or could not be reached. A scan already accepted stops only for no
     * internet or a sign-in to make again; it stays pending in the history and is followed again
     * the next time pending checks are resumed.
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
    /** The e-mail of the Google account signed in now; null when signed out. */
    private val currentAccount: () -> String?,
) {
    private val mutableStates = MutableStateFlow<Map<String, CheckState>>(emptyMap())

    /** Keyed by history entry id. */
    val states: StateFlow<Map<String, CheckState>> = mutableStates.asStateFlow()

    /** The follow-up running for each entry; only used so an entry is never followed twice at once. */
    private val jobs = mutableMapOf<String, Job>()

    /**
     * Parent of every follow-up. A cancelled one stays its child until its call on the wire
     * returns, so the account deletion can still wait for it after the jobs were forgotten.
     */
    private val running = SupervisorJob(scope.coroutineContext[Job])
    private val followUpScope = CoroutineScope(scope.coroutineContext + running)

    /** While true, nothing new may reach the gate: a request after the deletion would recreate the account. */
    private var deleting = false

    /**
     * Sends [url] for the entry [entryId]. Does nothing while that entry is being checked, or when
     * the gate already accepted it: a second send costs a scan and can use up a one-time link.
     */
    fun submit(entryId: String, url: String) {
        if (pendingChecks().any { it.id == entryId }) return
        start(entryId) { send(entryId, url) }
    }

    private suspend fun send(entryId: String, url: String) {
        val account = currentAccount()
        val pending = withContext(NonCancellable) {
            when (val outcome = client.submit(url)) {
                is ScanOutcome.Pending -> outcome.also {
                    record(entryId, MandacaruCheck(it.scanId, CheckStatus.PENDING, account = account))
                }
                is ScanOutcome.Finished -> null.also { finish(entryId, outcome.scanId, outcome.result) }
                is ScanOutcome.Refused -> null.also { stop(entryId, outcome.refusal) }
                // The gate answers a submit with a scan or a refusal; this can't come from it.
                ScanOutcome.Gone -> null.also { stop(entryId, Refusal.Unknown) }
            }
        } ?: return
        val interval = fromGate(pending.pollAfterSeconds)
        follow(entryId, pending.scanId, account, interval, firstWaitSeconds = interval)
    }

    /**
     * Follows every check the history still has pending, asking the gate right away. Checks sent
     * with another Google account stay pending until that account is back: the gate would say
     * they don't exist.
     */
    fun resumePending() {
        val account = currentAccount()
        for (entry in pendingChecks().filter { it.belongsTo(account) }) {
            val id = entry.id ?: continue
            val check = entry.check ?: continue
            start(id) { follow(id, check.scanId, check.account, ScanOutcome.DEFAULT_POLL_SECONDS, firstWaitSeconds = 0) }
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
     * On success, that account's pending checks are marked interrupted; on failure they are
     * followed again.
     */
    suspend fun deleteAccount(): Refusal? {
        val account = currentAccount()
        deleting = true
        val refusal = try {
            // Also the follow-ups already stopped, whose last call may still be on the wire.
            val followUps = running.children.toList()
            jobs.clear()
            followUps.forEach { it.cancel() }
            followUps.joinAll()
            client.deleteAccount()
        } finally {
            deleting = false
        }
        if (refusal != null) {
            resumePending()
            return refusal
        }
        val interrupted = pendingChecks().filter { it.belongsTo(account) }.mapNotNull { entry ->
            val id = entry.id ?: return@mapNotNull null
            val check = entry.check ?: return@mapNotNull null
            // The account is gone, so its e-mail has no use in the history any more.
            record(id, check.copy(status = CheckStatus.INTERRUPTED, account = null))
            id
        }
        mutableStates.update { it - interrupted.toSet() }
        return null
    }

    /**
     * A check saved without an account is taken as the signed-in person's. Signed out, every
     * check is asked about, and the gate's answer asks the person to sign in again.
     */
    private fun HistoryEntry.belongsTo(account: String?) = owns(check?.account, account)

    private fun owns(owner: String?, account: String?) = owner == null || account == null || owner == account

    private fun start(entryId: String, work: suspend () -> Unit) {
        if (deleting || jobs[entryId]?.isActive == true) return
        publish(entryId, CheckState.Waiting(clock()))
        jobs[entryId] = followUpScope.launch { work() }
    }

    /** [owner] is the account the check was sent with. */
    private suspend fun follow(
        entryId: String,
        scanId: String,
        owner: String?,
        pollAfterSeconds: Int,
        firstWaitSeconds: Int,
    ) {
        var wait = firstWaitSeconds
        var connectionFailures = 0
        val giveUpAt = clock() + MAX_FOLLOW_MILLIS
        while (true) {
            delay(minOf(wait * 1000L, giveUpAt - clock()))
            // Taking too long, or another account signed in meanwhile: the check waits, pending.
            if (clock() >= giveUpAt || !owns(owner, currentAccount())) {
                mutableStates.update { it - entryId }
                return
            }
            wait = withContext(NonCancellable) {
                when (val outcome = client.poll(scanId)) {
                    is ScanOutcome.Pending -> pollAfterSeconds.also { connectionFailures = 0 }
                    is ScanOutcome.Finished -> finish(entryId, scanId, outcome.result)
                    ScanOutcome.Gone -> finish(entryId, scanId, RemoteResult.UNKNOWN)
                    is ScanOutcome.Refused -> when (val refusal = outcome.refusal) {
                        Refusal.NoInternet ->
                            if (++connectionFailures < MAX_CONNECTION_FAILURES) pollAfterSeconds
                            else stop(entryId, refusal)
                        // Asked again once the person signs in.
                        Refusal.SignInAgain -> stop(entryId, refusal)
                        // A 429 or 503 says how long to wait. Any other refusal won't go away by
                        // asking again, so the check ends unverified, like a failed scan.
                        else -> refusal.retryAfterSeconds?.let(::fromGate)?.also { connectionFailures = 0 }
                            ?: finish(entryId, scanId, RemoteResult.UNKNOWN)
                    }
                }
            } ?: return
        }
    }

    /** Records the result; returns null so the follow-up ends. */
    private fun finish(entryId: String, scanId: String, result: RemoteResult): Int? {
        record(entryId, MandacaruCheck(scanId, CheckStatus.DONE, result, finishedAtMillis = clock()))
        publish(entryId, CheckState.Done(result))
        return null
    }

    // The history is a convenience: full or unreadable storage must not stop a check or crash
    // the app. A history that can't be read has nothing pending, and a write that fails is
    // skipped; the states published here still show the check while the app is open.

    private fun pendingChecks(): List<HistoryEntry> = try {
        history.pendingChecks()
    } catch (e: IOException) {
        emptyList()
    }

    private fun record(entryId: String, check: MandacaruCheck) {
        try {
            history.updateCheck(entryId, check)
        } catch (e: IOException) {
            // Kept in memory only.
        }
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
    private fun fromGate(seconds: Int) = seconds.coerceIn(1, MAX_GATE_WAIT_SECONDS)

    private companion object {
        const val MAX_CONNECTION_FAILURES = 3
        const val MAX_GATE_WAIT_SECONDS = 300
        const val MAX_FOLLOW_MILLIS = 10 * 60 * 1000L
    }
}
