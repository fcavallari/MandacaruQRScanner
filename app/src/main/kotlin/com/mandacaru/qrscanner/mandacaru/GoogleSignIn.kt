package com.mandacaru.qrscanner.mandacaru

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialOption
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.mandacaru.qrscanner.core.mandacaru.IdTokenSource
import java.lang.ref.WeakReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Sign-in with Google through Credential Manager. The ID token is kept only in memory; the
 * e-mail, which also says that the person signed in, is kept in the app's preferences.
 * Use it from the main thread.
 */
class GoogleSignIn(context: Context, private val webClientId: String) : IdTokenSource {

    enum class Result { SIGNED_IN, CANCELLED, FAILED }

    private val appContext = context.applicationContext
    private val credentials = CredentialManager.create(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Several checks may need a token at once; only one renewal may ask Credential Manager. */
    private val renewal = Mutex()
    private var token: String? = null

    /** Credential Manager shows its sheets over an activity, so it needs the one on screen. */
    private var foreground: WeakReference<Activity>? = null

    /** Null when signed out. */
    var email: String? = prefs.getString(KEY_EMAIL, null)
        private set

    fun attach(activity: Activity) {
        foreground = WeakReference(activity)
    }

    /** A new activity can attach before the old one is destroyed, so only the attached one detaches. */
    fun detach(activity: Activity) {
        if (foreground?.get() === activity) foreground = null
    }

    override suspend fun current(): String? = token ?: renew(stale = null)

    override suspend fun renewed(): String? = renew(stale = token)

    /** Renews without asking the person to choose, when Credential Manager can. */
    private suspend fun renew(stale: String?): String? = renewal.withLock {
        // Another check may have renewed it while this one waited.
        token?.let { if (it != stale) return it }
        token = null
        if (email == null) return null
        val activity = foreground?.get() ?: return null
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()
        val credential = try {
            request(activity, option)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No authorized account left, no Google account, or no network: the person must sign in.
            null
        }
        // Signed out while Credential Manager was answering: keep it that way.
        if (credential == null || email == null) return null
        remember(credential)
        credential.idToken
    }

    /** The sign-in the person asks for, with Google's own button sheet. */
    suspend fun signIn(): Result {
        val activity = foreground?.get() ?: return Result.FAILED
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val credential = try {
            request(activity, option)
        } catch (e: GetCredentialCancellationException) {
            return Result.CANCELLED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No Google account on the phone, a signing certificate not registered, and the like.
            return Result.FAILED
        }
        if (credential == null) return Result.FAILED
        renewal.withLock { remember(credential) }
        return Result.SIGNED_IN
    }

    /** Signs out on this phone only, also telling Credential Manager not to pick this account by itself. */
    suspend fun signOut() {
        forget()
        try {
            credentials.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            // The app is signed out either way; Google may still offer the account first next time.
        }
    }

    /** Drops the sign-in without calling anything, for when the gate would not accept it any more. */
    fun forget() {
        token = null
        email = null
        prefs.edit().remove(KEY_EMAIL).apply()
    }

    private fun remember(credential: GoogleIdTokenCredential) {
        token = credential.idToken
        email = credential.id
        prefs.edit().putString(KEY_EMAIL, credential.id).apply()
    }

    private suspend fun request(activity: Activity, option: CredentialOption): GoogleIdTokenCredential? {
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = credentials.getCredential(context = activity, request = request).credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return null
        }
        return try {
            GoogleIdTokenCredential.createFrom(credential.data)
        } catch (e: GoogleIdTokenParsingException) {
            null
        }
    }

    private companion object {
        const val PREFS = "mandacaru_account"
        const val KEY_EMAIL = "email"
    }
}
