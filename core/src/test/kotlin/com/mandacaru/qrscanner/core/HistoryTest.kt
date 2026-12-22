package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.mandacaru.RemoteResult
import com.mandacaru.qrscanner.core.mandacaru.RemoteVerdict
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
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
    fun otherAppKeepsOnlyItsSchemeNotTheSecretInIt() {
        store.add(entry("otpauth://totp/Banco:fulano?secret=JBSWY3DPEHPK3PXP&issuer=Banco"))
        assertEquals("otpauth:", store.load().single().content)
        assertFalse(store.file.readText().contains("JBSWY3DPEHPK3PXP"))
    }

    @Test
    fun secretSavedByAnOlderVersionIsCutOnLoadAndGoneAfterTheNextSave() {
        store.file.writeText(
            """[{"timestampMillis":1,"kind":"OTHER_APP","content":"otpauth://totp/Banco?secret=JBSWY3DPEHPK3PXP","id":"a"}]""",
        )
        assertEquals("otpauth:", store.load().single().content)

        store.add(entry("texto"))
        assertEquals(listOf("texto", "otpauth:"), store.load().map { it.content })
        assertFalse(store.file.readText().contains("JBSWY3DPEHPK3PXP"))
    }

    @Test
    fun entriesWithAFindingOrForAnotherAppAreMarkedWithAWarning() {
        assertTrue(entry("http://exemplo.com").hasWarning)
        assertTrue(entry("otpauth://totp/Banco?secret=JBSWY3DPEHPK3PXP").hasWarning)
        assertFalse(entry("https://exemplo.com").hasWarning)
        assertFalse(entry("texto").hasWarning)
    }

    @Test
    fun unknownEntryIsSkippedAndTheOthersKept() {
        store.file.writeText(
            """[{"timestampMillis":2,"kind":"FUTURE_KIND","content":"novo"},""" +
                """{"timestampMillis":1,"kind":"LINK","content":"https://example.com","id":"a"}]""",
        )
        val link = HistoryEntry(timestampMillis = 1, kind = ContentKind.LINK, content = "https://example.com", id = "a")
        assertEquals(listOf(link), store.load())

        val added = entry("https://novo.example", at = 3)
        store.add(added)
        assertEquals(listOf(added, link), store.load())
    }

    @Test
    fun clearRemovesEverything() {
        store.add(entry("https://exemplo.com"))
        store.clear()
        assertEquals(emptyList(), store.load())
        assertFalse(store.file.readText().contains("exemplo"))
    }

    private val pending = MandacaruCheck(scanId = "s1", status = CheckStatus.PENDING)
    private val done = MandacaruCheck(
        scanId = "s1",
        status = CheckStatus.DONE,
        result = RemoteResult(RemoteVerdict.MALICIOUS, "https://fim.example/", redirectCount = 3, cloaking = true, observations = 2),
        finishedAtMillis = 99,
    )

    @Test
    fun newEntriesHaveDistinctIds() {
        val first = entry("https://exemplo.com")
        val second = entry("https://exemplo.com")
        assertNotNull(first.id)
        assertNotEquals(first.id, second.id)
        assertNull(first.check)
    }

    @Test
    fun barrierNeverGetsACheck() {
        val barrier = entry(WhatsAppSample.QR)
        store.add(barrier)
        store.updateCheck(barrier.id!!, pending)
        assertNull(store.load().single().check)
        assertEquals(emptyList(), store.pendingChecks())
    }

    @Test
    fun checkGoesFromPendingToDoneKeepingTheOrder() {
        val older = entry("https://um.example", at = 1)
        val target = entry("https://dois.example", at = 2)
        val newer = entry("https://tres.example", at = 3)
        listOf(older, target, newer).forEach(store::add)

        store.updateCheck(target.id!!, pending)
        assertEquals(pending, store.load()[1].check)

        store.updateCheck(target.id, done)
        val loaded = store.load()
        assertEquals(listOf(newer.id, target.id, older.id), loaded.map { it.id })
        assertEquals(done, loaded[1].check)
        assertEquals(target.copy(check = done), loaded[1])
        assertNull(loaded[0].check)
        assertNull(loaded[2].check)
    }

    @Test
    fun updatingAMissingEntryChangesNothing() {
        val gone = entry("https://exemplo.com")
        store.add(gone)
        store.clear()
        store.updateCheck(gone.id!!, done)
        assertEquals(emptyList(), store.load())
    }

    @Test
    fun oldHistoryFileIsReadWhole() {
        store.file.writeText(
            """[{"timestampMillis":2,"kind":"LINK","findings":["APK"],"content":"https://exemplo.com/app.apk"},""" +
                """{"timestampMillis":1,"kind":"ACCOUNT_LINK","app":"WHATSAPP"}]""",
        )
        val loaded = store.load()
        assertEquals(2, loaded.size)
        assertEquals("https://exemplo.com/app.apk", loaded[0].content)
        assertEquals(AccountApp.WHATSAPP, loaded[1].app)
        assertTrue(loaded.all { it.id == null && it.check == null })
    }

    @Test
    fun checkSavedWithoutAnAccountStillLoads() {
        store.file.writeText(
            """[{"timestampMillis":1,"kind":"LINK","content":"https://exemplo.com","id":"e1",""" +
                """"check":{"scanId":"s1","status":"PENDING"}}]""",
        )
        assertEquals(pending, store.load().single().check)
        assertNull(store.pendingChecks().single().check?.account)
    }

    @Test
    fun checkKeepsTheAccountItWasSentWith() {
        val link = entry("https://exemplo.com")
        store.add(link)
        store.updateCheck(link.id!!, pending.copy(account = "ana@exemplo.com"))
        assertEquals("ana@exemplo.com", store.load().single().check?.account)
    }

    @Test
    fun pendingChecksListsOnlyPendingOnes() {
        val waiting = entry("https://um.example")
        val finished = entry("https://dois.example")
        val untouched = entry("https://tres.example")
        listOf(waiting, finished, untouched).forEach(store::add)
        store.updateCheck(waiting.id!!, pending)
        store.updateCheck(finished.id!!, done)

        assertEquals(listOf(waiting.id), store.pendingChecks().map { it.id })
    }

    @Test
    fun missingOrCorruptFileReadsAsEmpty() {
        assertEquals(emptyList(), store.load())
        store.file.writeText("{ isto não é json")
        assertEquals(emptyList(), store.load())
        assertNull(store.load().firstOrNull())
    }
}
