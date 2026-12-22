package com.mandacaru.qrscanner.core.rules

import com.mandacaru.qrscanner.core.Coin
import com.mandacaru.qrscanner.core.QrContent
import com.mandacaru.qrscanner.core.WebAddress

internal object KnownTypeRules {

    /** Anything else is text, which the screen would say as the app's own sentence. */
    private val PHONE_NUMBER = Regex("^[0-9+*#(). -]{1,30}$")

    fun match(text: String): QrContent? = when {
        WebAddress.isWebAddress(text) -> QrContent.Link(text)
        text.startsWith("WIFI:", ignoreCase = true) -> wifi(text)
        text.startsWith("tel:", ignoreCase = true) ->
            QrContent.Phone(text.substring(4)).takeIf { PHONE_NUMBER.matches(it.number) }
        text.startsWith("smsto:", ignoreCase = true) ->
            smsTo(text.substring(6)).takeIf { PHONE_NUMBER.matches(it.number) }
        text.startsWith("sms:", ignoreCase = true) ->
            sms(text.substring(4)).takeIf { PHONE_NUMBER.matches(it.number) }
        text.startsWith("BEGIN:VCARD", ignoreCase = true) -> vCard(text)
        text.startsWith("MECARD:", ignoreCase = true) -> meCard(text.substring(7))
        isPix(text) -> QrContent.Pix(text)
        else -> crypto(text)
    }

    private fun isPix(text: String) =
        text.startsWith("000201") && text.contains("br.gov.bcb.pix", ignoreCase = true)

    private val COINS = mapOf("bitcoin" to Coin.BITCOIN, "ethereum" to Coin.ETHEREUM, "litecoin" to Coin.LITECOIN)

    private fun crypto(text: String): QrContent? {
        val coin = COINS[text.substringBefore(':', missingDelimiterValue = "").lowercase()] ?: return null
        val address = text.substringAfter(':').trimStart('/').substringBefore('?')
        return QrContent.Crypto(coin, address)
    }

    private fun wifi(text: String): QrContent {
        val fields = splitFields(text.substring(5))
        return QrContent.Wifi(
            ssid = fields["S"].orEmpty(),
            security = fields["T"]?.takeIf { it.isNotEmpty() },
            password = fields["P"]?.takeIf { it.isNotEmpty() },
        )
    }

    private fun smsTo(rest: String) = QrContent.Sms(
        number = rest.substringBefore(':'),
        message = rest.substringAfter(':', missingDelimiterValue = "").takeIf { it.isNotEmpty() },
    )

    private fun sms(rest: String) = QrContent.Sms(
        number = rest.substringBefore('?'),
        message = rest.substringAfter('?', missingDelimiterValue = "")
            .split('&')
            .firstOrNull { it.startsWith("body=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.takeIf { it.isNotEmpty() },
    )

    private fun vCard(text: String): QrContent {
        val lines = text.lines().map { it.trim() }
        fun value(property: String) = lines
            .firstOrNull { it.substringBefore(':').substringBefore(';').equals(property, ignoreCase = true) }
            ?.substringAfter(':')
            ?.takeIf { it.isNotEmpty() }
        return QrContent.Contact(name = value("FN") ?: value("N"), phone = value("TEL"), email = value("EMAIL"))
    }

    private fun meCard(rest: String): QrContent {
        val fields = splitFields(rest)
        return QrContent.Contact(name = fields["N"], phone = fields["TEL"], email = fields["EMAIL"])
    }

    /** Splits "K:v;K2:v2;;" into a map, honoring backslash escapes. First value of a key wins. */
    private fun splitFields(body: String): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        val current = StringBuilder()
        var escaped = false
        fun flush() {
            val field = current.toString()
            current.clear()
            val key = field.substringBefore(':', missingDelimiterValue = "").uppercase()
            if (key.isNotEmpty() && key !in fields) fields[key] = field.substringAfter(':')
        }
        for (c in body) {
            when {
                escaped -> { current.append(c); escaped = false }
                c == '\\' -> escaped = true
                c == ';' -> flush()
                else -> current.append(c)
            }
        }
        flush()
        return fields
    }
}
