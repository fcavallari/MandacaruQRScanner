package com.mandacaru.qrscanner.mandacaru

import android.content.Context
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityException
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.play.core.integrity.model.StandardIntegrityErrorCode
import com.mandacaru.qrscanner.core.mandacaru.IntegrityTokenSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Play Integrity tokens through the standard request. The provider is prepared once, on the
 * first send, and kept. Any failure is thrown: the client then sends without a token and the
 * gate decides.
 */
class PlayIntegrity(context: Context, private val cloudProjectNumber: Long) : IntegrityTokenSource {

    private val manager = IntegrityManagerFactory.createStandard(context.applicationContext)
    private val preparing = Mutex()
    private var provider: StandardIntegrityTokenProvider? = null

    override suspend fun token(requestHash: String): String? {
        val first = provider(stale = null)
        return try {
            request(first, requestHash)
        } catch (e: StandardIntegrityException) {
            // A provider kept too long expires; it is prepared again once.
            if (e.errorCode != StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID) throw e
            request(provider(stale = first), requestHash)
        }
    }

    private suspend fun provider(stale: StandardIntegrityTokenProvider?): StandardIntegrityTokenProvider =
        preparing.withLock {
            provider?.takeIf { it !== stale } ?: manager
                .prepareIntegrityToken(
                    PrepareIntegrityTokenRequest.builder().setCloudProjectNumber(cloudProjectNumber).build(),
                )
                .await()
                .also { provider = it }
        }

    private suspend fun request(provider: StandardIntegrityTokenProvider, requestHash: String): String =
        provider
            .request(StandardIntegrityTokenRequest.builder().setRequestHash(requestHash).build())
            .await()
            .token()
}
