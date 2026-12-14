package com.mandacaru.qrscanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mandacaru.qrscanner.core.Action

/**
 * The primary action is a filled button and the others are outlined, so the difference
 * does not depend on color alone. Every button is at least 48dp tall.
 */
@Composable
fun ActionButtons(
    primary: Action,
    secondary: List<Action>,
    hasWarning: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onAction(primary) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(),
        ) {
            Text(stringResource(ResultText.action(primary, hasWarning)))
        }
        for (action in secondary) {
            OutlinedButton(
                onClick = { onAction(action) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(ResultText.action(action, hasWarning)))
            }
        }
    }
}
