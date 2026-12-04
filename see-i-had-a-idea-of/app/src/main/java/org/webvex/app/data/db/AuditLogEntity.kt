package org.webvex.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local, user-auditable log entry recording configuration, capture, delivery, and deletion events.
 */
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMs: Long,
    val category: String,
    val message: String
)
