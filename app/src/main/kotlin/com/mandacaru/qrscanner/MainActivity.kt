package com.mandacaru.qrscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.QrContent
import com.mandacaru.qrscanner.core.ScanResult
import com.mandacaru.qrscanner.ui.BarrierScreen
import com.mandacaru.qrscanner.ui.HistoryScreen
import com.mandacaru.qrscanner.ui.HomeScreen
import com.mandacaru.qrscanner.ui.MandacaruTheme
import com.mandacaru.qrscanner.ui.ResultScreen
import java.util.concurrent.Executors

private sealed interface Screen {
    data class Home(val message: String? = null) : Screen
    data class Result(val result: ScanResult) : Screen
    data object History : Screen
}

class MainActivity : ComponentActivity() {

    private var screen: Screen by mutableStateOf(Screen.Home())
    private var historyEntries by mutableStateOf(emptyList<HistoryEntry>())

    private val io = Executors.newSingleThreadExecutor()
    private lateinit var history: HistoryStore
    private lateinit var scanner: GmsBarcodeScanner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        history = HistoryStore(filesDir)
        scanner = GmsBarcodeScanning.getClient(
            this,
            GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        requestScannerModule()

        setContent {
            MandacaruTheme {
                BackHandler(enabled = screen !is Screen.Home) { screen = Screen.Home() }
                when (val current = screen) {
                    is Screen.Home -> HomeScreen(
                        message = current.message,
                        onScan = ::scan,
                        onHistory = ::openHistory,
                    )
                    is Screen.Result -> {
                        val content = current.result.content
                        if (content is QrContent.AccountLink) {
                            BarrierScreen(content.app, onClose = { screen = Screen.Home() })
                        } else {
                            ResultScreen(current.result, onAction = { onAction(it, current.result) })
                        }
                    }
                    Screen.History -> HistoryScreen(
                        entries = historyEntries,
                        onBack = { screen = Screen.Home() },
                        onClear = ::clearHistory,
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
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

    private fun scan() {
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (raw == null) {
                    screen = Screen.Home(getString(R.string.scanner_empty))
                } else {
                    showResult(ScanResult.of(raw))
                }
            }
            // Cancelling just returns to the start screen, with no error message.
            .addOnCanceledListener { screen = Screen.Home() }
            .addOnFailureListener { error ->
                val notReady = error is MlKitException && error.errorCode == MlKitException.UNAVAILABLE
                screen = Screen.Home(getString(if (notReady) R.string.scanner_not_ready else R.string.scanner_failed))
            }
    }

    private fun showResult(result: ScanResult) {
        screen = Screen.Result(result)
        val entry = HistoryEntry.from(result, System.currentTimeMillis())
        io.execute { history.add(entry) }
    }

    private fun onAction(action: Action, result: ScanResult) {
        if (action == Action.CLOSE) {
            screen = Screen.Home()
        } else {
            Actions.perform(this, action, result.content)
        }
    }

    private fun openHistory() {
        screen = Screen.History
        io.execute {
            val entries = history.load()
            runOnUiThread { historyEntries = entries }
        }
    }

    private fun clearHistory() {
        historyEntries = emptyList()
        io.execute { history.clear() }
    }
}
