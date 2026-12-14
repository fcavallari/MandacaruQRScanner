package com.mandacaru.qrscanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mandacaru.qrscanner.R
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.QrContent
import com.mandacaru.qrscanner.core.ScanResult

/** Result for every kind of code except login and device-link codes, which use BarrierScreen. */
@Composable
fun ResultScreen(result: ScanResult, onAction: (Action) -> Unit) {
    val content = result.content
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                title(content),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            details(content).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }

            if (content is QrContent.Link) LinkVerdict(result)

            shownContent(content)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }

            ActionButtons(result.primary, result.secondary, result.hasWarning, onAction)
        }
    }
}

@Composable
private fun LinkVerdict(result: ScanResult) {
    if (result.nothingSuspicious) {
        Text(stringResource(R.string.link_nothing_suspicious), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.link_checks_limit), style = MaterialTheme.typography.bodyMedium)
        return
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.link_findings_title), style = MaterialTheme.typography.titleMedium)
            result.findings.forEach { Text("• " + stringResource(ResultText.finding(it))) }
        }
    }
}

@Composable
private fun title(content: QrContent): String = when (content) {
    is QrContent.Link -> stringResource(R.string.link_title)
    is QrContent.Wifi ->
        if (content.password != null) stringResource(R.string.wifi_with_password, content.ssid)
        else stringResource(R.string.wifi_without_password, content.ssid)
    is QrContent.Phone -> stringResource(R.string.phone_title, content.number)
    is QrContent.Sms -> stringResource(R.string.sms_title, content.number)
    is QrContent.Crypto -> stringResource(R.string.crypto_title, stringResource(ResultText.coin(content.coin)))
    is QrContent.Contact ->
        stringResource(R.string.contact_title, content.name ?: content.phone ?: stringResource(R.string.contact_unnamed))
    is QrContent.Pix -> stringResource(R.string.pix_title)
    is QrContent.OtherApp -> stringResource(R.string.other_app_title)
    is QrContent.PlainText -> stringResource(R.string.plain_text_title)
    // Login and device-link codes never reach this screen.
    is QrContent.AccountLink -> ""
}

@Composable
private fun details(content: QrContent): List<String> = when (content) {
    is QrContent.Wifi -> listOf(stringResource(R.string.wifi_how_to))
    is QrContent.Sms -> listOfNotNull(content.message?.let { stringResource(R.string.sms_message, it) })
    is QrContent.Crypto -> listOf(stringResource(R.string.crypto_warning))
    is QrContent.Contact -> listOf(stringResource(R.string.contact_how_to))
    is QrContent.OtherApp -> listOf(stringResource(R.string.other_app_body))
    else -> emptyList()
}

/** The raw text, so the person can see exactly where a link or address points. */
private fun shownContent(content: QrContent): String? = when (content) {
    is QrContent.Link -> content.url
    is QrContent.Crypto -> content.address
    is QrContent.OtherApp -> content.uri
    is QrContent.PlainText -> content.text.ifEmpty { null }
    is QrContent.Pix -> content.payload
    else -> null
}
