package com.mandacaru.qrscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.QrContent
import com.mandacaru.qrscanner.core.ScanResult
import com.mandacaru.qrscanner.core.mandacaru.CheckState
import com.mandacaru.qrscanner.ui.AccountScreen
import com.mandacaru.qrscanner.ui.BarrierScreen
import com.mandacaru.qrscanner.ui.HistoryScreen
import com.mandacaru.qrscanner.ui.HomeScreen
import com.mandacaru.qrscanner.ui.MandacaruSection
import com.mandacaru.qrscanner.ui.MandacaruTheme
import com.mandacaru.qrscanner.ui.ResultScreen

class MainActivity : ComponentActivity() {

    private val state: MainViewModel by viewModels()
    private lateinit var scanner: GmsBarcodeScanner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scanner = GmsBarcodeScanning.getClient(
            this,
            GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        if (savedInstanceState == null) requestScannerModule()

        // Sign-in sheets need the activity on screen.
        state.attach(this)

        setContent {
            MandacaruTheme {
                BackHandler(enabled = state.screen !is Screen.Home) { state.back() }
                when (val current = state.screen) {
                    is Screen.Home -> HomeScreen(
                        message = current.message?.let { stringResource(it) },
                        onScan = ::scan,
                        onHistory = state::openHistory,
                        onAccount = if (state.mandacaruEnabled) state::openAccount else null,
                    )
                    is Screen.Result -> {
                        val content = current.result.content
                        if (content is QrContent.AccountLink) {
                            BarrierScreen(content.app, onClose = { state.goHome() })
                        } else {
                            LinkOrOtherResult(current, content)
                        }
                    }
                    is Screen.SavedCheck -> ResultScreen(
                        current.result,
                        onAction = { onAction(it, current.result) },
                        remote = current.remote,
                        readOnly = true,
                    )
                    Screen.History -> HistoryScreen(
                        entries = state.historyEntries,
                        checks = state.checks,
                        signedIn = state.accountEmail != null,
                        onBack = { state.goHome() },
                        onClear = state::clearHistory,
                        onOpenCheck = state::openSavedCheck,
                    )
                    Screen.Account -> AccountScreen(
                        email = state.accountEmail,
                        deleting = state.deletingAccount,
                        deleted = state.accountDeleted,
                        notice = state.mandacaruNotice,
                        onBack = { state.goHome() },
                        onSignIn = state::signIn,
                        onSignOut = state::signOut,
                        onDelete = state::deleteAccount,
                    )
                }
            }
        }
    }

    /**
     * The checks left pending are followed again whenever the app comes back to the screen,
     * renewing the sign-in without asking when Google allows it.
     */
    override fun onStart() {
        super.onStart()
        state.onAppOpen()
    }

    override fun onDestroy() {
        state.detach(this)
        super.onDestroy()
    }

    /** Any result but a login code. Only a web link gets the Mandacaru check, and only when it is set up. */
    @Composable
    private fun LinkOrOtherResult(current: Screen.Result, content: QrContent) {
        val entryId = current.entryId
        val check = entryId?.let { state.checks[it] }
        val remote = (check as? CheckState.Done)?.result
        // Mandacaru's verdict counts as one more signal when choosing the main action.
        val result = remote?.let { current.result.withRemote(it.verdict) } ?: current.result
        val section: (@Composable () -> Unit)? =
            if (state.mandacaruEnabled && entryId != null && content is QrContent.Link) {
                { MandacaruSection(check, state.accountEmail, state.mandacaruNotice, onCheck = state::checkLink) }
            } else {
                null
            }
        ResultScreen(result, onAction = { onAction(it, result) }, remote = remote, mandacaru = section)
    }

    /**
     * Ask Google Play services for the scanner module while there may still be a connection,
     * so an install from outside the Play Store can read codes offline later.
     */
    private fun requestScannerModule() {
        val modules = ModuleInstall.getClient(this)
        modules.areModulesAvailable(scanner).addOnSuccessListener { response ->
            if (!response.areModulesAvailable()) {
                modules.installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build())
            }
        }
    }

    /** The listeners only touch [state], so a result that arrives after a rotation still shows. */
    private fun scan() {
        val state = state
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (raw == null) {
                    state.goHome(R.string.scanner_empty)
                } else {
                    state.showResult(ScanResult.of(raw))
                }
            }
            .addOnCanceledListener { state.goHome() }
            .addOnFailureListener { error ->
                val notReady = error is MlKitException && error.errorCode == MlKitException.UNAVAILABLE
                state.goHome(if (notReady) R.string.scanner_not_ready else R.string.scanner_failed)
            }
    }

    private fun onAction(action: Action, result: ScanResult) {
        if (action == Action.CLOSE) {
            state.goHome()
        } else {
            Actions.perform(this, action, result.content)
        }
    }
}
