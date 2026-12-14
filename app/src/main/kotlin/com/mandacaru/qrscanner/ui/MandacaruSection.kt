package com.mandacaru.qrscanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mandacaru.qrscanner.R
import com.mandacaru.qrscanner.core.mandacaru.CheckState
import com.mandacaru.qrscanner.core.mandacaru.Refusal
import com.mandacaru.qrscanner.core.mandacaru.RemoteResult
import com.mandacaru.qrscanner.core.mandacaru.RemoteVerdict
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * The Mandacaru check on a link's screen, before there is a result: the button, the wait, or the
 * gate's refusal. A finished check is shown by [RemoteVerdictCard] and [RemoteDetails] instead.
 *
 * [email] is null when signed out. [notice] is a refusal the app found before sending anything,
 * such as no internet or a sign-in that failed.
 */
@Composable
fun MandacaruSection(state: CheckState?, email: String?, notice: Refusal?, onCheck: () -> Unit) {
    // A sign-in that lapsed and was made again since: the check can simply be tried again.
    val shown = state.takeUnless { it is CheckState.Stopped && it.refusal == Refusal.SignInAgain && email != null }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Text(
            stringResource(R.string.mandacaru_section_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        when (shown) {
            is CheckState.Waiting -> Waiting(shown.sinceMillis)
            is CheckState.Stopped -> {
                Text(refusalText(shown.refusal), style = MaterialTheme.typography.bodyLarge)
                // Nothing to retry while the account is not invited.
                if (shown.refusal != Refusal.NotInvited) {
                    val label = if (shown.refusal == Refusal.SignInAgain) R.string.account_sign_in else R.string.mandacaru_try_again
                    CheckButton(stringResource(label), onCheck)
                }
            }
            // Shown by the result's own card and details.
            is CheckState.Done -> Unit
            null -> {
                Text(stringResource(R.string.mandacaru_section_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.mandacaru_one_time_warning), style = MaterialTheme.typography.bodyMedium)
                if (email != null) {
                    Text(stringResource(R.string.mandacaru_signed_in_as, email), style = MaterialTheme.typography.bodyMedium)
                }
                CheckButton(stringResource(R.string.mandacaru_check), onCheck)
            }
        }
        notice?.let { Text(refusalText(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        HorizontalDivider()
    }
}

/** Outlined, so it never competes with the screen's main action. */
@Composable
private fun CheckButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(label)
    }
}

/** No button while waiting, so a second tap can't send the link again. */
@Composable
private fun Waiting(sinceMillis: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sinceMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val seconds = ((now - sinceMillis) / 1000).coerceAtLeast(0)
    val elapsed = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    Text(stringResource(R.string.mandacaru_checking), style = MaterialTheme.typography.bodyLarge)
    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.mandacaru_waiting_for, elapsed), style = MaterialTheme.typography.bodyMedium)
}

/** Mandacaru's verdict, first on the screen once the check is done. */
@Composable
fun RemoteVerdictCard(result: RemoteResult) {
    val (container, content) = verdictColors(result.verdict)
    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.mandacaru_section_title), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(ResultText.verdict(result.verdict)),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

/**
 * Only fixed fields: the findings' own text quotes the page and is never shown. The final address
 * is plain text, never a link.
 */
@Composable
fun RemoteDetails(result: RemoteResult) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        result.finalUrl?.let { Text(stringResource(R.string.remote_final_url, it), style = MaterialTheme.typography.bodyMedium) }
        Text(stringResource(R.string.remote_redirects, result.redirectCount), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(if (result.cloaking) R.string.remote_cloaking_yes else R.string.remote_cloaking_no),
            style = MaterialTheme.typography.bodyMedium,
        )
        // Light or neutral notes come even with "safe", where a count would contradict the verdict.
        val observations = result.observations
        if (result.verdict.isAlert && observations != null) {
            val count = if (result.observationsCapped) stringResource(R.string.remote_observations_capped) else observations.toString()
            Text(stringResource(R.string.remote_observations, count), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun refusalText(refusal: Refusal): String {
    val wait = refusal.retryAfterSeconds
    return if (refusal is Refusal.RateLimited && wait != null) {
        stringResource(R.string.refusal_rate_limited, ResultText.rateLimitMinutes(wait))
    } else {
        stringResource(ResultText.refusal(refusal))
    }
}

/** Error for "Perigoso", tertiary for "Suspeito", a neutral surface otherwise. Never green. */
@Composable
fun verdictColors(verdict: RemoteVerdict): Pair<Color, Color> = when (verdict) {
    RemoteVerdict.MALICIOUS -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    RemoteVerdict.SUSPICIOUS -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    RemoteVerdict.SAFE, RemoteVerdict.UNKNOWN ->
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
}
