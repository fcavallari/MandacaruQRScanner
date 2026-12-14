package com.mandacaru.qrscanner.core

/** Apps whose login or device-link QR codes are blocked. */
enum class AccountApp { TELEGRAM, SIGNAL, WHATSAPP, DISCORD }

enum class Coin { BITCOIN, ETHEREUM, LITECOIN }

/** What a QR code contains, as the app understands it. */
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

    data class Crypto(val coin: Coin, val address: String, val uri: String) : QrContent {
        override val kind get() = ContentKind.CRYPTO
    }

    data class Contact(val name: String?, val phone: String?, val email: String?) : QrContent {
        override val kind get() = ContentKind.CONTACT
    }

    data class Pix(val payload: String) : QrContent {
        override val kind get() = ContentKind.PIX
    }

    /** Content that would open some other app the reader does not know. */
    data class OtherApp(val scheme: String, val uri: String) : QrContent {
        override val kind get() = ContentKind.OTHER_APP
    }

    data class PlainText(val text: String) : QrContent {
        override val kind get() = ContentKind.PLAIN_TEXT
    }
}
