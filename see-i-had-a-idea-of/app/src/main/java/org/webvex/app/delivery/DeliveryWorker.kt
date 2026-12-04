package org.webvex.app.delivery

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.webvex.app.WebvexApplication
import org.webvex.app.data.db.AuditLogEntity
import org.webvex.app.data.db.DeliveryStatus
import org.webvex.app.security.EncryptedEnvelope
import org.webvex.app.security.InputValidator

/**
 * Offline-first WorkManager worker that delivers queued encrypted events when connectivity returns.
 */
class DeliveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? WebvexApplication ?: return Result.failure()
        val container = app.container
        val eventDao = container.database.securityEventDao()
        val auditDao = container.database.auditLogDao()

        if (!container.preferences.current().telegramDeliveryEnabled) {
            return Result.success()
        }

        val adapter = container.telegramAdapter
        if (!adapter.isConfigured()) {
            return Result.failure()
        }

        val pending = eventDao.getByStatuses(
            listOf(
                DeliveryStatus.QUEUED.name,
                DeliveryStatus.FAILED_RETRYING.name
            )
        )
        if (pending.isEmpty()) return Result.success()

        var shouldRetry = false
        for (event in pending) {
            val decrypted = container.vault.decryptEvent(
                metadataRelativePath = event.encryptedMetadataFile,
                frontPhotoRelativePath = event.encryptedFrontPhotoFile,
                rearPhotoRelativePath = event.encryptedRearPhotoFile
            )
            if (decrypted == null) {
                eventDao.updateDeliveryState(
                    eventId = event.id,
                    status = DeliveryStatus.FAILED_PERMANENT.name,
                    retryCount = event.retryCount,
                    lastError = "Unable to decrypt local evidence file.",
                    adapterId = adapter.id
                )
                continue
            }

            val result = try {
                adapter.deliver(decrypted)
            } finally {
                EncryptedEnvelope.wipe(decrypted.frontPhotoBytes)
                EncryptedEnvelope.wipe(decrypted.rearPhotoBytes)
            }

            when (result) {
                is DeliveryResult.Success -> {
                    eventDao.updateDeliveryState(
                        eventId = event.id,
                        status = DeliveryStatus.DELIVERED.name,
                        retryCount = event.retryCount,
                        lastError = null,
                        adapterId = adapter.id
                    )
                    auditDao.insert(
                        AuditLogEntity(
                            timestampEpochMs = System.currentTimeMillis(),
                            category = "DELIVERY",
                            message = "Delivered event ${event.id.take(8)} via ${adapter.displayName}."
                        )
                    )
                }
                is DeliveryResult.RetryableFailure -> {
                    val nextRetries = event.retryCount + 1
                    val disposition = DeliveryQueuePolicy.classifyNetworkException(event.retryCount)
                    val nextStatus = if (disposition == DeliveryQueuePolicy.Disposition.RETRY) {
                        shouldRetry = true
                        DeliveryStatus.FAILED_RETRYING
                    } else {
                        DeliveryStatus.FAILED_PERMANENT
                    }
                    eventDao.updateDeliveryState(
                        eventId = event.id,
                        status = nextStatus.name,
                        retryCount = nextRetries,
                        lastError = InputValidator.sanitizeErrorMessage(result.reason),
                        adapterId = adapter.id
                    )
                }
                is DeliveryResult.PermanentFailure -> {
                    eventDao.updateDeliveryState(
                        eventId = event.id,
                        status = DeliveryStatus.FAILED_PERMANENT.name,
                        retryCount = event.retryCount + 1,
                        lastError = InputValidator.sanitizeErrorMessage(result.reason),
                        adapterId = adapter.id
                    )
                    auditDao.insert(
                        AuditLogEntity(
                            timestampEpochMs = System.currentTimeMillis(),
                            category = "DELIVERY",
                            message = "Delivery failed for ${event.id.take(8)}: ${InputValidator.sanitizeErrorMessage(result.reason)}"
                        )
                    )
                }
            }
        }

        return if (shouldRetry) Result.retry() else Result.success()
    }
}
