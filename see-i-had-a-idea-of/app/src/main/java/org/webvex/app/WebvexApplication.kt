package org.webvex.app

import android.app.Application
import org.webvex.app.capability.DeviceAdminTriggerHost
import org.webvex.app.data.db.AuditLogEntity

class WebvexApplication : Application(), DeviceAdminTriggerHost {
    lateinit var container: WebvexContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = WebvexContainer(this)
    }

    override suspend fun handleFailedUnlockEvent() {
        container.captureCoordinator.onFailedUnlockAttempt()
    }

    override suspend fun handleDeviceAdminStateChanged(enabled: Boolean) {
        if (!enabled) {
            container.preferences.setFailedUnlockEnabled(false)
        }
        container.database.auditLogDao().insert(
            AuditLogEntity(
                timestampEpochMs = System.currentTimeMillis(),
                category = "ADMIN",
                message = if (enabled) {
                    "Device Administrator enabled by user."
                } else {
                    "Device Administrator disabled; failed-unlock trigger turned off."
                }
            )
        )
    }
}
