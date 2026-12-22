package com.mandacaru.qrscanner.core

enum class AccountApp { TELEGRAM, SIGNAL, WHATSAPP, DISCORD }

enum class Coin { BITCOIN, ETHEREUM, LITECOIN }

enum class ContentKind {
    ACCOUNT_LINK, LINK, WIFI, PHONE, SMS, CRYPTO, CONTACT, PIX, OTHER_APP, PLAIN_TEXT,
}

sealed interface QrContent {
    val kind: ContentKind

    /**
     * A login or device-link code. It deliberately keeps no copy of the scanned text:
     * that text is an account token and must never be shown, copied or stored.
     */
    data class AccountLink(val app: AccountApp) : QrContent {
        override val kind get() = ContentKind.ACCOUNT_LINK
    }

    data class Link(val url: String) : QrContent {
        override val kind get() = ContentKind.LINK
    }

    data class Wifi(val ssid: String, val security: String?, val password: String?) : QrContent {
        override val kind get() = ContentKind.WIFI
    }

    data class Phone(val number: String) : QrContent {
        override val kind get() = ContentKind.PHONE
    }

    data class Sms(val number: String, val message: String?) : QrContent {
        override val kind get() = ContentKind.SMS
    }

    data class Crypto(val coin: Coin, val address: String) : QrContent {
        override val kind get() = ContentKind.CRYPTO
    }

    data class Contact(val name: String?, val phone: String?, val email: String?) : QrContent {
        override val kind get() = ContentKind.CONTACT
    }

    /** [payload] is what "Pix copia e cola" copies; [code] is what it says, or null when it cannot be read. */
    data class Pix(val payload: String) : QrContent {
        override val kind get() = ContentKind.PIX
        val code: PixCode? by lazy { PixCode.parse(payload) }

        /** A check code that does not match, or a finding on the provider address. An unreadable code has its own sentence. */
        val hasWarning: Boolean get() = code?.let { !it.crcValid || it.providerFindings.isNotEmpty() } == true
    }

    data class OtherApp(val scheme: String, val uri: String) : QrContent {
        override val kind get() = ContentKind.OTHER_APP
    }

    data class PlainText(val text: String) : QrContent {
        override val kind get() = ContentKind.PLAIN_TEXT
    }
}
