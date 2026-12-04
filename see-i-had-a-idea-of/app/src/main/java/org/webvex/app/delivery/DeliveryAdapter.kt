package org.webvex.app.delivery

import org.webvex.app.data.vault.DecryptedEvidence

sealed class DeliveryResult {
    data object Success : DeliveryResult()
    data class RetryableFailure(val reason: String) : DeliveryResult()
    data class PermanentFailure(val reason: String) : DeliveryResult()
}

/**
 * Common interface for user-controlled alert/backup delivery channels.
 */
interface DeliveryAdapter {
    val id: String
    val displayName: String
    val isSupportedInMvp: Boolean

    fun isConfigured(): Boolean

    suspend fun deliver(evidence: DecryptedEvidence): DeliveryResult
}
