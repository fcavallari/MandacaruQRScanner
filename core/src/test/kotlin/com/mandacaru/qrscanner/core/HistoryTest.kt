package com.mandacaru.qrscanner.core

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryTest {

    private val dir: File = Files.createTempDirectory("history").toFile()
    private val store = HistoryStore(dir)

    @AfterTest
    fun cleanup() {
        dir.deleteRecursively()
    }

    private fun entry(raw: String, at: Long = 0) = HistoryEntry.from(ScanResult.of(raw), at)

    @Test
    fun barrierIsStoredWithoutAnyOfItsContent() {
        store.add(entry(WhatsAppSample.QR))
        store.add(entry("tg://login?token=SEGREDO123"))

        val saved = store.file.readText()
        for (part in WhatsAppSample.QR.substringAfter('#').split(",").filter { it.length > 1 } + "SEGREDO123") {
            assertFalse(saved.contains(part), "history file leaked '$part'")
        }
        val loaded = store.load()
        assertEquals(listOf(AccountApp.TELEGRAM, AccountApp.WHATSAPP), loaded.map { it.app })
        assertTrue(loaded.all { it.kind == ContentKind.ACCOUNT_LINK && it.content == null })
    }

    @Test
    fun linkIsStoredWithItsUrl() {
        store.add(entry("https://exemplo.com/app.apk", at = 42))
        val loaded = store.load().single()
        assertEquals(ContentKind.LINK, loaded.kind)
        assertEquals("https://exemplo.com/app.apk", loaded.content)
        assertEquals(listOf(LinkFinding.APK), loaded.findings)
        assertEquals(42, loaded.timestampMillis)
    }

    @Test
    fun wifiPasswordIsNotStored() {
        store.add(entry("WIFI:T:WPA;S:Casa;P:minhasenha;;"))
        assertFalse(store.file.readText().contains("minhasenha"))
        assertEquals("Casa", store.load().single().content)
    }

    @Test
    fun newestFirstAndCappedAtLimit() {
        repeat(HistoryStore.MAX_ENTRIES + 1) { i -> store.add(entry("texto $i", at = i.toLong())) }
        val loaded = store.load()
        assertEquals(HistoryStore.MAX_ENTRIES, loaded.size)
        assertEquals("texto ${HistoryStore.MAX_ENTRIES}", loaded.first().content)
        assertEquals("texto 1", loaded.last().content)
    }

    @Test
    fun clearRemovesEverything() {
        store.add(entry("https://exemplo.com"))
        store.clear()
        assertEquals(emptyList(), store.load())
        assertFalse(store.file.readText().contains("exemplo"))
    }

    @Test
    fun missingOrCorruptFileReadsAsEmpty() {
        assertEquals(emptyList(), store.load())
        store.file.writeText("{ isto não é json")
        assertEquals(emptyList(), store.load())
        assertNull(store.load().firstOrNull())
    }
}
