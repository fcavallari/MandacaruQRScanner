package com.mandacaru.qrscanner.core.mandacaru

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** Every way the gate can say no, each shown to the person as one fixed sentence. */
sealed interface Refusal {
    /** Seconds the gate asked to wait before trying again, when it said. */
    val retryAfterSeconds: Int?
        get() = null

    /** The account is not on the gate's allow list. */
    data object NotInvited : Refusal

    /** The Google sign-in was refused even after renewing it, or could not be renewed silently. */
    data object SignInAgain : Refusal

    data class RateLimited(override val retryAfterSeconds: Int?) : Refusal

    /** A private or local address, which Mandacaru does not visit. */
    data object HostNotAllowed : Refusal

    data object NotAWebLink : Refusal

    data class Unavailable(override val retryAfterSeconds: Int? = null) : Refusal

    data object NoInternet : Refusal

    data object Unknown : Refusal

    companion object {
        /** Reads a refusal by status first, so a 429 or 503 with a non-JSON body still makes sense. */
        fun of(status: Int, body: String, retryAfterHeader: String?): Refusal {
            val json = parseObject(body)
            val detail = json?.get("detail")
            val code = (detail as? JsonPrimitive)?.takeIf { it.isString }?.content
            val retryAfter = retryAfterHeader?.trim()?.toIntOrNull()
                ?: (json?.get("retry_after") as? JsonPrimitive)?.intOrNull
            return when (status) {
                401 -> SignInAgain
                403 -> when (code) {
                    "not_allowed" -> NotInvited
                    "unsupported_client", "integrity_failed" -> Unavailable()
                    else -> Unknown
                }
                400 -> if (code == "host_not_allowed") HostNotAllowed else Unknown
                // The gate's own refusal has a text detail; an over-long link gets FastAPI's list.
                422 -> if (code == "not_a_web_link" || detail is JsonArray) NotAWebLink else Unknown
                429 -> RateLimited(retryAfter)
                503 -> Unavailable(retryAfter)
                else -> Unknown
            }
        }

        private fun parseObject(body: String): JsonObject? = try {
            qrJson.parseToJsonElement(body).jsonObject
        } catch (e: IllegalArgumentException) {
            // Not JSON, or JSON that isn't an object.
            null
        }
    }
}
