package com.mandacaru.qrscanner.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PixCodeTest {

    /** One EMV field: two-digit id, two-digit length, value. */
    private fun tlv(id: String, value: String) = id + value.length.toString().padStart(2, '0') + value

    /** Closes a payload with its CRC field, the way a bank app would. */
    private fun withCrc(body: String): String {
        val head = body + "6304"
        return head + PixCode.crc16(head)
    }

    private fun staticPix(
        key: String = "123e4567-e12b-12d1-a456-426655440000",
        amount: String? = null,
        name: String = "Fulano de Tal",
        city: String = "BRASILIA",
        description: String? = null,
    ) = withCrc(
        tlv("00", "01") +
            tlv("26", tlv("00", "br.gov.bcb.pix") + tlv("01", key) + (description?.let { tlv("02", it) } ?: "")) +
            tlv("52", "0000") + tlv("53", "986") + (amount?.let { tlv("54", it) } ?: "") +
            tlv("58", "BR") + tlv("59", name) + tlv("60", city) + tlv("62", tlv("05", "***")),
    )

    // --- CRC ---

    @Test
    fun crcOfTheCentralBankSampleIs1D3D() {
        val sample = PixSample.STATIC
        assertEquals("1D3D", PixCode.crc16(sample.dropLast(4)))
    }

    @Test
    fun helperBuildsTheCentralBankSampleExactly() {
        assertEquals(PixSample.STATIC, staticPix())
    }

    // --- The Central Bank sample ---

    @Test
    fun readsTheCentralBankSample() {
        val code = assertNotNull(PixCode.parse(PixSample.STATIC))
        assertEquals("Fulano de Tal", code.receiverName)
        assertEquals("BRASILIA", code.city)
        assertNull(code.amount)
        assertNull(code.amountBrl)
        assertEquals("123e4567-e12b-12d1-a456-426655440000", code.key)
        assertEquals(PixKeyType.RANDOM, code.keyType)
        assertNull(code.url)
        assertFalse(code.dynamic)
        assertTrue(code.crcValid)
    }

    @Test
    fun lowercaseCrcStillMatches() {
        val code = assertNotNull(PixCode.parse(PixSample.STATIC.dropLast(4) + "1d3d"))
        assertTrue(code.crcValid)
    }

    // --- Tampering and garbage: still read as Pix, never throw ---

    @Test
    fun oneChangedCharacterBreaksTheCrc() {
        val tampered = PixSample.STATIC.replace("Fulano de Tal", "Fulano de Tel")
        val code = assertNotNull(PixCode.parse(tampered))
        assertEquals("Fulano de Tel", code.receiverName)
        assertFalse(code.crcValid)
    }

    @Test
    fun uppercaseGuiIsStillReadButFailsTheCrc() {
        val code = assertNotNull(PixCode.parse(PixSample.STATIC.replace("br.gov.bcb.pix", "BR.GOV.BCB.PIX")))
        assertEquals("Fulano de Tal", code.receiverName)
        assertFalse(code.crcValid)
    }

    @Test
    fun missingCrcFieldIsNotValid() {
        val code = assertNotNull(PixCode.parse(PixSample.STATIC.dropLast(8)))
        assertFalse(code.crcValid)
    }

    @Test
    fun truncatedPayloadCannotBeRead() {
        assertNull(PixCode.parse(PixSample.STATIC.dropLast(2)))
        assertNull(PixCode.parse(PixSample.STATIC.take(40)))
    }

    @Test
    fun nonDigitOrOversizedLengthsCannotBeRead() {
        assertNull(PixCode.parse("0002012658XX14br.gov.bcb.pix"))
        assertNull(PixCode.parse("000201269914br.gov.bcb.pix"))
        assertNull(PixCode.parse("0"))
        assertNull(PixCode.parse(""))
    }

    @Test
    fun pixGuiOutsideAnAccountTemplateCannotBeRead() {
        assertNull(PixCode.parse(withCrc(tlv("00", "01") + tlv("59", "br.gov.bcb.pix"))))
    }

    @Test
    fun garbageStillClassifiesAsPixWithoutDetails() {
        val content = assertIs<QrContent.Pix>(Classifier.classify("000201 br.gov.bcb.pix lixo"))
        assertNull(content.code)
    }

    @Test
    fun classifierAttachesTheReadCode() {
        val content = assertIs<QrContent.Pix>(Classifier.classify(PixSample.STATIC))
        assertEquals("Fulano de Tal", content.code?.receiverName)
    }

    // --- Amount ---

    @Test
    fun amountIsShownInReais() {
        assertEquals("R$ 12,00", PixCode.parse(staticPix(amount = "12.00"))?.amountBrl)
        assertEquals("R$ 12,00", PixCode.parse(staticPix(amount = "12"))?.amountBrl)
        assertEquals("R$ 1.234,50", PixCode.parse(staticPix(amount = "1234.5"))?.amountBrl)
        assertEquals("R$ 0,99", PixCode.parse(staticPix(amount = "0.99"))?.amountBrl)
        assertEquals("R$ 1.000.000,00", PixCode.parse(staticPix(amount = "1000000.00"))?.amountBrl)
    }

    @Test
    fun malformedAmountIsKeptAsWrittenButNotFormatted() {
        val code = assertNotNull(PixCode.parse(staticPix(amount = "12,00")))
        assertEquals("12,00", code.amount)
        assertNull(code.amountBrl)
    }

    // --- Keys ---

    @Test
    fun keyTypesAndHowTheyAreShown() {
        fun code(key: String) = assertNotNull(PixCode.parse(staticPix(key = key)))

        code("12345678901").let {
            assertEquals(PixKeyType.CPF, it.keyType)
            assertEquals("***.456.789-**", it.shownKey)
        }
        code("12345678000195").let {
            assertEquals(PixKeyType.CNPJ, it.keyType)
            assertEquals("12.345.678/0001-95", it.shownKey)
        }
        code("+5561912345678").let {
            assertEquals(PixKeyType.PHONE, it.keyType)
            assertEquals("+55 •••••••5678", it.shownKey)
        }
        code("fulano@example.com").let {
            assertEquals(PixKeyType.EMAIL, it.keyType)
            assertEquals("f•••@example.com", it.shownKey)
        }
        code("123e4567-e12b-12d1-a456-426655440000").let {
            assertEquals(PixKeyType.RANDOM, it.keyType)
            assertEquals("123e4567-e12b-12d1-a456-426655440000", it.shownKey)
        }
        code("chave estranha").let {
            assertEquals(PixKeyType.OTHER, it.keyType)
            assertEquals("chave estranha", it.shownKey)
        }
    }

    @Test
    fun alphanumericCnpjIsRecognizedAndShownByPosition() {
        val code = assertNotNull(PixCode.parse(staticPix(key = "12ABC34501DE35")))
        assertEquals(PixKeyType.CNPJ, code.keyType)
        assertEquals("12.ABC.345/01DE-35", code.shownKey)
    }

    @Test
    fun descriptionIsRead() {
        assertEquals("Mesa 4", PixCode.parse(staticPix(description = "Mesa 4"))?.description)
    }

    // --- Dynamic ---

    @Test
    fun dynamicCodeCarriesTheProviderAddressInsteadOfAKey() {
        val payload = withCrc(
            tlv("00", "01") + tlv("01", "12") +
                tlv("26", tlv("00", "br.gov.bcb.pix") + tlv("25", "pix.example.com/qr/v2/9d36b84f")) +
                tlv("52", "0000") + tlv("53", "986") + tlv("58", "BR") +
                tlv("59", "LOJA EXEMPLO") + tlv("60", "SAO PAULO") + tlv("62", tlv("05", "***")),
        )
        val code = assertNotNull(PixCode.parse(payload))
        assertTrue(code.dynamic)
        assertEquals("pix.example.com/qr/v2/9d36b84f", code.url)
        assertEquals("pix.example.com", code.providerHost)
        assertTrue(code.providerFindings.isEmpty())
        assertNull(code.key)
        assertNull(code.keyType)
        assertNull(code.shownKey)
        assertEquals("LOJA EXEMPLO", code.receiverName)
        assertTrue(code.crcValid)
    }

    @Test
    fun providerHostDropsSchemeUserAndPort() {
        fun host(url: String) = PixCode(null, null, null, null, null, url, null, crcValid = true).providerHost
        assertEquals("pix.example.com", host("https://pix.example.com/qr/v2/abc"))
        assertEquals("pix.example.com", host("https://banco.com.br@pix.example.com:8443/qr"))
        assertEquals("pix.example.com", host("pix.example.com?id=1"))
        assertNull(host("https://"))
    }

    @Test
    fun dynamicAddressGetsTheSameLocalWarningsAsAWebLink() {
        val code = PixCode(null, null, null, null, null, "taxascorreios.test/qr", null, crcValid = true)
        assertEquals("taxascorreios.test", code.providerHost)
        assertEquals(listOf(LinkFinding.DOMAIN_LOOKALIKE), code.providerFindings)
        val unreadable = code.copy(url = "ftp://example.test/qr")
        assertNull(unreadable.providerHost)
        assertEquals(listOf(LinkFinding.UNVERIFIED_ADDRESS), unreadable.providerFindings)
    }

    // --- History ---

    @Test
    fun historyKeepsWhoAndHowMuchInsteadOfThePayload() {
        val entry = HistoryEntry.from(ScanResult.of(staticPix(amount = "12.00")), 0L)
        assertEquals("Fulano de Tal · R$ 12,00", entry.content)
        val noAmount = HistoryEntry.from(ScanResult.of(PixSample.STATIC), 0L)
        assertEquals("Fulano de Tal", noAmount.content)
    }

    @Test
    fun historyFallsBackToThePayloadWhenItCannotBeRead() {
        val raw = "000201 br.gov.bcb.pix lixo"
        assertEquals(raw, HistoryEntry.from(ScanResult.of(raw), 0L).content)
    }

    // --- Warnings ---

    @Test
    fun validStaticPixHasNoWarning() {
        val result = ScanResult.of(PixSample.STATIC)
        assertFalse(result.hasWarning)
        assertFalse(HistoryEntry.from(result, 0L).warning)
    }

    @Test
    fun wrongCrcIsAWarningButCopyStaysPrimary() {
        val tampered = PixSample.STATIC.replace("Fulano de Tal", "Fulano de Tel")
        val result = ScanResult.of(tampered)
        assertTrue(result.hasWarning)
        assertEquals(Action.COPY, result.primary)
        assertTrue(HistoryEntry.from(result, 0L).warning)
    }

    @Test
    fun dynamicPixWithAWarningProviderAddressIsAWarning() {
        val payload = withCrc(
            tlv("00", "01") +
                tlv("26", tlv("00", "br.gov.bcb.pix") + tlv("25", "taxascorreios.test/qr")) +
                tlv("52", "0000") + tlv("53", "986") + tlv("58", "BR") +
                tlv("59", "LOJA EXEMPLO") + tlv("60", "SAO PAULO") + tlv("62", tlv("05", "***")),
        )
        val result = ScanResult.of(payload)
        assertTrue(result.hasWarning)
        assertTrue(HistoryEntry.from(result, 0L).warning)
    }
}
