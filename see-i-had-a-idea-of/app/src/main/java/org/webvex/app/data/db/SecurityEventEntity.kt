package org.webvex.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Offline-first Room record for a captured or test security event.
 * Sensitive metadata and image bytes live in Keystore-encrypted vault files, not in SQLite columns.
 */
@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey val id: String,
    val createdAtEpochMs: Long,
    val triggerType: String,
    val deliveryStatus: String,
    val encryptedMetadataFile: String,
    val encryptedFrontPhotoFile: String?,
    val encryptedRearPhotoFile: String?,
    val hasLocation: Boolean,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val deliveryAdapterId: String? = null
)
