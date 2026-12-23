package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.rules.BrazilianDomainRules

/** Warning signs that can be spotted in a link without going online. */
enum class LinkFinding {
    SHORTENER,
    PUNYCODE,
    IP_HOST,
    APK,
    DOMAIN_LOOKALIKE,
    USER_INFO,
    OBSCURED_ADDRESS,
    UNENCRYPTED_HTTP,

    /** The address could not be read, so none of the other checks could run. */
    UNVERIFIED_ADDRESS,
}

object LinkChecks {
    private val SHORTENERS = setOf(
        "qrco.de", "me-qr.com", "qrs.ly", "bit.ly", "tinyurl.com", "cutt.ly", "is.gd", "t.ly", "rebrand.ly",
        "t.co", "tiny.cc", "ow.ly", "rb.gy", "shorturl.at", "encurtador.com.br", "abre.ai",
    )

    fun check(url: String): List<LinkFinding> = check(WebAddress.parse(url))

    internal fun check(address: WebAddress): List<LinkFinding> {
        val host = address.asciiHost ?: return listOf(LinkFinding.UNVERIFIED_ADDRESS)
        return buildList {
            if (!address.isIp && BrazilianDomainRules.resemblesReference(host)) add(LinkFinding.DOMAIN_LOOKALIKE)
            if (address.hasUserInfo) add(LinkFinding.USER_INFO)
            if (address.hasObscuredAuthority) add(LinkFinding.OBSCURED_ADDRESS)
            if (SHORTENERS.any { host == it || host.endsWith(".$it") }) add(LinkFinding.SHORTENER)
            if (!address.isIp && host.split('.').any { it.startsWith("xn--") }) add(LinkFinding.PUNYCODE)
            if (address.isIp) add(LinkFinding.IP_HOST)
            if (address.path.lowercase().endsWith(".apk")) add(LinkFinding.APK)
            if (address.usesHttp) add(LinkFinding.UNENCRYPTED_HTTP)
        }
    }
}
