package org.webvex.app.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ProtectionSettings(
    val onboardingCompleted: Boolean = false,
    val ownershipConfirmed: Boolean = false,
    val ownershipConfirmedAtEpochMs: Long = 0L,
    val failedUnlockTriggerEnabled: Boolean = false,
    val failedUnlockThreshold: Int = 2,
    val frontCameraEnabled: Boolean = false,
    val rearCameraEnabled: Boolean = false,
    val locationTaggingEnabled: Boolean = false,
    val telegramDeliveryEnabled: Boolean = false,
    val requireLockForVaultAndSettings: Boolean = true
)

/**
 * Stores non-secret user opt-in settings.
 * Tokens and PIN hashes are never placed here; they live in [org.webvex.app.security.SecureConfigStore].
 */
class ProtectionPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<ProtectionSettings> = _settings.asStateFlow()

    fun current(): ProtectionSettings = _settings.value

    fun confirmOwnershipAndOnboarding(nowEpochMs: Long) {
        update {
            prefs.edit()
                .putBoolean(KEY_ONBOARDING_COMPLETED, true)
                .putBoolean(KEY_OWNERSHIP_CONFIRMED, true)
                .putLong(KEY_OWNERSHIP_CONFIRMED_AT, nowEpochMs)
                .apply()
        }
    }

    fun setFailedUnlockEnabled(enabled: Boolean) {
        update { prefs.edit().putBoolean(KEY_FAILED_UNLOCK_ENABLED, enabled).apply() }
    }

    fun setFailedUnlockThreshold(threshold: Int) {
        val clamped = threshold.coerceIn(1, 5)
        update { prefs.edit().putInt(KEY_FAILED_UNLOCK_THRESHOLD, clamped).apply() }
    }

    fun setFrontCameraEnabled(enabled: Boolean) {
        update { prefs.edit().putBoolean(KEY_FRONT_CAMERA_ENABLED, enabled).apply() }
    }

    fun setRearCameraEnabled(enabled: Boolean) {
        update { prefs.edit().putBoolean(KEY_REAR_CAMERA_ENABLED, enabled).apply() }
    }

    fun setLocationTaggingEnabled(enabled: Boolean) {
        update { prefs.edit().putBoolean(KEY_LOCATION_ENABLED, enabled).apply() }
    }

    fun setTelegramDeliveryEnabled(enabled: Boolean) {
        update { prefs.edit().putBoolean(KEY_TELEGRAM_ENABLED, enabled).apply() }
    }

    fun setRequireLockForVaultAndSettings(enabled: Boolean) {
        update { prefs.edit().putBoolean(KEY_REQUIRE_LOCK, enabled).apply() }
    }

    fun resetAllNonOnboardingDefaults() {
        update {
            prefs.edit()
                .putBoolean(KEY_FAILED_UNLOCK_ENABLED, false)
                .putBoolean(KEY_FRONT_CAMERA_ENABLED, false)
                .putBoolean(KEY_REAR_CAMERA_ENABLED, false)
                .putBoolean(KEY_LOCATION_ENABLED, false)
                .putBoolean(KEY_TELEGRAM_ENABLED, false)
                .apply()
        }
    }

    private inline fun update(block: () -> Unit) {
        block()
        _settings.value = readSettings()
    }

    private fun readSettings(): ProtectionSettings = ProtectionSettings(
        onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false),
        ownershipConfirmed = prefs.getBoolean(KEY_OWNERSHIP_CONFIRMED, false),
        ownershipConfirmedAtEpochMs = prefs.getLong(KEY_OWNERSHIP_CONFIRMED_AT, 0L),
        failedUnlockTriggerEnabled = prefs.getBoolean(KEY_FAILED_UNLOCK_ENABLED, false),
        failedUnlockThreshold = prefs.getInt(KEY_FAILED_UNLOCK_THRESHOLD, 2),
        frontCameraEnabled = prefs.getBoolean(KEY_FRONT_CAMERA_ENABLED, false),
        rearCameraEnabled = prefs.getBoolean(KEY_REAR_CAMERA_ENABLED, false),
        locationTaggingEnabled = prefs.getBoolean(KEY_LOCATION_ENABLED, false),
        telegramDeliveryEnabled = prefs.getBoolean(KEY_TELEGRAM_ENABLED, false),
        requireLockForVaultAndSettings = prefs.getBoolean(KEY_REQUIRE_LOCK, true)
    )

    companion object {
        private const val PREFS_NAME = "webvex_protection_prefs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_OWNERSHIP_CONFIRMED = "ownership_confirmed"
        private const val KEY_OWNERSHIP_CONFIRMED_AT = "ownership_confirmed_at"
        private const val KEY_FAILED_UNLOCK_ENABLED = "failed_unlock_enabled"
        private const val KEY_FAILED_UNLOCK_THRESHOLD = "failed_unlock_threshold"
        private const val KEY_FRONT_CAMERA_ENABLED = "front_camera_enabled"
        private const val KEY_REAR_CAMERA_ENABLED = "rear_camera_enabled"
        private const val KEY_LOCATION_ENABLED = "location_enabled"
        private const val KEY_TELEGRAM_ENABLED = "telegram_enabled"
        private const val KEY_REQUIRE_LOCK = "require_lock"
    }
}
