package org.webvex.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webvex.app.WebvexContainer
import org.webvex.app.capability.DeviceCapability
import org.webvex.app.data.db.AuditLogEntity
import org.webvex.app.data.db.DeliveryStatus
import org.webvex.app.data.db.SecurityEventEntity
import org.webvex.app.data.preferences.ProtectionSettings
import org.webvex.app.data.vault.DecryptedEvidence
import org.webvex.app.delivery.DeliveryResult
import org.webvex.app.security.AppLockManager
import org.webvex.app.security.EncryptedEnvelope
import org.webvex.app.security.InputValidator

data class WebvexUiState(
    val settings: ProtectionSettings = ProtectionSettings(),
    val events: List<SecurityEventEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val capabilities: List<DeviceCapability> = emptyList(),
    val isDeviceAdminActive: Boolean = false,
    val hasTelegramCredentials: Boolean = false,
    val savedTelegramChatIdPreview: String = "",
    val hasLocalPin: Boolean = false,
    val biometricStatus: AppLockManager.BiometricStatus = AppLockManager.BiometricStatus.UNAVAILABLE,
    val isVaultUnlocked: Boolean = false,
    val inspectedEvent: DecryptedEvidence? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null
) {
    val isLockActive: Boolean
        get() = settings.requireLockForVaultAndSettings &&
            (hasLocalPin || biometricStatus == AppLockManager.BiometricStatus.AVAILABLE) &&
            !isVaultUnlocked
}

