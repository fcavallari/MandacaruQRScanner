package com.mandacaru.qrscanner.core.mandacaru

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

class CheckTapTest {

    @Test
    fun withoutTheCheckOrALinkATapDoesNothing() {
        assertEquals(CheckTap.NOTHING, CheckTap.of(enabled = false, isLink = true, online = true, signedIn = true))
        assertEquals(CheckTap.NOTHING, CheckTap.of(enabled = true, isLink = false, online = true, signedIn = true))
    }

    @Test
    fun offlineNothingIsSentAndNobodyIsSignedIn() {
        assertEquals(CheckTap.NO_INTERNET, CheckTap.of(enabled = true, isLink = true, online = false, signedIn = true))
        assertEquals(CheckTap.NO_INTERNET, CheckTap.of(enabled = true, isLink = true, online = false, signedIn = false))
    }

    @Test
    fun signedOutATapOnlySignsIn() {
        assertEquals(CheckTap.SIGN_IN, CheckTap.of(enabled = true, isLink = true, online = true, signedIn = false))
    }

    @Test
    fun onlineAndSignedInTheLinkIsSent() {
        assertEquals(CheckTap.SEND, CheckTap.of(enabled = true, isLink = true, online = true, signedIn = true))
    }

    private val lapsed = CheckState.Stopped(Refusal.SignInAgain)
    private val waiting = CheckState.Waiting(0)

    @Test
    fun aCheckThatJustLostTheSignInForgetsItWhenOnline() {
        assertTrue(signInLost(mapOf("e1" to waiting), mapOf("e1" to lapsed), online = { true }))
        assertTrue(signInLost(emptyMap(), mapOf("e1" to lapsed), online = { true }))
    }

    @Test
    fun offlineALostSignInIsKept() {
        assertFalse(signInLost(mapOf("e1" to waiting), mapOf("e1" to lapsed), online = { false }))
    }

    @Test
    fun theSameLostSignInIsNotForgottenTwice() {
        assertFalse(signInLost(mapOf("e1" to lapsed), mapOf("e1" to lapsed, "e2" to waiting), online = { true }))
    }

    @Test
    fun otherStopsKeepTheSignInWithoutAskingForTheConnection() {
        val states = mapOf("e1" to CheckState.Stopped(Refusal.NoInternet), "e2" to CheckState.Done(RemoteResult.UNKNOWN))
        assertFalse(signInLost(emptyMap(), states, online = { fail("asked for the connection") }))
    }
}
