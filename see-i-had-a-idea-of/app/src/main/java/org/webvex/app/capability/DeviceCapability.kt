package org.webvex.app.capability

enum class CapabilityId {
    FRONT_CAMERA,
    REAR_CAMERA,
    LOCATION,
    FAILED_UNLOCK_ADMIN,
    BIOMETRIC_LOCK,
    NOTIFICATIONS,
    SHUTDOWN_INTERCEPTION
}

enum class CapabilityStatus(val label: String) {
    SUPPORTED_READY("Ready"),
    NEEDS_PERMISSION("Permission needed"),
    NEEDS_SYSTEM_SETTING("System setting needed"),
    OEM_RESTRICTED("Device/OS dependent"),
    UNSUPPORTED("Unsupported")
}

data class DeviceCapability(
    val id: CapabilityId,
    val title: String,
    val status: CapabilityStatus,
    val explanation: String,
    val fallbackNote: String
)
