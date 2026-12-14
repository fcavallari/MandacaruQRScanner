package com.mandacaru.qrscanner.core.mandacaru

/** What a tap on the button that checks a link on Mandacaru leads to. */
enum class CheckTap {
    /** No check here: the build has none, or the screen is not a saved link. */
    NOTHING,
    NO_INTERNET,

    /** Signed out, the tap only signs in: the link is sent on a later tap. */
    SIGN_IN,
    SEND,
    ;

    companion object {
        fun of(enabled: Boolean, isLink: Boolean, online: Boolean, signedIn: Boolean): CheckTap = when {
            !enabled || !isLink -> NOTHING
            !online -> NO_INTERNET
            !signedIn -> SIGN_IN
            else -> SEND
        }
    }
}

/**
 * True when a check has just stopped because the gate refused the sign-in even after renewing it:
 * the person is then treated as signed out. Offline, renewing fails too, and that must not sign
 * the person out, so [online] is asked only when a check has just stopped that way.
 */
fun signInLost(previous: Map<String, CheckState>, states: Map<String, CheckState>, online: () -> Boolean): Boolean =
    states.any { (id, state) -> state == SIGN_IN_AGAIN && previous[id] != state } && online()

private val SIGN_IN_AGAIN = CheckState.Stopped(Refusal.SignInAgain)
