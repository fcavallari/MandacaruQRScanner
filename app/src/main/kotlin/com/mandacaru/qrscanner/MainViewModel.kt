package com.mandacaru.qrscanner

import android.app.Activity
import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.QrContent
import com.mandacaru.qrscanner.core.ScanResult
import com.mandacaru.qrscanner.core.mandacaru.CheckCoordinator
import com.mandacaru.qrscanner.core.mandacaru.CheckState
import com.mandacaru.qrscanner.core.mandacaru.CheckTap
import com.mandacaru.qrscanner.core.mandacaru.QrClient
import com.mandacaru.qrscanner.core.mandacaru.Refusal
import com.mandacaru.qrscanner.core.mandacaru.RemoteResult
import com.mandacaru.qrscanner.core.mandacaru.UrlConnectionTransport
import com.mandacaru.qrscanner.core.mandacaru.signInLost
import com.mandacaru.qrscanner.mandacaru.GoogleSignIn
import com.mandacaru.qrscanner.mandacaru.MandacaruConfig
import com.mandacaru.qrscanner.mandacaru.PlayIntegrity
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

sealed interface Screen {
    data class Home(@StringRes val message: Int? = null) : Screen

    /** [entryId] is the history entry saved for this reading; a Mandacaru check is kept on it. */
    data class Result(val result: ScanResult, val entryId: String? = null) : Screen

    /** A finished Mandacaru check opened from the history, for reading only. */
    data class SavedCheck(val result: ScanResult, val remote: RemoteResult) : Screen
    data object History : Screen
    data object Account : Screen
}

