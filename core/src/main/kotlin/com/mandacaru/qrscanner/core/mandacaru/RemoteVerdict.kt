package com.mandacaru.qrscanner.core.mandacaru

import kotlinx.serialization.Serializable

enum class RemoteVerdict {
    MALICIOUS, SUSPICIOUS, SAFE, UNKNOWN;

    /** Suspicious or malicious: the only verdicts that show how many observations Mandacaru made. */
    val isAlert: Boolean
        get() = this == MALICIOUS || this == SUSPICIOUS

    /** Anything but "safe" counts as a warning when choosing the main action. */
    val isWarning: Boolean
        get() = this != SAFE

    companion object {
        fun fromWire(value: String?): RemoteVerdict = when (value) {
            "malicious" -> MALICIOUS
            "suspicious" -> SUSPICIOUS
            "safe" -> SAFE
            else -> UNKNOWN
        }
    }
}

/**
 * What Mandacaru saw, reduced to fixed fields. The findings' own text is attacker-controlled
 * and is never kept; only their count, and only for alert verdicts.
 */
@Serializable
data class RemoteResult(
    val verdict: RemoteVerdict,
    /** An address to show as text, never as a link. */
    val finalUrl: String? = null,
    val redirectCount: Int = 0,
    val cloaking: Boolean = false,
    /** Null unless the verdict is suspicious or malicious. */
    val observations: Int? = null,
) {
    /** The server sends at most this many findings, so a full list may stand for more. */
    val observationsCapped: Boolean
        get() = (observations ?: 0) >= MAX_FINDINGS

    companion object {
        const val MAX_FINDINGS = 5

        val UNKNOWN = RemoteResult(RemoteVerdict.UNKNOWN)
    }
}
