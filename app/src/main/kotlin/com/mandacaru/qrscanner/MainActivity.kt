package com.mandacaru.qrscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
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
import com.mandacaru.qrscanner.ui.BarrierScreen
import com.mandacaru.qrscanner.ui.HistoryScreen
import com.mandacaru.qrscanner.ui.HomeScreen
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

        setContent {
            MandacaruTheme {
                BackHandler(enabled = state.screen !is Screen.Home) { state.goHome() }
                when (val current = state.screen) {
                    is Screen.Home -> HomeScreen(
                        message = current.message?.let { stringResource(it) },
                        onScan = ::scan,
                        onHistory = state::openHistory,
                    )
                    is Screen.Result -> {
                        val content = current.result.content
                        if (content is QrContent.AccountLink) {
                            BarrierScreen(content.app, onClose = { state.goHome() })
                        } else {
                            ResultScreen(current.result, onAction = { onAction(it, current.result) })
                        }
                    }
                    Screen.History -> HistoryScreen(
                        entries = state.historyEntries,
                        onBack = { state.goHome() },
                        onClear = state::clearHistory,
                    )
                }
            }
        }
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
