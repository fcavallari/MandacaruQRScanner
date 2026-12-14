package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.LinkFinding.APK
import com.mandacaru.qrscanner.core.LinkFinding.IP_HOST
import com.mandacaru.qrscanner.core.LinkFinding.PUNYCODE
import com.mandacaru.qrscanner.core.LinkFinding.SHORTENER
import com.mandacaru.qrscanner.core.LinkFinding.UNVERIFIED_ADDRESS
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkChecksTest {

    private fun check(url: String) = LinkChecks.check(url).toSet()

    @Test
    fun plainLinkHasNoFindings() {
        assertEquals(emptySet(), check("https://exemplo.com/pagina?x=1"))
        assertEquals(emptySet(), check("https://user:pw@exemplo.com:8443/"))
    }

    @Test
    fun shorteners() {
        assertEquals(setOf(SHORTENER), check("https://qrco.de/abc"))
        assertEquals(setOf(SHORTENER), check("https://sub.bit.ly/x"))
        assertEquals(setOf(SHORTENER), check("HTTPS://BIT.LY/x"))
    }

    @Test
    fun lookalikeOfShortenerIsNotShortener() {
        assertEquals(emptySet(), check("https://bit.ly.exemplo.com"))
        assertEquals(emptySet(), check("https://notbit.ly/x"))
    }

    @Test
    fun punycode() {
        assertEquals(setOf(PUNYCODE), check("https://xn--pypal-4ve.com"))
    }

    @Test
    fun unicodeLookalikeIsPunycode() {
        // "аpple.com" with a Cyrillic "а"
        assertEquals(setOf(PUNYCODE), check("https://аpple.com/login"))
    }

    @Test
    fun unverifiableAddress() {
        assertEquals(setOf(UNVERIFIED_ADDRESS), check("https://exa mple.com/"))
        assertEquals(setOf(UNVERIFIED_ADDRESS), check("http://"))
        assertEquals(setOf(UNVERIFIED_ADDRESS), check("https:///caminho"))
    }

    @Test
    fun ipHosts() {
        assertEquals(setOf(IP_HOST), check("http://192.168.0.10/login"))
        assertEquals(setOf(IP_HOST), check("http://192.168.0.10:8080"))
        assertEquals(setOf(IP_HOST), check("http://[2001:db8::1]/"))
        assertEquals(setOf(IP_HOST), check("http://[2001:db8::1]:8080/"))
    }

    @Test
    fun apk() {
        assertEquals(setOf(APK), check("https://exemplo.com/app.apk?v=2"))
        assertEquals(setOf(APK), check("https://exemplo.com/APK.APK"))
        assertEquals(setOf(APK), check("https://exemplo.com/baixar/app.apk#topo"))
    }

    @Test
    fun apkInNameButNotExtensionIsNotApk() {
        assertEquals(emptySet(), check("https://exemplo.com/apk-guia"))
        assertEquals(emptySet(), check("https://exemplo.com/pagina?f=app.apk"))
    }

    @Test
    fun hostIsTheOneAfterTheLastAt() {
        assertEquals(setOf(SHORTENER), check("https://exemplo.com@bit.ly/x"))
        assertEquals(emptySet(), check("https://bit.ly@exemplo.com/"))
    }

    // A browser treats a backslash as a slash, so the host ends before it.
    @Test
    fun backslashDoesNotHideTheRealHost() {
        assertEquals(setOf(SHORTENER), check("https://bit.ly\\@exemplo.com/x"))
        assertEquals(setOf(IP_HOST), check("https://203.0.113.5\\@exemplo.com/"))
        assertEquals(setOf(PUNYCODE), check("https://xn--pple-43d.com\\@exemplo.com/"))
    }

    // A browser reads a host ending in a number as an IPv4 address.
    @Test
    fun obfuscatedIpHosts() {
        for (url in listOf("http://3221225985/", "http://192.1/", "http://0xC0.0.2.1/", "http://192.0.2.1./")) {
            assertEquals(setOf(IP_HOST), check(url), url)
        }
    }

    @Test
    fun trailingDotHostIsStillChecked() {
        assertEquals(setOf(SHORTENER), check("https://bit.ly./x"))
    }

    @Test
    fun encodedApkIsApk() {
        assertEquals(setOf(APK), check("https://exemplo.com/app%2Eapk"))
    }

    @Test
    fun severalFindingsAtOnce() {
        assertEquals(setOf(SHORTENER, APK), check("https://bit.ly/app.apk"))
    }
}
