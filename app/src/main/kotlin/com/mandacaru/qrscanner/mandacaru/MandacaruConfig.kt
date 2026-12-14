package com.mandacaru.qrscanner.mandacaru

import com.mandacaru.qrscanner.BuildConfig

/** The Mandacaru check's settings, fixed at build time. All empty unless the build was given them. */
object MandacaruConfig {
    val gateUrl: String = BuildConfig.MANDACARU_GATE_URL

    /** The Google OAuth web client the gate checks sign-in tokens against. */
    val webClientId: String = BuildConfig.MANDACARU_WEB_CLIENT_ID

    /** For Play Integrity; without it, requests go without an integrity token. */
    val cloudProjectNumber: Long? = BuildConfig.MANDACARU_CLOUD_PROJECT_NUMBER.trim().toLongOrNull()

    /** Without a web client ID nobody can sign in, so the check is hidden altogether. */
    val enabled: Boolean
        get() = webClientId.isNotBlank()
}
