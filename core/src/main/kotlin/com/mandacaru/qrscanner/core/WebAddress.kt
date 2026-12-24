package com.mandacaru.qrscanner.core

import java.io.ByteArrayOutputStream
import java.net.IDN
import java.net.URI
import java.net.URISyntaxException

/**
 * The parts of an http(s) address the safety checks need, extracted by hand.
 * java.net.URI is not used because it gives no host for a Unicode domain, which is
 * exactly the lookalike-domain case the checks must catch.
 *
 * This extracts the parts used by the offline checks. It applies some WHATWG URL rules, such as
 * decoding host escapes and treating backslashes as slashes. It does not resolve redirects.
 */
internal class WebAddress private constructor(
    /** Lowercase ASCII host without a trailing dot, or null when the host is missing or not a valid domain. */
    val asciiHost: String?,
    /** True when the host is an IPv4 or bracketed IPv6 address. */
    val isIp: Boolean,
    /** Path without query or fragment, percent-decoded, with dot segments resolved and repeated slashes collapsed. */
    val path: String,
    val hasUserInfo: Boolean,
    val hasObscuredAuthority: Boolean,
    val usesHttp: Boolean,
) {
    companion object {
        // Browsers skip any number of slashes or backslashes after the scheme, including none.
        private val SCHEME = Regex("""^https?:[/\\]*""", RegexOption.IGNORE_CASE)
        private val WEB_ADDRESS = Regex("""^https?:\S""", RegexOption.IGNORE_CASE)
        private val STANDARD_START = Regex("""^https?://(?![/\\])""", RegexOption.IGNORE_CASE)
        private val BARE_HOST = Regex("""^([\p{L}\p{M}\p{Nd}-]+\.)+\p{L}[\p{L}\p{M}\p{Nd}-]*(:[0-9]+)?$""")
        /** java.net.IDN (IDNA2003) rewrites or drops these, but browsers keep them. */
        private const val IDNA_DEVIATIONS = "\u00DF\u1E9E\u03C2\u200C\u200D"
        private val ASCII_HOST = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)*\\.?$")
        private val DECIMAL = Regex("^[0-9]+$")
        private val HEX = Regex("^0x[0-9a-f]*$")

        fun isWebAddress(text: String): Boolean = WEB_ADDRESS.containsMatchIn(withoutTabsAndNewlines(text))

        fun isBareWebAddress(text: String): Boolean =
            text.none { it.isWhitespace() } &&
                BARE_HOST.matches(text.takeWhile { it !in "/?#" }) &&
                (text.startsWith("www.", ignoreCase = true) || '/' in text)

        fun withoutTabsAndNewlines(text: String): String = text.filterNot { it == '\t' || it == '\n' || it == '\r' }

        fun parse(url: String): WebAddress {
            val cleaned = withoutTabsAndNewlines(url).replace('\\', '/')
            val afterScheme = SCHEME.replaceFirst(cleaned, "")
            val authority = afterScheme.takeWhile { it !in "/?#" }
            val hostAndPort = authority.substringAfterLast('@')
            val originalAuthority = SCHEME.replaceFirst(url, "").takeWhile { it !in "/?#" }
            val hasUserInfo = '@' in authority
            val changedAuthority = originalAuthority != authority
            val usesHttp = cleaned.startsWith("http:", ignoreCase = true)
            val rest = afterScheme.substring(authority.length)
            val path = if (rest.startsWith("/")) normalizePath(rest.substringBefore('?').substringBefore('#')) else ""

            val bracketed = hostAndPort.startsWith('[')
            val hostEnd = if (bracketed) hostAndPort.indexOf(']') + 1 else hostAndPort.indexOf(':')
            val rawHost = if (hostEnd == -1) hostAndPort else hostAndPort.substring(0, hostEnd)
            val portSuffix = hostAndPort.substring(rawHost.length)
            val ascii = when {
                !validPortSuffix(portSuffix) -> null
                bracketed -> ipv6Literal(rawHost)
                else -> toAscii(percentDecode(rawHost))
            }
            // Some Unicode characters map to plain ASCII during IDN conversion, including alternate dots.
            val mappedToAscii = rawHost.any { it.code > 127 } && ascii?.split('.')?.none { it.startsWith("xn--") } == true
            val obscured = !STANDARD_START.containsMatchIn(url) || changedAuthority || '%' in rawHost || mappedToAscii
            return WebAddress(ascii, ascii != null && (bracketed || endsInNumber(ascii)), path, hasUserInfo, obscured, usesHttp)
        }

        private fun validPortSuffix(suffix: String): Boolean {
            if (suffix.isEmpty() || suffix == ":") return true
            if (!suffix.startsWith(':')) return false
            val digits = suffix.drop(1)
            if (!digits.all { it in '0'..'9' }) return false
            val port = digits.trimStart('0').ifEmpty { "0" }.toIntOrNull() ?: return false
            return port <= 65535
        }

        private fun ipv6Literal(host: String): String? {
            if ('%' in host) return null
            return try {
                // URI checks literal IPv6 syntax without DNS. Domain names continue to use IDN.
                URI("https://$host").host?.lowercase()
            } catch (e: URISyntaxException) {
                null
            }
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
            if (host.isEmpty() || host.any { it in IDNA_DEVIATIONS }) return null
            val ascii = try {
                IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase()
            } catch (e: IllegalArgumentException) {
                return null
            }
            return ascii.removeSuffix(".").takeIf { it.length <= 253 && ASCII_HOST.matches(ascii) }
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
                val isEscape = text[i] == '%' && i + 2 < text.length && isHexDigit(text[i + 1]) && isHexDigit(text[i + 2])
                if (isEscape) {
                    bytes.write(text.substring(i + 1, i + 3).toInt(16))
                    i += 3
                } else {
                    val end = i + Character.charCount(text.codePointAt(i))
                    bytes.write(text.substring(i, end).toByteArray(Charsets.UTF_8))
                    i = end
                }
            }
            return bytes.toString(Charsets.UTF_8.name())
        }

        private fun isHexDigit(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
    }
}
