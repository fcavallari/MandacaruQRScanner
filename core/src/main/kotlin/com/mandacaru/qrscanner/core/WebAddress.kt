package com.mandacaru.qrscanner.core

import java.net.IDN

/**
 * The parts of an http(s) address the safety checks need, extracted by hand.
 * java.net.URI is not used because it gives no host for a Unicode domain, which is
 * exactly the lookalike-domain case the checks must catch.
 */
internal class WebAddress private constructor(
    /** Lowercase ASCII host, or null when the host is missing or not a valid domain. */
    val asciiHost: String?,
    /** True when the host is an IPv4 or bracketed IPv6 address. */
    val isIp: Boolean,
    /** Path without query or fragment, as written. */
    val path: String,
) {
    companion object {
        private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
        private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        private val ASCII_HOST = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)*\\.?$")

        fun isWebAddress(text: String): Boolean = SCHEME.containsMatchIn(text)

        fun parse(url: String): WebAddress {
            val afterScheme = SCHEME.replaceFirst(url, "")
            val authorityEnd = afterScheme.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) afterScheme.length else it }
            val authority = afterScheme.substring(0, authorityEnd).substringAfterLast('@')
            val rest = afterScheme.substring(authorityEnd)
            val path = if (rest.startsWith("/")) rest.substringBefore('?').substringBefore('#') else ""

            if (authority.startsWith("[")) {
                val inside = authority.substringAfter('[').substringBefore(']', missingDelimiterValue = "")
                val valid = inside.isNotEmpty() && inside.all { it.isLetterOrDigit() || it == ':' || it == '.' }
                return WebAddress(if (valid) "[${inside.lowercase()}]" else null, isIp = valid, path)
            }

            val host = authority.substringBefore(':')
            val ascii = toAscii(host)
            return WebAddress(ascii, isIp = ascii != null && IPV4.matches(ascii), path)
        }

        private fun toAscii(host: String): String? {
            if (host.isEmpty()) return null
            val ascii = try {
                IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase()
            } catch (e: IllegalArgumentException) {
                return null
            }
            return ascii.takeIf { ASCII_HOST.matches(it) }
        }
    }
}