private data class VolatileUiState(
    val capabilities: List<DeviceCapability> = emptyList(),
    val isDeviceAdminActive: Boolean = false,
    val hasTelegramCredentials: Boolean = false,
    val savedChatIdPreview: String = "",
    val hasLocalPin: Boolean = false,
    val biometricStatus: AppLockManager.BiometricStatus = AppLockManager.BiometricStatus.UNAVAILABLE,
    val isVaultUnlocked: Boolean = false,
    val inspectedEvent: DecryptedEvidence? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

class WebvexViewModel(
    private val container: WebvexContainer
) : ViewModel() {

    private val volatileState = MutableStateFlow(VolatileUiState())

    val uiState: StateFlow<WebvexUiState> = combine(
        container.preferences.settings,
        container.database.securityEventDao().observeAll(),
        container.database.auditLogDao().observeRecent(),
        volatileState
    ) { settings, events, auditLogs, v ->
        WebvexUiState(
            settings = settings,
            events = events,
            auditLogs = auditLogs,
            capabilities = v.capabilities,
            isDeviceAdminActive = v.isDeviceAdminActive,
            hasTelegramCredentials = v.hasTelegramCredentials,
            savedTelegramChatIdPreview = v.savedChatIdPreview,
            hasLocalPin = v.hasLocalPin,
            biometricStatus = v.biometricStatus,
            isVaultUnlocked = v.isVaultUnlocked,
            inspectedEvent = v.inspectedEvent,
            isBusy = v.isBusy,
            statusMessage = v.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WebvexUiState()
    )

    init {
        refreshEnvironmentState()
    }

    fun refreshEnvironmentState() {
        viewModelScope.launch(Dispatchers.IO) {
            val capabilities = container.capabilityDetector.detectAll()
            val adminActive = container.capabilityDetector.isDeviceAdminActive()
            val secrets = container.secureConfigStore.load()
            val biometricStatus = container.appLockManager.getBiometricStatus()

            if (!adminActive && container.preferences.current().failedUnlockTriggerEnabled) {
                container.preferences.setFailedUnlockEnabled(false)
            }

            volatileState.update {
                it.copy(
                    capabilities = capabilities,
                    isDeviceAdminActive = adminActive,
                    hasTelegramCredentials = secrets.hasTelegramCredentials,
                    savedChatIdPreview = maskChatId(secrets.telegramChatId),
                    hasLocalPin = secrets.hasPin,
                    biometricStatus = biometricStatus
                )
            }
        }
    }

    fun confirmOwnershipAndFinishOnboarding() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            container.preferences.confirmOwnershipAndOnboarding(now)
            container.database.auditLogDao().insert(
                AuditLogEntity(
                    timestampEpochMs = now,
                    category = "ONBOARDING",
                    message = "Device ownership confirmed by user; local protection initialized."
                )
            )
            refreshEnvironmentState()
        }
    }

    fun runFakeEventTestHarness() {
        viewModelScope.launch(Dispatchers.IO) {
            volatileState.update { it.copy(isBusy = true, statusMessage = null) }
            val created = container.captureCoordinator.runFakeEventTestHarness()
            volatileState.update {
                it.copy(
                    isBusy = false,
                    statusMessage = if (created != null) {
                        "Fake-event test encrypted locally (${created.deliveryStatus})."
                    } else {
                        "Confirm device ownership first before running test events."
                    }
                )
            }
        }
    }

    fun setFailedUnlockEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (enabled && !container.capabilityDetector.isDeviceAdminActive()) {
                volatileState.update {
                    it.copy(statusMessage = "Enable Webvex Device Administrator first to listen for failed unlocks.")
                }
                return@launch
            }
            container.preferences.setFailedUnlockEnabled(enabled)
            logAudit("SETTINGS", "Failed-unlock trigger ${if (enabled) "enabled" else "disabled"}.")
            refreshEnvironmentState()
        }
    }

    fun setFailedUnlockThreshold(threshold: Int) {
        container.preferences.setFailedUnlockThreshold(threshold)
        viewModelScope.launch(Dispatchers.IO) {
            logAudit("SETTINGS", "Failed-unlock threshold set to ${threshold.coerceIn(1, 5)} attempt(s).")
        }
    }

    fun setFrontCameraEnabled(enabled: Boolean) {
        container.preferences.setFrontCameraEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            logAudit("SETTINGS", "Front camera capture ${if (enabled) "enabled" else "disabled"}.")
            refreshEnvironmentState()
        }
    }

    fun setRearCameraEnabled(enabled: Boolean) {
        container.preferences.setRearCameraEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            logAudit("SETTINGS", "Optional rear camera capture ${if (enabled) "enabled" else "disabled"}.")
            refreshEnvironmentState()
        }
    }

    fun setLocationTaggingEnabled(enabled: Boolean) {
        container.preferences.setLocationTaggingEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            logAudit("SETTINGS", "Location tagging ${if (enabled) "enabled" else "disabled"}.")
            refreshEnvironmentState()
        }
    }

    fun setTelegramDeliveryEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (enabled && !container.telegramAdapter.isConfigured()) {
                volatileState.update {
                    it.copy(statusMessage = "Save valid Telegram bot token and chat ID before enabling delivery.")
                }
                return@launch
            }
            container.preferences.setTelegramDeliveryEnabled(enabled)
            logAudit("SETTINGS", "Telegram delivery ${if (enabled) "enabled" else "disabled"}.")
            if (enabled) {
                container.deliveryScheduler.enqueuePendingDelivery()
            }
        }
    }

    fun saveTelegramCredentials(botToken: String, chatId: String) {
        val tokenValidation = InputValidator.validateTelegramBotToken(botToken)
        if (tokenValidation is InputValidator.ValidationResult.Invalid) {
            volatileState.update { it.copy(statusMessage = tokenValidation.reason) }
            return
        }
        val chatValidation = InputValidator.validateTelegramChatId(chatId)
        if (chatValidation is InputValidator.ValidationResult.Invalid) {
            volatileState.update { it.copy(statusMessage = chatValidation.reason) }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            container.secureConfigStore.saveTelegramCredentials(botToken, chatId)
            logAudit("SECURITY", "Telegram credentials encrypted with Android Keystore.")
            refreshEnvironmentState()
            volatileState.update {
                it.copy(statusMessage = "Telegram credentials encrypted and saved locally.")
            }
        }
    }

    fun clearTelegramCredentials() {
        viewModelScope.launch(Dispatchers.IO) {
            container.secureConfigStore.clearTelegramCredentials()
            container.preferences.setTelegramDeliveryEnabled(false)
            logAudit("SECURITY", "Telegram credentials cleared.")
            refreshEnvironmentState()
            volatileState.update { it.copy(statusMessage = "Telegram credentials deleted.") }
        }
    }

    fun sendTelegramTestPing() {
        viewModelScope.launch(Dispatchers.IO) {
            volatileState.update { it.copy(isBusy = true, statusMessage = null) }
            val result = container.telegramAdapter.sendTestPing()
            val message = when (result) {
                is DeliveryResult.Success -> "Test Telegram message sent successfully."
                is DeliveryResult.RetryableFailure -> "Temporary failure: ${result.reason}"
                is DeliveryResult.PermanentFailure -> result.reason
            }
            logAudit("DELIVERY", "Telegram test ping result: $message")
            volatileState.update { it.copy(isBusy = false, statusMessage = message) }
        }
    }

    fun setLocalPin(pin: String) {
        val check = InputValidator.validatePin(pin)
        if (check is InputValidator.ValidationResult.Invalid) {
            volatileState.update { it.copy(statusMessage = check.reason) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            container.appLockManager.setPin(pin)
            logAudit("SECURITY", "Local PBKDF2 PIN configured.")
            refreshEnvironmentState()
            volatileState.update { it.copy(statusMessage = "Local Webvex PIN saved.", isVaultUnlocked = true) }
        }
    }

    fun clearLocalPin() {
        viewModelScope.launch(Dispatchers.IO) {
            container.appLockManager.clearPin()
            logAudit("SECURITY", "Local Webvex PIN removed.")
            refreshEnvironmentState()
            volatileState.update { it.copy(statusMessage = "Local Webvex PIN removed.") }
        }
    }

    fun setRequireLock(enabled: Boolean) {
        container.preferences.setRequireLockForVaultAndSettings(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            logAudit("SECURITY", "Settings/vault lock ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    fun unlockWithPin(candidate: String): Boolean {
        val ok = container.appLockManager.verifyPin(candidate)
        if (ok) {
            volatileState.update { it.copy(isVaultUnlocked = true, statusMessage = null) }
        } else {
            volatileState.update { it.copy(statusMessage = "Incorrect PIN.") }
        }
        return ok
    }

    fun markUnlockedByBiometric() {
        volatileState.update { it.copy(isVaultUnlocked = true, statusMessage = null) }
    }

    fun lockVaultSession() {
        closeInspectedEvent()
        volatileState.update { it.copy(isVaultUnlocked = false) }
    }

    fun inspectEvent(event: SecurityEventEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val decrypted = container.vault.decryptEvent(
                metadataRelativePath = event.encryptedMetadataFile,
                frontPhotoRelativePath = event.encryptedFrontPhotoFile,
                rearPhotoRelativePath = event.encryptedRearPhotoFile
            )
            if (decrypted == null) {
                volatileState.update {
                    it.copy(statusMessage = "Failed to decrypt evidence with Android Keystore.")
                }
            } else {
                volatileState.update { it.copy(inspectedEvent = decrypted) }
            }
        }
    }

    fun closeInspectedEvent() {
        val current = volatileState.value.inspectedEvent
        if (current != null) {
            EncryptedEnvelope.wipe(current.frontPhotoBytes)
            EncryptedEnvelope.wipe(current.rearPhotoBytes)
        }
        volatileState.update { it.copy(inspectedEvent = null) }
    }

    fun retryDelivery(event: SecurityEventEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!container.preferences.current().telegramDeliveryEnabled ||
                !container.telegramAdapter.isConfigured()
            ) {
                volatileState.update {
                    it.copy(statusMessage = "Configure and enable Telegram delivery in Settings first.")
                }
                return@launch
            }
            container.database.securityEventDao().updateDeliveryState(
                eventId = event.id,
                status = DeliveryStatus.QUEUED.name,
                retryCount = 0,
                lastError = null,
                adapterId = container.telegramAdapter.id
            )
            container.deliveryScheduler.enqueuePendingDelivery()
            logAudit("DELIVERY", "Re-queued event ${event.id.take(8)} for delivery.")
            volatileState.update { it.copy(statusMessage = "Event queued for WorkManager delivery.") }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            closeInspectedEvent()
            container.vault.deleteEvent(eventId)
            container.database.securityEventDao().deleteById(eventId)
            logAudit("VAULT", "Deleted encrypted evidence event ${eventId.take(8)}.")
            volatileState.update { it.copy(statusMessage = "Event permanently deleted.") }
        }
    }

    fun wipeAllVaultEvidence() {
        viewModelScope.launch(Dispatchers.IO) {
            closeInspectedEvent()
            container.vault.wipeVault()
            container.database.securityEventDao().deleteAll()
            logAudit("VAULT", "All encrypted local evidence wiped by user.")
            volatileState.update { it.copy(statusMessage = "All encrypted evidence wiped.") }
        }
    }

    fun dismissStatusMessage() {
        volatileState.update { it.copy(statusMessage = null) }
    }

    fun postStatusMessage(message: String) {
        volatileState.update { it.copy(statusMessage = message) }
    }

    private suspend fun logAudit(category: String, message: String) {
        container.database.auditLogDao().insert(
            AuditLogEntity(
                timestampEpochMs = System.currentTimeMillis(),
                category = category,
                message = message
            )
        )
    }

    private fun maskChatId(chatId: String): String {
        if (chatId.isBlank()) return ""
        return if (chatId.length <= 4) "****" else "${chatId.take(2)}***${chatId.takeLast(2)}"
    }

    class Factory(private val container: WebvexContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WebvexViewModel(container) as T
        }
    }
}
