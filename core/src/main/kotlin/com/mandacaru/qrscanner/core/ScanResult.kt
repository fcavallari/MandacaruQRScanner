package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.mandacaru.RemoteVerdict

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
    /** Mandacaru's verdict, once the person asked for it. */
    val remoteVerdict: RemoteVerdict? = null,
    /** Host read from the QR itself, shown apart from the full address. */
    val linkHost: String? = null,
) {
    val hasWarning: Boolean
        get() = content is QrContent.AccountLink || content is QrContent.OtherApp || findings.isNotEmpty() ||
            remoteVerdict?.isWarning == true || (content as? QrContent.Pix)?.hasWarning == true

    /** This result with Mandacaru's verdict counted as one more signal when choosing the main action. */
    fun withRemote(verdict: RemoteVerdict): ScanResult {
        if (content !is QrContent.Link) return this
        val (primary, secondary) = linkActions(warning = findings.isNotEmpty() || verdict.isWarning)
        return copy(primary = primary, secondary = secondary, remoteVerdict = verdict)
    }

    /** A link with no local or remote warning. Never means the site is safe. */
    val nothingSuspicious: Boolean
        get() = content is QrContent.Link && !hasWarning

    companion object {
        fun of(raw: String): ScanResult = of(Classifier.classify(raw))

        fun of(content: QrContent): ScanResult {
            val address = (content as? QrContent.Link)?.let { WebAddress.parse(it.url) }
            val findings = address?.let(LinkChecks::check).orEmpty()
            val (primary, secondary) = actionsFor(content, findings)
            return ScanResult(content, findings, primary, secondary, linkHost = address?.asciiHost)
        }

        private fun actionsFor(content: QrContent, findings: List<LinkFinding>): Pair<Action, List<Action>> =
            when (content) {
                // A login or device-link code can only be dismissed: never opened, never copied.
                is QrContent.AccountLink -> Action.CLOSE to emptyList()
                is QrContent.OtherApp -> Action.CLOSE to listOf(Action.OPEN_OTHER_APP)
                is QrContent.Link -> linkActions(warning = findings.isNotEmpty())
                is QrContent.Wifi -> Action.OPEN_WIFI_SETTINGS to
                    listOfNotNull(Action.COPY_WIFI_PASSWORD.takeIf { content.password != null }, Action.CLOSE)
                is QrContent.Phone -> Action.OPEN_DIALER to listOf(Action.CLOSE)
                is QrContent.Sms -> Action.OPEN_SMS to listOf(Action.CLOSE)
                is QrContent.Contact -> Action.ADD_CONTACT to listOf(Action.CLOSE)
                is QrContent.Crypto, is QrContent.Pix, is QrContent.PlainText -> Action.COPY to listOf(Action.CLOSE)
            }

        /** With any warning, opening drops to a secondary action. */
        private fun linkActions(warning: Boolean): Pair<Action, List<Action>> =
            if (warning) Action.COPY to listOf(Action.OPEN_LINK, Action.CLOSE)
            else Action.OPEN_LINK to listOf(Action.COPY, Action.CLOSE)
    }
}
