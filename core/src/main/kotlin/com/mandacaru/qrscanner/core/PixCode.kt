package com.mandacaru.qrscanner.core

import java.math.BigDecimal

enum class PixKeyType { CPF, CNPJ, PHONE, EMAIL, RANDOM, OTHER }

/**
 * What a Pix QR (BR Code) says about itself, read on the phone (plan I1, first step).
 *
 * Every field was written by whoever generated the code, and anyone can compute a valid CRC, so
 * nothing here is verified: the screen says "o código diz", and the bank app has the last word.
 * A wrong CRC only means the text was changed or damaged after it was generated.
 */
data class PixCode(
    val receiverName: String?,
    val city: String?,
    /** As written in the code, such as "12.50". Null when the payer types the amount. */
    val amount: String?,
    /** Null on a dynamic code, which carries the provider's address instead. */
    val key: String?,
    val keyType: PixKeyType?,
    /** A dynamic code's address at the payment provider, which serves the final details. */
    val url: String?,
    val description: String?,
    val crcValid: Boolean,
) {
    val dynamic: Boolean get() = url != null

    private val providerAddress: WebAddress? by lazy {
        url?.let {
            when {
                WebAddress.isWebAddress(it) -> WebAddress.parse(it)
                OTHER_URL_SCHEME.containsMatchIn(it) -> null
                else -> WebAddress.parse("https://$it")
            }
        }
    }

    /** The host written in the code. Dynamic Pix normally omits the scheme. */
    val providerHost: String? get() = providerAddress?.asciiHost

    /** Local warnings about the address written in a dynamic code, without requesting its details. */
    val providerFindings: List<LinkFinding>
        get() = providerAddress?.let(LinkChecks::check)
            ?: if (dynamic) listOf(LinkFinding.UNVERIFIED_ADDRESS) else emptyList()

    /** The amount as "R$ 1.234,50", or null when there is none or it is not a plain number. */
    val amountBrl: String? get() = amount?.let(::formatBrl)

    /**
     * The key as it can be shown on screen. CPF, phone and e-mail belong to a person and are
     * partly hidden; CNPJ and random keys are shown whole.
     */
    val shownKey: String? get() = key?.let { k ->
        when (keyType) {
            PixKeyType.CPF -> "***.${k.substring(3, 6)}.${k.substring(6, 9)}-**"
            PixKeyType.CNPJ ->
                "${k.substring(0, 2)}.${k.substring(2, 5)}.${k.substring(5, 8)}/${k.substring(8, 12)}-${k.substring(12)}"
            PixKeyType.PHONE -> k.take(3) + " " + "•".repeat(k.length - 7) + k.takeLast(4)
            PixKeyType.EMAIL -> k.take(1) + "•••@" + k.substringAfter('@')
            else -> k
        }
    }

    companion object {
        private const val PIX_GUI = "br.gov.bcb.pix"
        private val OTHER_URL_SCHEME = Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE)

        /**
         * Reads [payload], or returns null when it is not a well-formed BR Code with a Pix account
         * template. Never throws: the input is whatever a sticker says.
         */
        fun parse(payload: String): PixCode? {
            val fields = tlv(payload) ?: return null
            val account = fields
                .filter { (id, _) -> id.toInt() in 26..51 }
                .firstNotNullOfOrNull { (_, value) ->
                    tlv(value)?.takeIf { sub -> sub.value("00")?.equals(PIX_GUI, ignoreCase = true) == true }
                }
                ?: return null
            val key = account.value("01")?.trim()?.ifEmpty { null }
            return PixCode(
                receiverName = fields.value("59")?.trim()?.ifEmpty { null },
                city = fields.value("60")?.trim()?.ifEmpty { null },
                amount = fields.value("54")?.trim()?.ifEmpty { null },
                key = key,
                keyType = key?.let(::keyType),
                url = account.value("25")?.trim()?.ifEmpty { null },
                description = account.value("02")?.trim()?.ifEmpty { null },
                crcValid = crcValid(payload, fields),
            )
        }

        /** CRC16-CCITT (polynomial 0x1021, start 0xFFFF) as four uppercase hex digits, as BR Code uses. */
        fun crc16(text: String): String {
            var crc = 0xFFFF
            for (byte in text.toByteArray(Charsets.UTF_8)) {
                crc = crc xor ((byte.toInt() and 0xFF) shl 8)
                repeat(8) {
                    crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1
                }
                crc = crc and 0xFFFF
            }
            return crc.toString(16).uppercase().padStart(4, '0')
        }

        /** The CRC must be the last field, four characters long, and cover everything before it. */
        private fun crcValid(payload: String, fields: List<Pair<String, String>>): Boolean {
            val (id, value) = fields.lastOrNull() ?: return false
            if (id != "63" || value.length != 4) return false
            return crc16(payload.dropLast(4)).equals(value, ignoreCase = true)
        }

        /** Splits EMV id-length-value fields. Null if any id or length is not two digits or runs past the end. */
        private fun tlv(text: String): List<Pair<String, String>>? {
            if (text.isEmpty()) return null
            val fields = mutableListOf<Pair<String, String>>()
            var i = 0
            while (i < text.length) {
                if (i + 4 > text.length) return null
                val id = text.substring(i, i + 2)
                val length = text.substring(i + 2, i + 4)
                if (!id.all { it in '0'..'9' } || !length.all { it in '0'..'9' }) return null
                val end = i + 4 + length.toInt()
                if (end > text.length) return null
                fields += id to text.substring(i + 4, end)
                i = end
            }
            return fields
        }

        /** The first field with [id]. */
        private fun List<Pair<String, String>>.value(id: String): String? = firstOrNull { it.first == id }?.second

        private val UUID = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        private val PHONE = Regex("^\\+[0-9]{8,15}$")
        private val DIGITS = Regex("^[0-9]+$")
        private val CNPJ = Regex("^[0-9A-Z]{12}[0-9]{2}$")

        private fun keyType(key: String): PixKeyType = when {
            '@' in key -> PixKeyType.EMAIL
            PHONE.matches(key) -> PixKeyType.PHONE
            DIGITS.matches(key) && key.length == 11 -> PixKeyType.CPF
            CNPJ.matches(key) -> PixKeyType.CNPJ
            UUID.matches(key) -> PixKeyType.RANDOM
            else -> PixKeyType.OTHER
        }

        private val AMOUNT = Regex("^[0-9]{1,13}(\\.[0-9]{1,2})?$")

        private fun formatBrl(amount: String): String? {
            if (!AMOUNT.matches(amount)) return null
            val plain = BigDecimal(amount).setScale(2).toPlainString()
            val whole = plain.substringBefore('.').reversed().chunked(3).joinToString(".").reversed()
            return "R$ $whole,${plain.substringAfter('.')}"
        }
    }
}
