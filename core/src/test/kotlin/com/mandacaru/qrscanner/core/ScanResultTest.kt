package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.Action.ADD_CONTACT
import com.mandacaru.qrscanner.core.Action.CLOSE
import com.mandacaru.qrscanner.core.Action.COPY
import com.mandacaru.qrscanner.core.Action.COPY_WIFI_PASSWORD
import com.mandacaru.qrscanner.core.Action.OPEN_DIALER
import com.mandacaru.qrscanner.core.Action.OPEN_LINK
import com.mandacaru.qrscanner.core.Action.OPEN_OTHER_APP
import com.mandacaru.qrscanner.core.Action.OPEN_SMS
import com.mandacaru.qrscanner.core.Action.OPEN_WIFI_SETTINGS
import com.mandacaru.qrscanner.core.mandacaru.RemoteVerdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScanResultTest {

    private fun scan(raw: String) = ScanResult.of(raw)

    @Test
    fun barrierOffersOnlyClose() {
        val result = scan("tg://login?token=abc")
        assertEquals(CLOSE, result.primary)
        assertEquals(emptyList(), result.secondary)
        assertTrue(result.hasWarning)
    }

    @Test
    fun otherAppKeepsOpenAsSecondary() {
        val result = scan("meuapp://qualquer")
        assertEquals(CLOSE, result.primary)
        assertEquals(listOf(OPEN_OTHER_APP), result.secondary)
        assertTrue(result.hasWarning)
    }

    @Test
    fun flaggedLinkMakesCopyPrimary() {
        val result = scan("https://exemplo.com/app.apk")
        assertEquals(listOf(LinkFinding.APK), result.findings)
        assertEquals(COPY, result.primary)
        assertEquals(listOf(OPEN_LINK, CLOSE), result.secondary)
        assertFalse(result.nothingSuspicious)
        assertTrue(result.hasWarning)
    }

    @Test
    fun cleanLinkMakesOpenPrimary() {
        val result = scan("https://exemplo.com")
        assertEquals(OPEN_LINK, result.primary)
        assertEquals(listOf(COPY, CLOSE), result.secondary)
        assertTrue(result.nothingSuspicious)
        assertFalse(result.hasWarning)
    }

    @Test
    fun unverifiableLinkIsNeverNothingSuspicious() {
        val result = scan("https://exa mple.com/")
        assertEquals(listOf(LinkFinding.UNVERIFIED_ADDRESS), result.findings)
        assertEquals(COPY, result.primary)
        assertEquals(listOf(OPEN_LINK, CLOSE), result.secondary)
        assertFalse(result.nothingSuspicious)
    }

    @Test
    fun otherKnownTypes() {
        val wifi = scan("WIFI:T:WPA;S:Casa;P:senha;;")
        assertEquals(OPEN_WIFI_SETTINGS, wifi.primary)
        assertEquals(listOf(COPY_WIFI_PASSWORD, CLOSE), wifi.secondary)

        val openWifi = scan("WIFI:T:nopass;S:Cafe;;")
        assertEquals(listOf(CLOSE), openWifi.secondary)

        assertEquals(OPEN_DIALER, scan("tel:+5511999999999").primary)
        assertEquals(OPEN_SMS, scan("smsto:+5511999999999:oi").primary)
        assertEquals(ADD_CONTACT, scan("MECARD:N:Maria;TEL:+5511988887777;;").primary)
    }

    @Test
    fun copyOnlyTypes() {
        for (raw in listOf("bitcoin:bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq", PixSample.STATIC, "apenas um texto")) {
            val result = scan(raw)
            assertEquals(COPY, result.primary, raw)
            assertEquals(listOf(CLOSE), result.secondary, raw)
        }
    }

    @Test
    fun cleanLinkFoundSafeRemotelyKeepsOpenPrimary() {
        val result = scan("https://exemplo.com").withRemote(RemoteVerdict.SAFE)
        assertEquals(OPEN_LINK, result.primary)
        assertEquals(listOf(COPY, CLOSE), result.secondary)
        assertFalse(result.hasWarning)
    }

    @Test
    fun unverifiedRemotelyMakesCopyPrimary() {
        val result = scan("https://exemplo.com").withRemote(RemoteVerdict.UNKNOWN)
        assertEquals(COPY, result.primary)
        assertEquals(listOf(OPEN_LINK, CLOSE), result.secondary)
        assertTrue(result.hasWarning)
    }

    @Test
    fun localFindingStillCountsWhenRemoteFoundNothing() {
        val result = scan("https://bit.ly/abc").withRemote(RemoteVerdict.SAFE)
        assertEquals(listOf(LinkFinding.SHORTENER), result.findings)
        assertEquals(COPY, result.primary)
        assertEquals(listOf(OPEN_LINK, CLOSE), result.secondary)
    }

    @Test
    fun alertVerdictsMakeCopyPrimary() {
        for (verdict in listOf(RemoteVerdict.SUSPICIOUS, RemoteVerdict.MALICIOUS)) {
            val result = scan("https://exemplo.com").withRemote(verdict)
            assertEquals(COPY, result.primary, verdict.name)
            assertEquals(listOf(OPEN_LINK, CLOSE), result.secondary, verdict.name)
        }
    }

    @Test
    fun nothingSuspiciousOnlyForCleanLinks() {
        assertFalse(scan("apenas um texto").nothingSuspicious)
        assertFalse(scan("tel:+5511999999999").nothingSuspicious)
    }
}