/**
 * Holds what is on screen, so rotating the phone or changing the theme or font size
 * keeps the scan result instead of going back to the start.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    var screen: Screen by mutableStateOf(Screen.Home())
        private set
    var historyEntries by mutableStateOf(emptyList<HistoryEntry>())
        private set

    private val history = HistoryStore(application.filesDir)
    private val io = Executors.newSingleThreadExecutor()

    /** Null when the build has no Mandacaru settings: then the check is hidden. */
    private val googleSignIn: GoogleSignIn? =
        if (MandacaruConfig.enabled) GoogleSignIn(application, MandacaruConfig.webClientId) else null

    /** Runs on the main thread, through [viewModelScope], and does its history reads and writes there. */
    private val coordinator: CheckCoordinator? = googleSignIn?.let { tokens ->
        val client = QrClient(
            transport = UrlConnectionTransport(MandacaruConfig.gateUrl),
            appVersion = BuildConfig.VERSION_NAME,
            idTokens = tokens,
            integrityTokens = MandacaruConfig.cloudProjectNumber?.let { PlayIntegrity(application, it) },
        )
        CheckCoordinator(client, history, viewModelScope, System::currentTimeMillis, currentAccount = { tokens.email })
    }

    val mandacaruEnabled: Boolean
        get() = coordinator != null

    /** Mandacaru checks followed while the app is open, by history entry id. */
    var checks by mutableStateOf(emptyMap<String, CheckState>())
        private set

    /** Null when signed out. */
    var accountEmail by mutableStateOf(googleSignIn?.email)
        private set

    /** A refusal found before anything was sent, such as no internet or a failed sign-in. */
    var mandacaruNotice by mutableStateOf<Refusal?>(null)
        private set
    var deletingAccount by mutableStateOf(false)
        private set
    var accountDeleted by mutableStateOf(false)
        private set

    private var signingIn = false

    init {
        coordinator?.let { watch(it) }
    }

    fun attach(activity: Activity) {
        googleSignIn?.attach(activity)
    }

    fun detach(activity: Activity) {
        googleSignIn?.detach(activity)
    }

    /**
     * Follows again the checks still pending, each time the app comes to the screen. Checks
     * already being followed are left alone.
     */
    fun onAppOpen() {
        coordinator?.resumePending()
    }

    fun goHome(@StringRes message: Int? = null) {
        show(Screen.Home(message))
    }

    /** Back from a saved check returns to the history it was opened from. */
    fun back() {
        if (screen is Screen.SavedCheck) openHistory() else goHome()
    }

    fun showResult(result: ScanResult) {
        val entry = HistoryEntry.from(result, System.currentTimeMillis())
        show(Screen.Result(result, entry.id))
        inBackground { history.add(entry) }
    }

    fun openHistory() {
        show(Screen.History)
        inBackground {
            val entries = history.load()
            // Compose snapshot state may be written from any thread.
            historyEntries = entries
        }
    }

    fun clearHistory() {
        historyEntries = emptyList()
        coordinator?.stopAll()
        inBackground { history.clear() }
    }

    fun openAccount() {
        show(Screen.Account)
    }

    /** Shows a finished check from the history. Only links have one. */
    fun openSavedCheck(entry: HistoryEntry, remote: RemoteResult) {
        val url = entry.content ?: return
        val result = ScanResult.of(url)
        if (result.content !is QrContent.Link) return
        show(Screen.SavedCheck(result.withRemote(remote.verdict), remote))
    }

    /**
     * The person tapped to check the link on screen. Signed out, this only signs in: the link is
     * sent on a later tap.
     */
    fun checkLink() {
        val current = screen as? Screen.Result
        val entryId = current?.entryId
        val link = current?.result?.content as? QrContent.Link
        val tap = CheckTap.of(
            enabled = coordinator != null,
            isLink = entryId != null && link != null,
            online = online(),
            signedIn = accountEmail != null,
        )
        if (tap == CheckTap.NOTHING) return
        mandacaruNotice = null
        when (tap) {
            CheckTap.NOTHING -> Unit
            CheckTap.NO_INTERNET -> mandacaruNotice = Refusal.NoInternet
            CheckTap.SIGN_IN -> signIn()
            CheckTap.SEND -> if (coordinator != null && entryId != null && link != null) {
                // A check the gate already accepted is followed again instead of sent twice;
                // submit does nothing for it.
                coordinator.resumePending()
                coordinator.submit(entryId, link.url)
            }
        }
    }

    fun signIn() {
        val googleSignIn = googleSignIn ?: return
        if (signingIn) return
        mandacaruNotice = null
        accountDeleted = false
        if (!online()) {
            mandacaruNotice = Refusal.NoInternet
            return
        }
        signingIn = true
        viewModelScope.launch {
            val result = try {
                googleSignIn.signIn()
            } finally {
                signingIn = false
            }
            when (result) {
                GoogleSignIn.Result.SIGNED_IN -> {
                    accountEmail = googleSignIn.email
                    coordinator?.resumePending()
                }
                GoogleSignIn.Result.CANCELLED -> Unit
                GoogleSignIn.Result.FAILED -> mandacaruNotice = Refusal.Unavailable()
            }
        }
    }

    /** Signs out on this phone only. Pending checks wait until the person signs in again. */
    fun signOut() {
        val googleSignIn = googleSignIn ?: return
        accountEmail = null
        mandacaruNotice = null
        viewModelScope.launch { googleSignIn.signOut() }
    }

    fun deleteAccount() {
        val coordinator = coordinator ?: return
        if (deletingAccount) return
        deletingAccount = true
        mandacaruNotice = null
        viewModelScope.launch {
            // The coordinator stops the checks and waits for calls on the wire before deleting.
            val refusal = coordinator.deleteAccount()
            deletingAccount = false
            if (refusal == null) {
                accountEmail = null
                accountDeleted = true
                googleSignIn?.signOut()
            } else {
                if (refusal == Refusal.SignInAgain) forgetSignIn()
                mandacaruNotice = refusal
            }
        }
    }

    private fun watch(coordinator: CheckCoordinator) {
        viewModelScope.launch {
            var previous = emptyMap<String, CheckState>()
            coordinator.states.collect { states ->
                checks = states
                if (signInLost(previous, states, online = { online() })) forgetSignIn()
                previous = states
            }
        }
    }

    /**
     * The gate refused the sign-in even after renewing it, or it could not be renewed without
     * the person: treat them as signed out, so the next tap asks them to sign in.
     */
    private fun forgetSignIn() {
        googleSignIn?.forget()
        accountEmail = null
    }

    private fun show(next: Screen) {
        screen = next
        mandacaruNotice = null
        accountDeleted = false
    }

    private fun online(): Boolean {
        val connectivity = getApplication<Application>().getSystemService(ConnectivityManager::class.java) ?: return true
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** History is a convenience: full or unwritable storage must not crash the app. */
    private fun inBackground(work: () -> Unit) {
        io.execute {
            try {
                work()
            } catch (e: IOException) {
                Log.w(TAG, "History file could not be read or written", e)
            }
        }
    }

    override fun onCleared() {
        io.shutdown()
    }

    private companion object {
        const val TAG = "MandacaruQR"
    }
}
