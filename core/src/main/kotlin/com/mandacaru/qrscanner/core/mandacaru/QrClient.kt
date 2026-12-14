package com.mandacaru.qrscanner.core.mandacaru

import kotlinx.coroutines.CancellationException
import java.io.IOException

/** The Google ID token the gate signs people in with. Provided by the app. */
interface IdTokenSource {
    /** The token in memory, or one renewed without showing anything; null when the person must sign in. */
    suspend fun current(): String?

    /** A new token after the gate refused the current one; null when that needs the person. */
    suspend fun renewed(): String?
}

/** A Play Integrity token bound to [requestHash]; null when the device can't make one. */
fun interface IntegrityTokenSource {
    suspend fun token(requestHash: String): String?
}

sealed interface ScanOutcome {
    data class Pending(val scanId: String, val pollAfterSeconds: Int) : ScanOutcome
    data class Finished(val scanId: String, val result: RemoteResult) : ScanOutcome

    /** The gate no longer knows the scan (deleted, expired, or never this person's). */
    data object Gone : ScanOutcome
    data class Refused(val refusal: Refusal) : ScanOutcome

    companion object {
        /** The gate's usual interval, used when an answer gives none. */
        const val DEFAULT_POLL_SECONDS = 5
    }
}

sealed interface AccountOutcome {
    data class Found(val account: QrAccount) : AccountOutcome
    data class Refused(val refusal: Refusal) : AccountOutcome
}

/** The client of Mandacaru's `/qr` gate. Nothing is sent until one of its calls is made. */
class QrClient(
    private val transport: Transport,
    appVersion: String,
    private val idTokens: IdTokenSource,
    private val integrityTokens: IntegrityTokenSource? = null,
) {
    // The gate refuses every request whose User-Agent doesn't start with this name.
    private val userAgent = "MandacaruQRScanner/$appVersion"

    suspend fun submit(url: String): ScanOutcome {
        // The body and the integrity hash come from the same string, so the gate's check matches.
        val body = qrJson.encodeToString(SubmitBody(url))
        val integrity = integrityToken(requestHash(url))
        val extra = buildMap {
            put("Content-Type", "application/json; charset=utf-8")
            if (integrity != null) put("X-Play-Integrity", integrity)
        }
        return when (val reply = call("POST", "/qr/scans", extra, body)) {
            is Reply.Failed -> ScanOutcome.Refused(reply.refusal)
            is Reply.Answered -> scanOutcome(reply.response)
        }
    }

    suspend fun poll(scanId: String): ScanOutcome = when (val reply = call("GET", "/qr/scans/$scanId")) {
        is Reply.Failed -> ScanOutcome.Refused(reply.refusal)
        is Reply.Answered ->
            if (reply.response.status == 404) ScanOutcome.Gone else scanOutcome(reply.response)
    }

    suspend fun account(): AccountOutcome = when (val reply = call("GET", "/qr/me")) {
        is Reply.Failed -> AccountOutcome.Refused(reply.refusal)
        is Reply.Answered -> {
            val response = reply.response
            val account = if (response.status == 200) decodeAccount(response.body) else null
            if (account != null) AccountOutcome.Found(account) else AccountOutcome.Refused(refusal(response))
        }
    }

    /** Removes the person and their scan list from the gate. Null on success. */
    suspend fun deleteAccount(): Refusal? = when (val reply = call("DELETE", "/qr/me")) {
        is Reply.Failed -> reply.refusal
        is Reply.Answered -> if (reply.response.status in 200..299) null else refusal(reply.response)
    }

    private fun scanOutcome(response: HttpResponse): ScanOutcome {
        if (response.status != 200 && response.status != 202) return ScanOutcome.Refused(refusal(response))
        val reply = decodeScanReply(response.body)
        val scanId = reply?.scanId ?: return ScanOutcome.Refused(Refusal.Unknown)
        return if (reply.finished) {
            ScanOutcome.Finished(scanId, reply.remoteResult())
        } else {
            ScanOutcome.Pending(scanId, reply.pollAfterSeconds ?: ScanOutcome.DEFAULT_POLL_SECONDS)
        }
    }

    private fun refusal(response: HttpResponse) = Refusal.of(response.status, response.body, response.header("Retry-After"))

    private sealed interface Reply {
        data class Answered(val response: HttpResponse) : Reply
        data class Failed(val refusal: Refusal) : Reply
    }

    /** Sends with the current sign-in; a 401 gets one renewed token and one more try. */
    private suspend fun call(
        method: String,
        path: String,
        extraHeaders: Map<String, String> = emptyMap(),
        body: String? = null,
    ): Reply {
        val token = idTokens.current() ?: return Reply.Failed(Refusal.SignInAgain)
        val first = send(method, path, token, extraHeaders, body)
        if (first !is Reply.Answered || first.response.status != 401) return first
        val renewed = idTokens.renewed() ?: return Reply.Failed(Refusal.SignInAgain)
        return send(method, path, renewed, extraHeaders, body)
    }

    private suspend fun send(
        method: String,
        path: String,
        token: String,
        extraHeaders: Map<String, String>,
        body: String?,
    ): Reply {
        val headers = mapOf("Authorization" to "Bearer $token", "User-Agent" to userAgent) + extraHeaders
        return try {
            Reply.Answered(transport.send(HttpRequest(method, path, headers, body)))
        } catch (e: IOException) {
            Reply.Failed(Refusal.NoInternet)
        }
    }

    private suspend fun integrityToken(hash: String): String? {
        val source = integrityTokens ?: return null
        return try {
            source.token(hash)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Without a token the request still goes; the gate decides.
            null
        }
    }
}
