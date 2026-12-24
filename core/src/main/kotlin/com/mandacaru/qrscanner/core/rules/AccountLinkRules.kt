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
        // Telegram goes by how the address starts, so "loginx" is a login there too.
        "tg" -> AccountApp.TELEGRAM.takeIf { afterScheme(text).startsWith("login", ignoreCase = true) }
        "sgnl" -> AccountApp.SIGNAL.takeIf { host(text).equals("linkdevice", ignoreCase = true) }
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
                // The decoded value can hold a whole address, not just the name of a scheme.
                .forEach { scheme -> matchUri(scheme.substringBefore(':'), "$scheme:$data")?.let { return it } }
        }
        return match(data)
    }

    /** What follows "scheme:", without any leading slashes. */
    private fun afterScheme(text: String): String = text.substringAfter(':').trimStart('/')

    /**
     * The host, read the way Android's Uri.getHost does, since that is what picks the app: it ends
     * at a slash or backslash, and user info, port and percent escapes do not hide it. Compare it
     * with ignoreCase, as Android does: lowercase() keeps a dotless i apart from "i".
     */
    private fun host(text: String): String {
        val authority = afterScheme(text).takeWhile { it !in "/\\?#" }
        return WebAddress.percentDecode(authority.substringAfterLast('@').substringBefore(':'))
    }

    private val DISCORD_HOSTS = setOf("discord.com", "ptb.discord.com", "canary.discord.com", "discordapp.com")
}
