package org.webvex.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SecurityEventDao {
    @Query("SELECT * FROM security_events ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<SecurityEventEntity>>

    @Query("SELECT * FROM security_events WHERE id = :eventId LIMIT 1")
    suspend fun getById(eventId: String): SecurityEventEntity?

    @Query("SELECT * FROM security_events WHERE deliveryStatus IN (:statuses) ORDER BY createdAtEpochMs ASC")
    suspend fun getByStatuses(statuses: List<String>): List<SecurityEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: SecurityEventEntity)

    @Query(
        """
        UPDATE security_events
        SET deliveryStatus = :status,
            retryCount = :retryCount,
            lastError = :lastError,
            deliveryAdapterId = :adapterId
        WHERE id = :eventId
        """
    )
    suspend fun updateDeliveryState(
        eventId: String,
        status: String,
        retryCount: Int,
        lastError: String?,
        adapterId: String?
    )

    @Query("DELETE FROM security_events WHERE id = :eventId")
    suspend fun deleteById(eventId: String)

    @Query("DELETE FROM security_events")
    suspend fun deleteAll()
}
