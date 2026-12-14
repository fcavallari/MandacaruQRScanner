package com.mandacaru.qrscanner.ui

import androidx.annotation.StringRes
import com.mandacaru.qrscanner.R
import com.mandacaru.qrscanner.core.AccountApp
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.Coin
import com.mandacaru.qrscanner.core.ContentKind
import com.mandacaru.qrscanner.core.LinkFinding

/** Maps the core's structured result to the Portuguese texts in strings.xml. */
object ResultText {

    @StringRes
    fun kind(kind: ContentKind): Int = when (kind) {
        ContentKind.ACCOUNT_LINK -> R.string.kind_account_link
        ContentKind.LINK -> R.string.kind_link
        ContentKind.WIFI -> R.string.kind_wifi
        ContentKind.PHONE -> R.string.kind_phone
        ContentKind.SMS -> R.string.kind_sms
        ContentKind.CRYPTO -> R.string.kind_crypto
        ContentKind.CONTACT -> R.string.kind_contact
        ContentKind.PIX -> R.string.kind_pix
        ContentKind.OTHER_APP -> R.string.kind_other_app
        ContentKind.PLAIN_TEXT -> R.string.kind_plain_text
    }

    @StringRes
    fun finding(finding: LinkFinding): Int = when (finding) {
        LinkFinding.SHORTENER -> R.string.finding_shortener
        LinkFinding.PUNYCODE -> R.string.finding_punycode
        LinkFinding.IP_HOST -> R.string.finding_ip_host
        LinkFinding.APK -> R.string.finding_apk
        LinkFinding.UNVERIFIED_ADDRESS -> R.string.finding_unverified_address
    }

    @StringRes
    fun appName(app: AccountApp): Int = when (app) {
        AccountApp.TELEGRAM -> R.string.app_telegram
        AccountApp.SIGNAL -> R.string.app_signal
        AccountApp.WHATSAPP -> R.string.app_whatsapp
        AccountApp.DISCORD -> R.string.app_discord
    }

    /** Where linking a device legitimately happens, inside each app. */
    @StringRes
    fun barrierWhere(app: AccountApp): Int = when (app) {
        AccountApp.TELEGRAM -> R.string.barrier_where_telegram
        AccountApp.SIGNAL -> R.string.barrier_where_signal
        AccountApp.WHATSAPP -> R.string.barrier_where_whatsapp
        AccountApp.DISCORD -> R.string.barrier_where_discord
    }

    @StringRes
    fun coin(coin: Coin): Int = when (coin) {
        Coin.BITCOIN -> R.string.coin_bitcoin
        Coin.ETHEREUM -> R.string.coin_ethereum
        Coin.LITECOIN -> R.string.coin_litecoin
    }

    /** With a warning on screen, any action that opens something says "Abrir mesmo assim". */
    @StringRes
    fun action(action: Action, hasWarning: Boolean): Int = when (action) {
        Action.CLOSE -> R.string.action_close
        Action.OPEN_LINK -> if (hasWarning) R.string.action_open_anyway else R.string.action_open_link
        Action.OPEN_OTHER_APP -> R.string.action_open_anyway
        Action.COPY -> R.string.action_copy
        Action.OPEN_WIFI_SETTINGS -> R.string.action_open_wifi_settings
        Action.COPY_WIFI_PASSWORD -> R.string.action_copy_wifi_password
        Action.OPEN_DIALER -> R.string.action_open_dialer
        Action.OPEN_SMS -> R.string.action_open_sms
        Action.ADD_CONTACT -> R.string.action_add_contact
    }
}
