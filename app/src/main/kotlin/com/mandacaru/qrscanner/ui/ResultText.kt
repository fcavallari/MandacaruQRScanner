package com.mandacaru.qrscanner.ui

import androidx.annotation.StringRes
import com.mandacaru.qrscanner.R
import com.mandacaru.qrscanner.core.AccountApp
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.Coin
import com.mandacaru.qrscanner.core.ContentKind
import com.mandacaru.qrscanner.core.LinkFinding
import com.mandacaru.qrscanner.core.PixKeyType
import com.mandacaru.qrscanner.core.mandacaru.Refusal
import com.mandacaru.qrscanner.core.mandacaru.RemoteVerdict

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
        LinkFinding.DOMAIN_LOOKALIKE -> R.string.finding_domain_lookalike
        LinkFinding.USER_INFO -> R.string.finding_user_info
        LinkFinding.OBSCURED_ADDRESS -> R.string.finding_obscured_address
        LinkFinding.UNENCRYPTED_HTTP -> R.string.finding_unencrypted_http
        LinkFinding.UNVERIFIED_ADDRESS -> R.string.finding_unverified_address
    }

    @StringRes
    fun appName(app: AccountApp): Int = when (app) {
        AccountApp.TELEGRAM -> R.string.app_telegram
        AccountApp.SIGNAL -> R.string.app_signal
        AccountApp.WHATSAPP -> R.string.app_whatsapp
        AccountApp.DISCORD -> R.string.app_discord
    }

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

    @StringRes
    fun pixKeyType(type: PixKeyType): Int = when (type) {
        PixKeyType.CPF -> R.string.pix_key_cpf
        PixKeyType.CNPJ -> R.string.pix_key_cnpj
        PixKeyType.PHONE -> R.string.pix_key_phone
        PixKeyType.EMAIL -> R.string.pix_key_email
        PixKeyType.RANDOM -> R.string.pix_key_random
        PixKeyType.OTHER -> R.string.pix_key_other
    }

    /** Never green and never "seguro": "safe" only means Mandacaru found nothing. */
    @StringRes
    fun verdict(verdict: RemoteVerdict): Int = when (verdict) {
        RemoteVerdict.MALICIOUS -> R.string.remote_verdict_malicious
        RemoteVerdict.SUSPICIOUS -> R.string.remote_verdict_suspicious
        RemoteVerdict.SAFE -> R.string.remote_verdict_safe
        RemoteVerdict.UNKNOWN -> R.string.remote_verdict_unknown
    }

    @StringRes
    fun historyVerdict(verdict: RemoteVerdict): Int = when (verdict) {
        RemoteVerdict.MALICIOUS -> R.string.history_verdict_malicious
        RemoteVerdict.SUSPICIOUS -> R.string.history_verdict_suspicious
        RemoteVerdict.SAFE -> R.string.history_verdict_safe
        RemoteVerdict.UNKNOWN -> R.string.history_verdict_unknown
    }

    /** A rate limit with a known wait takes the minutes as its argument; see [rateLimitMinutes]. */
    @StringRes
    fun refusal(refusal: Refusal): Int = when (refusal) {
        Refusal.NotInvited -> R.string.refusal_not_invited
        Refusal.SignInAgain -> R.string.refusal_sign_in_again
        is Refusal.RateLimited ->
            if (refusal.retryAfterSeconds != null) R.string.refusal_rate_limited else R.string.refusal_rate_limited_later
        Refusal.HostNotAllowed -> R.string.refusal_host_not_allowed
        Refusal.NotAWebLink -> R.string.refusal_not_a_web_link
        is Refusal.Unavailable -> R.string.refusal_unavailable
        Refusal.NoInternet -> R.string.refusal_no_internet
        Refusal.Unknown -> R.string.refusal_unknown
    }

    /** Whole minutes, rounded up, so the person never tries again too early. */
    fun rateLimitMinutes(seconds: Int): Int = ((seconds + 59) / 60).coerceAtLeast(1)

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
