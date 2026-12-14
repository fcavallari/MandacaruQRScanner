package com.mandacaru.qrscanner

import android.app.Application
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.HistoryStore
import com.mandacaru.qrscanner.core.ScanResult
import java.io.IOException
import java.util.concurrent.Executors

sealed interface Screen {
    data class Home(@StringRes val message: Int? = null) : Screen
    data class Result(val result: ScanResult) : Screen
    data object History : Screen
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

    fun goHome(@StringRes message: Int? = null) {
        screen = Screen.Home(message)
    }

    fun showResult(result: ScanResult) {
        screen = Screen.Result(result)
        val entry = HistoryEntry.from(result, System.currentTimeMillis())
        inBackground { history.add(entry) }
    }

    fun openHistory() {
        screen = Screen.History
        inBackground {
            val entries = history.load()
            // Compose snapshot state may be written from any thread.
            historyEntries = entries
        }
    }

    fun clearHistory() {
        historyEntries = emptyList()
        inBackground { history.clear() }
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
