package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.rules.AccountLinkRules
import com.mandacaru.qrscanner.core.rules.KnownTypeRules

object Classifier {
    /** No whitespace, a URI scheme, a colon and something after it: content another app would handle. */
    private val URI_LIKE = Regex("^[A-Za-z][A-Za-z0-9+.-]*:\\S+$")

    /**
     * The order matters. Login and device-link codes are checked first so they can never be
     * classified as a harmless type. Anything else that looks like a URI is treated with
     * caution as "opens another app"; the rest is plain text.
     */
    fun classify(raw: String): QrContent {
        val text = raw.trim()
        AccountLinkRules.match(text)?.let { return QrContent.AccountLink(it) }
        KnownTypeRules.match(text)?.let { return it }
        // Classified again from the start, so it goes through the login barrier like any web address.
        // Before the URI check, which would read "exemplo.com:443/x" as a scheme named "exemplo.com".
        if (WebAddress.isBareWebAddress(text)) return classify("https://$text")
        if (URI_LIKE.matches(text)) return QrContent.OtherApp(text.substringBefore(':').lowercase(), text)
        return QrContent.PlainText(text)
    }
}
