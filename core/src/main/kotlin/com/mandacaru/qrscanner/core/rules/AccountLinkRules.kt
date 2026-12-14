package com.mandacaru.qrscanner.core.rules

import com.mandacaru.qrscanner.core.AccountApp
import com.mandacaru.qrscanner.core.WebAddress

/**
 * Recognizes QR codes that log in to, or link a new device to, a messaging account.
 * Each format comes from a public source (see the classifier tests).
 * Matching ignores case and whether "//" follows the scheme, and also looks inside
 * Android intent:// wrappers, so trivial rewrites of a code do not slip past.
 */
internal object AccountLinkRules {

    fun match(text: String): AccountApp? {
        val scheme = text.substringBefore(':', missingDelimiterValue = "").lowercase()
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
        val host = address.asciiHost?.removeSuffix(".")?.removePrefix("www.") ?: return null
        val path = address.path.lowercase()
        return when {
            host in DISCORD_HOSTS && path.startsWith("/ra/") -> AccountApp.DISCORD
            host == "wa.me" && path.trimEnd('/') == "/settings/linked_devices" -> AccountApp.WHATSAPP
            else -> null
        }
    }

    /** intent://login?token=x#Intent;scheme=tg;end is read as tg://login?token=x. */
    private fun matchIntent(text: String): AccountApp? {
        val body = text.substringAfter(':').substringBefore("#Intent")
        val scheme = text.substringAfter("#Intent", missingDelimiterValue = "")
            .split(';')
            .firstOrNull { it.startsWith("scheme=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.lowercase()
            ?: return null
        if (scheme == "intent") return null
        return matchUri(scheme, "$scheme:$body")
    }

    /** The first path segment after "scheme:", ignoring any leading slashes. */
    private fun firstSegment(text: String): String =
        text.substringAfter(':').trimStart('/').takeWhile { it !in "/?#" }.lowercase()

    private val DISCORD_HOSTS = setOf("discord.com", "ptb.discord.com", "canary.discord.com", "discordapp.com")
}
