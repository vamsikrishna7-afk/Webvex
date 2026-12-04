package org.webvex.app.capability

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import org.webvex.app.security.AppLockManager
import org.webvex.app.security.RedactingLogger

/**
 * Inspects device hardware, OS API level, and active permissions/admin state at runtime
 * across Android 6 (API 23) through current releases.
 */
class CapabilityDetector(
    private val context: Context,
    private val appLockManager: AppLockManager
) {
    fun detectAll(): List<DeviceCapability> = listOf(
        detectCameraCapability(
            id = CapabilityId.FRONT_CAMERA,
            title = "Front camera capture",
            lensFacing = CameraCharacteristics.LENS_FACING_FRONT,
            hardwareFeature = PackageManager.FEATURE_CAMERA_FRONT
        ),
        detectCameraCapability(
            id = CapabilityId.REAR_CAMERA,
            title = "Rear camera capture",
            lensFacing = CameraCharacteristics.LENS_FACING_BACK,
            hardwareFeature = PackageManager.FEATURE_CAMERA_ANY
        ),
        detectLocationCapability(),
        detectFailedUnlockCapability(),
        detectBiometricCapability(),
        detectNotificationCapability(),
        detectShutdownLimitation()
    )

    fun isDeviceAdminActive(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return dpm.isAdminActive(ComponentName(context, WebvexDeviceAdminReceiver::class.java))
    }

    private fun detectCameraCapability(
        id: CapabilityId,
        title: String,
        lensFacing: Int,
        hardwareFeature: String
    ): DeviceCapability {
        val hasHardware = hasCameraLens(lensFacing) ||
            context.packageManager.hasSystemFeature(hardwareFeature)
        if (!hasHardware) {
            return DeviceCapability(
                id = id,
                title = title,
                status = CapabilityStatus.UNSUPPORTED,
                explanation = "No matching camera sensor was reported on this device.",
                fallbackNote = "Events will still capture timestamp and optional location without this photo."
            )
        }

        val hasPermission = PermissionGate.hasCameraPermission(context)
        val backgroundNote = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            "On Android 9+, background camera access from a lock-screen trigger may be restricted by OS privacy policies."
        } else {
            "Camera capture works when triggered and permitted."
        }

        return if (hasPermission) {
            DeviceCapability(
                id = id,
                title = title,
                status = CapabilityStatus.SUPPORTED_READY,
                explanation = "Camera hardware is present and permission is granted. $backgroundNote",
                fallbackNote = "Use the fake-event harness or foreground test capture to verify camera behavior on your ROM."
            )
        } else {
            DeviceCapability(
                id = id,
                title = title,
                status = CapabilityStatus.NEEDS_PERMISSION,
                explanation = "Camera hardware is available. Webvex only requests Camera permission when you enable photo capture.",
                fallbackNote = "Events are logged locally without photos until camera permission is enabled."
            )
        }
    }

    private fun detectLocationCapability(): DeviceCapability {
        val pm = context.packageManager
        val hasLocationHardware = pm.hasSystemFeature(PackageManager.FEATURE_LOCATION) ||
            pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_NETWORK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)

        if (!hasLocationHardware) {
            return DeviceCapability(
                id = CapabilityId.LOCATION,
                title = "Location tagging",
                status = CapabilityStatus.UNSUPPORTED,
                explanation = "This device does not advertise GPS or network location services.",
                fallbackNote = "Events are recorded with UTC timestamps only."
            )
        }

        return if (PermissionGate.hasLocationPermission(context)) {
            val precision = if (PermissionGate.hasFineLocationPermission(context)) {
                "Fine & coarse location granted."
            } else {
                "Coarse location granted."
            }
            DeviceCapability(
                id = CapabilityId.LOCATION,
                title = "Location tagging",
                status = CapabilityStatus.SUPPORTED_READY,
                explanation = "$precision Coordinates are stored only inside encrypted evidence payloads.",
                fallbackNote = "If GPS fix is unavailable indoors, Webvex falls back to timestamp-only metadata."
            )
        } else {
            DeviceCapability(
                id = CapabilityId.LOCATION,
                title = "Location tagging",
                status = CapabilityStatus.NEEDS_PERMISSION,
                explanation = "Location permission is not granted yet. Enable location tagging in Settings to request it.",
                fallbackNote = "Evidence remains valid with timestamp-only metadata."
            )
        }
    }

    private fun detectFailedUnlockCapability(): DeviceCapability {
        val hasDeviceAdminFeature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)
        } else {
            true
        }

        if (!hasDeviceAdminFeature) {
            return DeviceCapability(
                id = CapabilityId.FAILED_UNLOCK_ADMIN,
                title = "Failed-unlock event trigger",
                status = CapabilityStatus.UNSUPPORTED,
                explanation = "Device Administration is not supported on this Android build/form factor.",
                fallbackNote = "Use manual test events or future supported triggers."
            )
        }

        val adminActive = isDeviceAdminActive()
        val oemCaveat = "Android does not guarantee failed-attempt callbacks on every manufacturer ROM or biometric-only failure (API ${Build.VERSION.SDK_INT}, ${Build.MANUFACTURER})."

        return if (adminActive) {
            DeviceCapability(
                id = CapabilityId.FAILED_UNLOCK_ADMIN,
                title = "Failed-unlock event trigger",
                status = CapabilityStatus.OEM_RESTRICTED,
                explanation = "Device Admin is active for watch-login events. $oemCaveat",
                fallbackNote = "Test with a wrong PIN/pattern on your own device and verify via the local timeline."
            )
        } else {
            DeviceCapability(
                id = CapabilityId.FAILED_UNLOCK_ADMIN,
                title = "Failed-unlock event trigger",
                status = CapabilityStatus.NEEDS_SYSTEM_SETTING,
                explanation = "Requires explicit Device Administrator activation in Android Settings. $oemCaveat",
                fallbackNote = "You can test the full encrypted vault & delivery pipeline anytime using the Fake-Event Test Harness."
            )
        }
    }

    private fun detectBiometricCapability(): DeviceCapability {
        return when (appLockManager.getBiometricStatus()) {
            AppLockManager.BiometricStatus.AVAILABLE -> DeviceCapability(
                id = CapabilityId.BIOMETRIC_LOCK,
                title = "Biometric & PIN settings lock",
                status = CapabilityStatus.SUPPORTED_READY,
                explanation = "Device biometrics/credentials are ready to protect Webvex settings and decrypted evidence.",
                fallbackNote = "You can also configure a local PBKDF2-protected Webvex PIN."
            )
            AppLockManager.BiometricStatus.NOT_ENROLLED -> DeviceCapability(
                id = CapabilityId.BIOMETRIC_LOCK,
                title = "Biometric & PIN settings lock",
                status = if (appLockManager.hasLocalPin()) {
                    CapabilityStatus.SUPPORTED_READY
                } else {
                    CapabilityStatus.NEEDS_SYSTEM_SETTING
                },
                explanation = "No system biometric is enrolled on this device.",
                fallbackNote = "Set a local Webvex PIN in Settings to lock your vault and delivery credentials."
            )
            AppLockManager.BiometricStatus.UNAVAILABLE -> DeviceCapability(
                id = CapabilityId.BIOMETRIC_LOCK,
                title = "Biometric & PIN settings lock",
                status = if (appLockManager.hasLocalPin()) {
                    CapabilityStatus.SUPPORTED_READY
                } else {
                    CapabilityStatus.OEM_RESTRICTED
                },
                explanation = "Biometric hardware is unavailable on this device.",
                fallbackNote = "Use Webvex's local PBKDF2-salted PIN lock in Settings."
            )
        }
    }

    private fun detectNotificationCapability(): DeviceCapability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return DeviceCapability(
                id = CapabilityId.NOTIFICATIONS,
                title = "Status notifications",
                status = CapabilityStatus.SUPPORTED_READY,
                explanation = "Android ${Build.VERSION.RELEASE} permits local app notifications without a separate runtime prompt.",
                fallbackNote = "Audit logs remain visible inside the timeline even if notifications are silenced."
            )
        }

        return if (PermissionGate.hasNotificationPermission(context)) {
            DeviceCapability(
                id = CapabilityId.NOTIFICATIONS,
                title = "Status notifications",
                status = CapabilityStatus.SUPPORTED_READY,
                explanation = "Notification permission is granted for delivery/status alerts.",
                fallbackNote = "Events are always recorded in the encrypted timeline regardless of notification state."
            )
        } else {
            DeviceCapability(
                id = CapabilityId.NOTIFICATIONS,
                title = "Status notifications",
                status = CapabilityStatus.NEEDS_PERMISSION,
                explanation = "Android 13+ requires POST_NOTIFICATIONS permission for status notifications.",
                fallbackNote = "Core local logging and Telegram delivery still work without notification permission."
            )
        }
    }

    private fun detectShutdownLimitation(): DeviceCapability {
        return DeviceCapability(
            id = CapabilityId.SHUTDOWN_INTERCEPTION,
            title = "Fake shutdown / power-menu blocking",
            status = CapabilityStatus.UNSUPPORTED,
            explanation = "Standard unprivileged Android apps cannot reliably intercept hardware power-button holds or prevent forced shutdown.",
            fallbackNote = "Webvex reports this limitation transparently rather than pretending to block forced power-off."
        )
    }

    private fun hasCameraLens(targetLensFacing: Int): Boolean {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return false
            manager.cameraIdList.any { id ->
                val characteristics = manager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.LENS_FACING) == targetLensFacing
            }
        } catch (ex: Exception) {
            RedactingLogger.w("CapabilityDetector", "Camera query failed: ${ex.javaClass.simpleName}")
            false
        }
    }
}
