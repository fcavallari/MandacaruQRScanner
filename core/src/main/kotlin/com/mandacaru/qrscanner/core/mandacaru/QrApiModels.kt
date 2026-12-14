package com.mandacaru.qrscanner.core.mandacaru

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

internal val qrJson = Json { ignoreUnknownKeys = true }

@Serializable
internal data class SubmitBody(val url: String)

/** The answer to `POST /qr/scans` (202 or 200) and to `GET /qr/scans/{id}`. */
@Serializable
internal data class ScanReply(
    @SerialName("scan_id") val scanId: String? = null,
    val status: String? = null,
    @SerialName("poll_after_seconds") val pollAfterSeconds: Int? = null,
    val result: WireResult? = null,
) {
    val finished: Boolean
        get() = status == "completed" || status == "failed"

    /** A failed scan reads as unknown, whatever its result says. */
    fun remoteResult(): RemoteResult =
        if (status == "failed") RemoteResult.UNKNOWN else result?.toRemoteResult() ?: RemoteResult.UNKNOWN
}

@Serializable
internal data class WireResult(
    val verdict: String? = null,
    @SerialName("final_url") val finalUrl: String? = null,
    @SerialName("redirect_count") val redirectCount: Int? = null,
    val cloaking: Boolean? = null,
    // Kept as raw elements and only counted: the text quotes the page and is attacker-controlled.
    val findings: List<JsonElement>? = null,
) {
    fun toRemoteResult(): RemoteResult {
        val verdict = RemoteVerdict.fromWire(verdict)
        return RemoteResult(
            verdict = verdict,
            finalUrl = finalUrl,
            redirectCount = redirectCount ?: 0,
            cloaking = cloaking ?: false,
            observations = (findings?.size ?: 0).takeIf { verdict.isAlert },
        )
    }
}

/** The person's own account at the gate, from `GET /qr/me`. */
data class QrAccount(
    val email: String?,
    val scansThisHour: Int,
    val scansPerHour: Int,
    val scansToday: Int,
    val scansPerDay: Int,
)

@Serializable
private data class AccountReply(
    val email: String? = null,
    val limits: Limits = Limits(),
    @SerialName("scans_this_hour") val scansThisHour: Int = 0,
    @SerialName("scans_today") val scansToday: Int = 0,
) {
    @Serializable
    data class Limits(
        @SerialName("scans_per_hour") val scansPerHour: Int = 0,
        @SerialName("scans_per_day") val scansPerDay: Int = 0,
    )
}

internal fun decodeScanReply(body: String): ScanReply? = decodeOrNull(body)

internal fun decodeAccount(body: String): QrAccount? = decodeOrNull<AccountReply>(body)?.let {
    QrAccount(it.email, it.scansThisHour, it.limits.scansPerHour, it.scansToday, it.limits.scansPerDay)
}

private inline fun <reified T> decodeOrNull(body: String): T? = try {
    qrJson.decodeFromString<T>(body)
} catch (e: IllegalArgumentException) {
    // Also covers SerializationException, which extends it.
    null
}
