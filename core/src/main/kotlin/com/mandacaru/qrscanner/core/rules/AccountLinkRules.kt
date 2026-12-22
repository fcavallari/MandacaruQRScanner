package com.mandacaru.qrscanner.core.rules

import com.mandacaru.qrscanner.core.AccountApp
import com.mandacaru.qrscanner.core.WebAddress

/**
 * Recognizes QR codes that log in to, or link a new device to, a messaging account.
 * Each format comes from a public source (see the classifier tests).
 * Matching ignores case and whether "//" follows the scheme, reads web addresses the way a
 * browser does, and looks inside Android intent: wrappers, so rewrites of a code do not slip past.
 */
internal object AccountLinkRules {

    fun match(text: String): AccountApp? {
        val scheme = WebAddress.withoutTabsAndNewlines(text.substringBefore(':', missingDelimiterValue = "")).lowercase()
        if (scheme.isEmpty()) return null
        return if (scheme == "intent") matchIntent(text) else matchUri(scheme, text)
    }

    private fun matchUri(scheme: String, text: String): AccountApp? = when (scheme) {
        "tg" -> AccountApp.TELEGRAM.takeIf { firstSegment(text) == "login" }
        "sgnl" -> AccountApp.SIGNAL.takeIf { firstSegment(text) == "linkdevice" }
        "tsdevice" -> AccountApp.SIGNAL
        "http", "https" -> matchWeb(text)
        else -> null
    }

    private fun matchWeb(text: String): AccountApp? {
        val address = WebAddress.parse(text)
        val host = address.asciiHost?.removePrefix("www.") ?: return null
        val path = address.path.lowercase()
        return when {
            host in DISCORD_HOSTS && path.startsWith("/ra/") -> AccountApp.DISCORD
            host == "wa.me" && path.trimEnd('/') == "/settings/linked_devices" -> AccountApp.WHATSAPP
            else -> null
        }
    }

    /**
     * Reads an intent: URI the way Android's Intent.parseUri does: the "#Intent;" part starts at
     * the last '#', its values are percent-decoded, and without scheme= the text after "intent:"
     * is the address itself. Every scheme= the wrapper names is checked, not only the one Android
     * would pick, so a wrapper built to confuse the reader is blocked rather than let through.
     */
    private fun matchIntent(text: String): AccountApp? {
        val hash = text.lastIndexOf('#')
        val hasIntentPart = hash >= 0 && text.startsWith("#Intent;", startIndex = hash, ignoreCase = true)
        val data = (if (hasIntentPart) text.substring(0, hash) else text).substringAfter(':')
        if (hasIntentPart) {
            text.substring(hash + "#Intent;".length).split(';')
                .filter { it.startsWith("scheme=", ignoreCase = true) }
                .map { WebAddress.percentDecode(it.substringAfter('=')).lowercase() }
                .filter { it.isNotEmpty() && it != "intent" }
                .forEach { scheme -> matchUri(scheme, "$scheme:$data")?.let { return it } }
        }
        return match(data)
    }

    /** The first path segment after "scheme:", ignoring any leading slashes. */
    private fun firstSegment(text: String): String =
        text.substringAfter(':').trimStart('/').takeWhile { it !in "/?#" }.lowercase()

    private val DISCORD_HOSTS = setOf("discord.com", "ptb.discord.com", "canary.discord.com", "discordapp.com")
}
