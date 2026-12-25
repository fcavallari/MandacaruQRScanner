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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.mandacaru.qrscanner.R
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.PixCode
import com.mandacaru.qrscanner.core.QrContent
import com.mandacaru.qrscanner.core.ScanResult
import com.mandacaru.qrscanner.core.mandacaru.RemoteResult

/**
 * [remote] is Mandacaru's finished check, when there is one; [result] should already weigh it.
 * [mandacaru] is the check's section, shown while there is no result. A [readOnly] screen, opened
 * from the history, offers only to copy: the history never opens anything.
 */
@Composable
fun ResultScreen(
    result: ScanResult,
    onAction: (Action) -> Unit,
    remote: RemoteResult? = null,
    readOnly: Boolean = false,
    mandacaru: (@Composable () -> Unit)? = null,
) {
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
            result.linkHost?.let { LabelledSlip(R.string.link_host_label, it, leftToRight = true) }
            details(content).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }

            if (content is QrContent.Link) LinkVerdict(result)
            if (remote != null) RemoteVerdictCard(remote)
            if (content is QrContent.Pix) PixDetails(content.code)

            shownContent(content)?.let { LabelledSlip(slipLabel(content), it, leftToRight = content is QrContent.Link) }

            if (remote != null) RemoteDetails(remote) else mandacaru?.invoke()

            if (readOnly) {
                ActionButtons(Action.COPY, emptyList(), result.hasWarning, onAction)
            } else {
                ActionButtons(result.primary, result.secondary, result.hasWarning, onAction)
            }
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
    if (result.findings.isNotEmpty()) {
        WarningCard(
            title = stringResource(R.string.link_findings_title),
            lines = result.findings.map { "• " + stringResource(ResultText.finding(it)) },
        )
    }
}

/**
 * What a Pix code says (plan I1, first step). Everything was written by whoever made the code, so
 * the card is labelled as such and the person is sent to the bank app; a valid CRC is never shown
 * as a check that passed, and only a broken one gets a line.
 */
@Composable
private fun PixDetails(code: PixCode?) {
    if (code == null) {
        Text(stringResource(R.string.pix_unreadable), style = MaterialTheme.typography.titleMedium)
        return
    }
    if (!code.crcValid) {
        WarningCard(
            title = stringResource(R.string.pix_crc_invalid_title),
            lines = listOf(stringResource(R.string.pix_crc_invalid)),
        )
    }
    val providerFindings = code.providerFindings
    if (providerFindings.isNotEmpty()) {
        WarningCard(
            title = stringResource(R.string.pix_provider_findings_title),
            lines = providerFindings.map { "• " + stringResource(ResultText.finding(it)) },
        )
    }
    // Locals, because properties of a class from :core cannot be smart cast here.
    val amount = code.amountBrl ?: code.amount
    val keyType = code.keyType
    val shownKey = code.shownKey
    val url = code.url
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.pix_code_says),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            code.receiverName?.let {
                Text(stringResource(R.string.pix_receiver, it), style = MaterialTheme.typography.titleMedium)
            }
            code.city?.let { Text(stringResource(R.string.pix_city, it)) }
            when {
                amount != null -> Text(stringResource(R.string.pix_amount, amount))
                // A dynamic code's amount comes from the provider, not from the payer.
                url == null -> Text(stringResource(R.string.pix_amount_open))
            }
            if (keyType != null && shownKey != null) {
                Text(stringResource(R.string.pix_key, stringResource(ResultText.pixKeyType(keyType)), shownKey))
            }
            code.description?.let { Text(stringResource(R.string.pix_description, it)) }
            val host = code.providerHost
            if (host != null) Text(stringResource(R.string.pix_dynamic, host))
        }
    }
    Text(stringResource(R.string.pix_check_in_bank), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.pix_written_by_author),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LabelledSlip(label: Int?, text: String, leftToRight: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        label?.let { Text(stringResource(it), style = MaterialTheme.typography.labelLarge) }
        RawContent(text, leftToRight)
    }
}

/** The scanned text itself, set apart like a slip of paper so it reads as data, not as the app's words. */
@Composable
private fun RawContent(text: String, leftToRight: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val monospace = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        Text(
            text,
            style = if (leftToRight) monospace.copy(textDirection = TextDirection.Ltr) else monospace,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun title(content: QrContent): String = when (content) {
    is QrContent.Link -> stringResource(R.string.link_title)
    is QrContent.Wifi ->
        stringResource(if (content.password != null) R.string.wifi_with_password else R.string.wifi_without_password)
    is QrContent.Phone -> stringResource(R.string.phone_title, content.number)
    is QrContent.Sms -> stringResource(R.string.sms_title, content.number)
    is QrContent.Crypto -> stringResource(R.string.crypto_title, stringResource(ResultText.coin(content.coin)))
    is QrContent.Contact -> stringResource(R.string.contact_title)
    is QrContent.Pix -> stringResource(R.string.pix_title)
    is QrContent.OtherApp -> stringResource(R.string.other_app_title)
    is QrContent.PlainText -> stringResource(R.string.plain_text_title)
    // Login and device-link codes never reach this screen.
    is QrContent.AccountLink -> ""
}

@Composable
private fun details(content: QrContent): List<String> = when (content) {
    is QrContent.Wifi -> listOf(
        stringResource(if (content.password != null) R.string.wifi_how_to else R.string.wifi_how_to_without_password),
    )
    is QrContent.Crypto -> listOf(stringResource(R.string.crypto_warning))
    is QrContent.Contact -> listOf(stringResource(R.string.contact_how_to))
    is QrContent.OtherApp -> listOf(stringResource(R.string.other_app_body))
    else -> emptyList()
}

/** What the code's author wrote, shown as a slip so it reads as data and never as one of the app's sentences. */
private fun shownContent(content: QrContent): String? = when (content) {
    is QrContent.Link -> content.url
    is QrContent.Wifi -> content.ssid.ifEmpty { null }
    is QrContent.Sms -> content.message
    is QrContent.Contact ->
        listOfNotNull(content.name, content.phone, content.email).joinToString("\n").ifEmpty { null }
    is QrContent.Crypto -> content.address
    is QrContent.OtherApp -> content.uri
    is QrContent.PlainText -> content.text.ifEmpty { null }
    // A Pix that could be read is shown field by field; the long code adds nothing there.
    is QrContent.Pix -> content.payload.takeIf { content.code == null }
    else -> null
}

private fun slipLabel(content: QrContent): Int? = when (content) {
    is QrContent.Wifi -> R.string.wifi_name_label
    is QrContent.Sms -> R.string.sms_message_label
    is QrContent.Contact -> R.string.contact_data_label
    else -> null
}
