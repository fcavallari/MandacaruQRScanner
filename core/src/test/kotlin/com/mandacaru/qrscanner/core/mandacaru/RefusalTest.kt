package com.mandacaru.qrscanner.core.mandacaru

import kotlin.test.Test
import kotlin.test.assertEquals

class RefusalTest {

    private fun refusal(status: Int, body: String, retryAfter: String? = null) =
        Refusal.of(status, body, retryAfter)

    @Test
    fun accountOutsideTheListIsNotInvited() {
        assertEquals(Refusal.NotInvited, refusal(403, """{"detail": "not_allowed"}"""))
    }

    @Test
    fun rateLimitCarriesTheWait() {
        val body = """{"detail": "rate_limited", "limit": "scans_per_hour", "retry_after": 120}"""
        assertEquals(Refusal.RateLimited(120), refusal(429, body))
        assertEquals(Refusal.RateLimited(90), refusal(429, body, retryAfter = "90"))
        assertEquals(Refusal.RateLimited(null), refusal(429, "<html>Too many</html>"))
    }

    @Test
    fun bothShapesOf422AreNotAWebLink() {
        assertEquals(Refusal.NotAWebLink, refusal(422, """{"detail": "not_a_web_link"}"""))
        val listShaped = """{"detail": [{"type": "string_too_long", "loc": ["body", "url"], "msg": "too long"}]}"""
        assertEquals(Refusal.NotAWebLink, refusal(422, listShaped))
    }

    @Test
    fun privateHostIsNotVisitable() {
        assertEquals(Refusal.HostNotAllowed, refusal(400, """{"detail": "host_not_allowed"}"""))
    }

    @Test
    fun serverSideTroubleIsUnavailable() {
        assertEquals(Refusal.Unavailable(60), refusal(503, """{"detail": "busy", "retry_after": 60}""", "60"))
        assertEquals(Refusal.Unavailable(30), refusal(503, """{"detail": "not_configured"}""", "30"))
        assertEquals(Refusal.Unavailable(null), refusal(503, "<html>Service Unavailable</html>"))
        assertEquals(Refusal.Unavailable(), refusal(403, """{"detail": "unsupported_client"}"""))
        assertEquals(Refusal.Unavailable(), refusal(403, """{"detail": "integrity_failed", "reason": "missing"}"""))
    }

    @Test
    fun unauthorizedMeansSignInAgain() {
        assertEquals(Refusal.SignInAgain, refusal(401, """{"detail": "sign_in_required"}"""))
    }

    @Test
    fun anythingElseIsUnknown() {
        assertEquals(Refusal.Unknown, refusal(500, "Internal Server Error"))
        assertEquals(Refusal.Unknown, refusal(403, """{"detail": "something_new"}"""))
        assertEquals(Refusal.Unknown, refusal(400, "not json"))
    }

    @Test
    fun onlyTimedRefusalsSayWhenToRetry() {
        assertEquals(120, Refusal.RateLimited(120).retryAfterSeconds)
        assertEquals(60, Refusal.Unavailable(60).retryAfterSeconds)
        assertEquals(null, Refusal.NoInternet.retryAfterSeconds)
    }
}
