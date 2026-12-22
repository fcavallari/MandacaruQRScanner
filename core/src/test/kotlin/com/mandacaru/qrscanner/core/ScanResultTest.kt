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
    fun brazilianLookalikesAndMisleadingAddressesDemoteOpening() {
        val urls = listOf(
            "https://coreios.test/",             // missing letter
            "https://corrieos.test/",            // adjacent letters swapped
            "https://correioos.test/",           // extra letter
            "https://c0rreios.test/",            // substituted character
            "https://correios.com.br.example.test/",
            "https://taxascorreios.test/",
            "https://taxa-correio.test/",
            "https://mercado-pago-suporte.test/",
            "https://gov.br.example.test/",
            "https://caixa.gov.br.example.test/",
            "https://%63orreios.test/",
            "https://info@example.test/",
            "http://example.test/",
        )
        for (url in urls) {
            val result = scan(url)
            assertTrue(result.hasWarning, url)
            assertEquals(COPY, result.primary, url)
            assertTrue(Action.OPEN_LINK in result.secondary, url)
            assertFalse(result.withRemote(RemoteVerdict.SAFE).nothingSuspicious, url)
        }
    }

    @Test
    fun comparisonsRespectOfficialBoundariesAndIgnoreUnrelatedWords() {
        val urls = listOf(
            "https://WWW.CORREIOS.COM.BR./", "https://www.gov.br/receitafederal",
            "https://www.detran.sc.gov.br/", "https://www.caixa.gov.br/", "https://banco.bradesco/",
            "https://blog.bb.com.br/", "https://www.nubank.com.br/", "https://www.mercadopago.com.br/",
            "https://guiadopix.test/", "https://caixa.test/", "https://gov.test/", "https://bb.test/",
            "https://correio.test/", "https://loja-de-correias.test/",
            "https://example.test/correios?url=https://correios.com.br&email=a@b.test",
        )
        for (url in urls) assertTrue(scan(url).nothingSuspicious, url)
    }

    @Test
    fun officialBrandDomainsAndOrdinaryWordsAreNotLookalikes() {
        val urls = listOf(
            "https://www.bancodobrasil.com.br/", "https://www.mercadolivre.com/jms/mlb/lgz/login",
            "https://www.mercadolibre.com/", "https://nu.com.br/", "https://www.nubank.com/",
            "https://pagbank.com.br/", "https://www.pagbank.com/", "https://pagseguro.uol.com.br/",
            "https://www.pagseguro.com/", "https://picpay.com/", "https://picpay.com.br/",
            "https://www.uol.com.br/", "https://www.bradescoseguros.com.br/", "https://meuapp.test/",
            "https://brasil.test/", "https://appbr.test/", "https://moderno.test/", "https://governo-digital.test/",
            "https://correio-digital.test/", "https://correioonline.test/", "https://correiobrasil.test/",
            "https://nu.com.mx/",
        )
        assertEquals(emptyList(), urls.filter { LinkFinding.DOMAIN_LOOKALIKE in scan(it).findings })
    }

    @Test
    fun shortQualifiersAndRnForMAreLookalikes() {
        val urls = listOf(
            "https://correiosbr.test/", "https://meucorreios.test/", "https://nubankbr.test/",
            "https://rnercadopago.test/", "https://pagbank-seguro.test/", "https://picpay-suporte.test/",
            "https://appnubank.test/", "https://bradesco-oficial.test/", "https://pagseguro.uol.com.br.conta.test/",
        )
        assertEquals(emptyList(), urls.filterNot { LinkFinding.DOMAIN_LOOKALIKE in scan(it).findings })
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
        assertFalse(result.nothingSuspicious)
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
            assertFalse(result.nothingSuspicious, verdict.name)
        }
    }

    @Test
    fun nothingSuspiciousOnlyForCleanLinks() {
        assertFalse(scan("apenas um texto").nothingSuspicious)
        assertFalse(scan("tel:+5511999999999").nothingSuspicious)
    }
}
