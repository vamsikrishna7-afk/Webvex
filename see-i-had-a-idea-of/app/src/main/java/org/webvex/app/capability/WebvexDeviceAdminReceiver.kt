package org.webvex.app.capability

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.webvex.app.security.RedactingLogger

/**
 * Application-level host interface invoked when a device-admin login event arrives.
 */
interface DeviceAdminTriggerHost {
    suspend fun handleFailedUnlockEvent()
    suspend fun handleDeviceAdminStateChanged(enabled: Boolean)
}

/**
 * Optional Device Administrator receiver used solely for user-consented failed-unlock detection.
 * Never reads or stores lock-screen PINs, passwords, or patterns.
 */
class WebvexDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        dispatchAsync(context) { host ->
            host.handleDeviceAdminStateChanged(enabled = true)
        }
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        dispatchAsync(context) { host ->
            host.handleDeviceAdminStateChanged(enabled = false)
        }
    }

    @Deprecated("Deprecated in API 31+ for profile/device owners, still used where OEMs deliver watch-login callbacks")
    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        dispatchAsync(context) { host ->
            host.handleFailedUnlockEvent()
        }
    }

    private fun dispatchAsync(
        context: Context,
        block: suspend (DeviceAdminTriggerHost) -> Unit
    ) {
        val host = context.applicationContext as? DeviceAdminTriggerHost ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                block(host)
            } catch (ex: Exception) {
                RedactingLogger.e(
                    "WebvexDeviceAdminReceiver",
                    "Failed processing admin event",
                    ex.javaClass.simpleName
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
