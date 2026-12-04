package org.webvex.app.delivery

import org.webvex.app.data.vault.DecryptedEvidence

/**
 * Planned post-MVP delivery adapters wired behind the same [DeliveryAdapter] interface.
 */
class PlannedAdapterStub(
    override val id: String,
    override val displayName: String
) : DeliveryAdapter {
    override val isSupportedInMvp: Boolean = false

    override fun isConfigured(): Boolean = false

    override suspend fun deliver(evidence: DecryptedEvidence): DeliveryResult {
        return DeliveryResult.PermanentFailure(
            "$displayName adapter is planned for post-MVP release after security review."
        )
    }
}

object PlannedAdapters {
    fun all(): List<DeliveryAdapter> = listOf(
        PlannedAdapterStub(id = "gmail", displayName = "Gmail (OAuth / user-controlled)"),
        PlannedAdapterStub(id = "discord", displayName = "Discord Webhook"),
        PlannedAdapterStub(id = "gdrive", displayName = "Google Drive Encrypted Backup")
    )
}
