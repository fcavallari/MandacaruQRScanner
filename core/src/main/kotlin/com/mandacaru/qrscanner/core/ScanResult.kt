package com.mandacaru.qrscanner.core

/** What the person can do with a scanned code. */
enum class Action {
    CLOSE, OPEN_LINK, COPY, OPEN_OTHER_APP, OPEN_WIFI_SETTINGS, COPY_WIFI_PASSWORD, OPEN_DIALER, OPEN_SMS, ADD_CONTACT,
}

/**
 * The classified content plus the actions offered for it. The primary action is the one
 * the screen highlights; when anything looks risky, opening is never the primary action.
 */
data class ScanResult(
    val content: QrContent,
    val findings: List<LinkFinding>,
    val primary: Action,
    val secondary: List<Action>,
) {
    /** The code is a login/link barrier, would open an unknown app, or is a link with a warning sign. */
    val hasWarning: Boolean
        get() = content is QrContent.AccountLink || content is QrContent.OtherApp || findings.isNotEmpty()

    /** Only a link whose quick checks all ran and found nothing. Never means the site is safe. */
    val nothingSuspicious: Boolean
        get() = content is QrContent.Link && findings.isEmpty()

    companion object {
        fun of(raw: String): ScanResult = of(Classifier.classify(raw))

        fun of(content: QrContent): ScanResult {
            val findings = if (content is QrContent.Link) LinkChecks.check(content.url) else emptyList()
            val (primary, secondary) = actionsFor(content, findings)
            return ScanResult(content, findings, primary, secondary)
        }

        private fun actionsFor(content: QrContent, findings: List<LinkFinding>): Pair<Action, List<Action>> =
            when (content) {
                // A login or device-link code can only be dismissed: never opened, never copied.
                is QrContent.AccountLink -> Action.CLOSE to emptyList()
                is QrContent.OtherApp -> Action.CLOSE to listOf(Action.OPEN_OTHER_APP)
                is QrContent.Link ->
                    if (findings.isEmpty()) Action.OPEN_LINK to listOf(Action.COPY, Action.CLOSE)
                    else Action.COPY to listOf(Action.OPEN_LINK, Action.CLOSE)
                is QrContent.Wifi -> Action.OPEN_WIFI_SETTINGS to
                    listOfNotNull(Action.COPY_WIFI_PASSWORD.takeIf { content.password != null }, Action.CLOSE)
                is QrContent.Phone -> Action.OPEN_DIALER to listOf(Action.CLOSE)
                is QrContent.Sms -> Action.OPEN_SMS to listOf(Action.CLOSE)
                is QrContent.Contact -> Action.ADD_CONTACT to listOf(Action.CLOSE)
                is QrContent.Crypto, is QrContent.Pix, is QrContent.PlainText -> Action.COPY to listOf(Action.CLOSE)
            }
    }
}
