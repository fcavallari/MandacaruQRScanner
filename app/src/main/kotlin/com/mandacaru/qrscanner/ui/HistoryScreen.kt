package com.mandacaru.qrscanner.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mandacaru.qrscanner.R
import com.mandacaru.qrscanner.core.CheckStatus
import com.mandacaru.qrscanner.core.ContentKind
import com.mandacaru.qrscanner.core.HistoryEntry
import com.mandacaru.qrscanner.core.mandacaru.CheckState
import com.mandacaru.qrscanner.core.mandacaru.Refusal
import com.mandacaru.qrscanner.core.mandacaru.RemoteResult
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Past scans, for reading only. Tapping an entry does nothing, except on a link whose Mandacaru
 * check is done, which shows that result with copying as its only action. The history can never
 * be used to open a code.
 *
 * [checks] holds the checks followed while the app is open, by entry id; they are newer than what
 * the entries say.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    checks: Map<String, CheckState>,
    signedIn: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onOpenCheck: (HistoryEntry, RemoteResult) -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.forLanguageTag("pt-BR")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(entries) { entry ->
                        val live = entry.id?.let { checks[it] }
                        HistoryRow(entry, live, signedIn, dateFormat.format(Date(entry.timestampMillis)), onOpenCheck)
                        HorizontalDivider()
                    }
                }
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.history_clear))
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_confirm_title)) },
            text = { Text(stringResource(R.string.history_clear_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onClear() }) {
                    Text(stringResource(R.string.history_clear_confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.history_clear_confirm_no))
                }
            },
        )
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    live: CheckState?,
    signedIn: Boolean,
    date: String,
    onOpenCheck: (HistoryEntry, RemoteResult) -> Unit,
) {
    val done = (live as? CheckState.Done)?.result
        ?: entry.check?.takeIf { it.status == CheckStatus.DONE }?.result
    val opens = if (done != null && entry.kind == ContentKind.LINK) {
        Modifier.clickable { onOpenCheck(entry, done) }
    } else {
        Modifier
    }
    Column(
        opens.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val label = stringResource(ResultText.kind(entry.kind))
        val app = entry.app?.let { stringResource(ResultText.appName(it)) }
        Text(if (app != null) "$label ($app)" else label, style = MaterialTheme.typography.titleSmall)
        if (entry.kind != ContentKind.ACCOUNT_LINK) {
            entry.content?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2) }
        }
        if (entry.findings.isNotEmpty() || entry.kind == ContentKind.OTHER_APP) {
            Text(
                stringResource(R.string.history_with_warning),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (done != null) {
            val (container, content) = verdictColors(done.verdict)
            Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.small) {
                Text(
                    stringResource(ResultText.historyVerdict(done.verdict)),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        } else {
            checkStatus(entry, live, signedIn)?.let {
                Text(stringResource(it), style = MaterialTheme.typography.labelMedium)
            }
        }
        Text(date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
    }
}

/** Where an unfinished check stands; null when the gate never accepted the link. */
@StringRes
private fun checkStatus(entry: HistoryEntry, live: CheckState?, signedIn: Boolean): Int? {
    if (live is CheckState.Waiting) return R.string.history_check_waiting
    val status = entry.check?.status
    if (status == CheckStatus.INTERRUPTED) return R.string.history_check_interrupted
    if (status != CheckStatus.PENDING) return null
    return when {
        live is CheckState.Stopped && live.refusal == Refusal.NoInternet -> R.string.history_check_no_internet
        // Still signed in means renewing failed only for lack of a connection.
        live is CheckState.Stopped && live.refusal == Refusal.SignInAgain ->
            if (signedIn) R.string.history_check_no_internet else R.string.history_check_sign_in
        live is CheckState.Stopped -> R.string.history_check_later
        !signedIn -> R.string.history_check_sign_in
        else -> R.string.history_check_waiting
    }
}
