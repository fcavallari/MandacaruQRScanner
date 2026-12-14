package com.mandacaru.qrscanner.core

import java.io.ByteArrayOutputStream
import java.net.IDN

/**
 * The parts of an http(s) address the safety checks need, extracted by hand.
 * java.net.URI is not used because it gives no host for a Unicode domain, which is
 * exactly the lookalike-domain case the checks must catch.
 *
 * Parsing follows what a browser does with the same text (the WHATWG URL rules), so the
 * checks look at the host and path the browser will actually open: tabs and line breaks
 * are dropped, a backslash counts as a slash, and "." / ".." path segments are resolved.
 */
internal class WebAddress private constructor(
    /** Lowercase ASCII host without a trailing dot, or null when the host is missing or not a valid domain. */
    val asciiHost: String?,
    /** True when the host is an IPv4 or bracketed IPv6 address. */
    val isIp: Boolean,
    /** Path without query or fragment, percent-decoded, with dot segments resolved and repeated slashes collapsed. */
    val path: String,
) {
    companion object {
        private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
        private val ASCII_HOST = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)*\\.?$")
        private val DECIMAL = Regex("^[0-9]+$")
        private val HEX = Regex("^0x[0-9a-f]*$")

        fun isWebAddress(text: String): Boolean = SCHEME.containsMatchIn(text)

        fun parse(url: String): WebAddress {
            val cleaned = url.filterNot { it == '\t' || it == '\n' || it == '\r' }.replace('\\', '/')
            val afterScheme = SCHEME.replaceFirst(cleaned, "")
            val authorityEnd = afterScheme.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) afterScheme.length else it }
            val authority = afterScheme.substring(0, authorityEnd).substringAfterLast('@')
            val rest = afterScheme.substring(authorityEnd)
            val path = if (rest.startsWith("/")) normalizePath(rest.substringBefore('?').substringBefore('#')) else ""

            if (authority.startsWith("[")) {
                val inside = authority.substringAfter('[').substringBefore(']', missingDelimiterValue = "")
                val valid = inside.isNotEmpty() && inside.all { it.isLetterOrDigit() || it == ':' || it == '.' }
                return WebAddress(if (valid) "[${inside.lowercase()}]" else null, isIp = valid, path)
            }

            val host = authority.substringBefore(':')
            val ascii = toAscii(host)
            return WebAddress(ascii, isIp = ascii != null && endsInNumber(ascii), path)
        }

        /**
         * A browser reads a host whose last label is a number as an IPv4 address, so
         * 3221225985, 192.1 and 0xC0.0.2.1 all point at an IP, not at a domain.
         */
        private fun endsInNumber(host: String): Boolean {
            val last = host.substringAfterLast('.')
            return DECIMAL.matches(last) || HEX.matches(last)
        }

        private fun toAscii(host: String): String? {
            if (host.isEmpty()) return null
            val ascii = try {
                IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase()
            } catch (e: IllegalArgumentException) {
                return null
            }
            return ascii.takeIf { ASCII_HOST.matches(it) }?.removeSuffix(".")
        }

        private fun normalizePath(raw: String): String {
            val segments = ArrayDeque<String>()
            for (segment in percentDecode(raw).split('/')) {
                when (segment) {
                    "", "." -> Unit
                    ".." -> segments.removeLastOrNull()
                    else -> segments.addLast(segment)
                }
            }
            val trailingSlash = raw.endsWith("/") && segments.isNotEmpty()
            return segments.joinToString("/", prefix = "/", postfix = if (trailingSlash) "/" else "")
        }

        /** Decodes %XX escapes byte by byte as UTF-8, leaving malformed escapes as written. */
        fun percentDecode(text: String): String {
            if ('%' !in text) return text
            val bytes = ByteArrayOutputStream()
            var i = 0
            while (i < text.length) {
                val c = text[i]
                val isEscape = c == '%' && i + 2 < text.length && isHexDigit(text[i + 1]) && isHexDigit(text[i + 2])
                if (isEscape) {
                    bytes.write(text.substring(i + 1, i + 3).toInt(16))
                    i += 3
                } else {
                    bytes.write(c.toString().toByteArray(Charsets.UTF_8))
                    i += 1
                }
            }
            return bytes.toString(Charsets.UTF_8.name())
        }

        private fun isHexDigit(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
    }
}
