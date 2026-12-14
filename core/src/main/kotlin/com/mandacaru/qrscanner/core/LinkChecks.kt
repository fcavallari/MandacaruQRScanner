package com.mandacaru.qrscanner.core

/** Warning signs that can be spotted in a link without going online. */
enum class LinkFinding {
    SHORTENER,
    PUNYCODE,
    IP_HOST,
    APK,

    /** The address could not be read, so none of the other checks could run. */
    UNVERIFIED_ADDRESS,
}

object LinkChecks {
    private val SHORTENERS = setOf(
        "qrco.de", "me-qr.com", "qrs.ly", "bit.ly", "tinyurl.com", "cutt.ly", "is.gd", "t.ly", "rebrand.ly",
    )

    fun check(url: String): List<LinkFinding> {
        val address = WebAddress.parse(url)
        val host = address.asciiHost ?: return listOf(LinkFinding.UNVERIFIED_ADDRESS)
        return buildList {
            if (SHORTENERS.any { host == it || host.endsWith(".$it") }) add(LinkFinding.SHORTENER)
            if (!address.isIp && host.split('.').any { it.startsWith("xn--") }) add(LinkFinding.PUNYCODE)
            if (address.isIp) add(LinkFinding.IP_HOST)
            if (address.path.lowercase().endsWith(".apk")) add(LinkFinding.APK)
        }
    }
}
