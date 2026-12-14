package com.mandacaru.qrscanner.core.mandacaru

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrApiModelsTest {

    private fun completed(verdict: String?, findings: String = "[]", extra: String = "") = """
        {"scan_id": "s1", "status": "completed", "error": null, $extra
         "result": {"verdict": ${verdict?.let { "\"$it\"" } ?: "null"}, "score": 0.9,
                    "final_url": "https://landing.example.net/", "redirect_count": 3, "cloaking": true,
                    "decisive": ["first finding"], "findings": $findings,
                    "scanned_at": "2026-12-13T21:04:40+00:00", "reused": false}}
    """.trimIndent()

    private fun result(json: String): RemoteResult = assertNotNull(decodeScanReply(json)).remoteResult()

    @Test
    fun maliciousResultKeepsTheFixedFields() {
        val result = result(completed("malicious", findings = """["a", "b"]"""))
        assertEquals(RemoteVerdict.MALICIOUS, result.verdict)
        assertEquals("https://landing.example.net/", result.finalUrl)
        assertEquals(3, result.redirectCount)
        assertTrue(result.cloaking)
        assertEquals(2, result.observations)
        assertFalse(result.observationsCapped)
    }

    @Test
    fun safeAndUnknownNeverExposeACount() {
        for (verdict in listOf("safe", "unknown")) {
            assertNull(result(completed(verdict, findings = """["a", "b"]""")).observations, verdict)
        }
        assertEquals(2, result(completed("suspicious", findings = """["a", "b"]""")).observations)
    }

    @Test
    fun fiveFindingsMayMeanMore() {
        val result = result(completed("suspicious", findings = """["a", "b", "c", "d", "e"]"""))
        assertEquals(5, result.observations)
        assertTrue(result.observationsCapped)
    }

    @Test
    fun verdictsMapToTheFourStates() {
        assertEquals(RemoteVerdict.SAFE, result(completed("safe")).verdict)
        assertEquals(RemoteVerdict.SUSPICIOUS, result(completed("suspicious")).verdict)
        assertEquals(RemoteVerdict.UNKNOWN, result(completed("unknown")).verdict)
        assertEquals(RemoteVerdict.UNKNOWN, result(completed("something-new")).verdict)
        assertEquals(RemoteVerdict.UNKNOWN, result(completed(null)).verdict)
    }

    @Test
    fun failedScanWithNullFieldsReadsAsUnknown() {
        val json = """
            {"scan_id": "s1", "status": "failed", "error": "The scan could not be completed.",
             "result": {"verdict": "unknown", "score": null, "final_url": null, "redirect_count": null,
                        "cloaking": null, "decisive": [], "findings": null, "scanned_at": null, "reused": false}}
        """.trimIndent()
        val reply = assertNotNull(decodeScanReply(json))
        assertTrue(reply.finished)
        val result = reply.remoteResult()
        assertEquals(RemoteVerdict.UNKNOWN, result.verdict)
        assertNull(result.finalUrl)
        assertEquals(0, result.redirectCount)
        assertFalse(result.cloaking)

        val noResult = assertNotNull(decodeScanReply("""{"scan_id": "s1", "status": "failed", "result": null}"""))
        assertEquals(RemoteVerdict.UNKNOWN, noResult.remoteResult().verdict)
    }

    @Test
    fun findingTextNeverReachesTheExposedResult() {
        val result = result(
            completed("malicious", findings = """["Redirects to evil-host.example", "Downloads fatura-2026.apk"]"""),
        )
        val exposed = result.toString()
        for (text in listOf("evil-host.example", "fatura-2026.apk", "first finding")) {
            assertFalse(exposed.contains(text), "exposed result leaked '$text'")
        }
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val result = result(completed("safe", extra = """"brand_new_field": {"x": 1},"""))
        assertEquals(RemoteVerdict.SAFE, result.verdict)
    }

    @Test
    fun queuedReplyCarriesIdAndInterval() {
        val reply = assertNotNull(decodeScanReply("""{"scan_id": "s9", "status": "queued", "poll_after_seconds": 5}"""))
        assertEquals("s9", reply.scanId)
        assertEquals(5, reply.pollAfterSeconds)
        assertFalse(reply.finished)
    }

    @Test
    fun accountReplyIsRead() {
        val account = assertNotNull(
            decodeAccount(
                """
                {"email": "convidado@exemplo.com",
                 "limits": {"scans_per_hour": 30, "scans_per_day": 200, "max_in_flight": 2, "requests_per_minute": 60},
                 "in_flight": 1, "scans_this_hour": 4, "scans_today": 9}
                """.trimIndent(),
            ),
        )
        assertEquals(QrAccount("convidado@exemplo.com", scansThisHour = 4, scansPerHour = 30, scansToday = 9, scansPerDay = 200), account)
    }

    @Test
    fun requestHashIsLowercaseHexSha256OfTheUrl() {
        assertEquals(
            "dacc3c984d1185c478d969bbf3bd36282392bd4ae632e1c9409e8140030ce124",
            requestHash("https://exemplo.com/a b"),
        )
    }
}
