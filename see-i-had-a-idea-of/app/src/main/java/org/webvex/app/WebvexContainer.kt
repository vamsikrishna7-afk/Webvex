package org.webvex.app

import android.content.Context
import org.webvex.app.capability.CapabilityDetector
import org.webvex.app.capture.Camera2SingleShotCapturer
import org.webvex.app.capture.EvidenceCaptureCoordinator
import org.webvex.app.capture.LocationSnapshotProvider
import org.webvex.app.data.db.WebvexDatabase
import org.webvex.app.data.preferences.ProtectionPreferences
import org.webvex.app.data.vault.EncryptedEvidenceVault
import org.webvex.app.delivery.DeliveryScheduler
import org.webvex.app.delivery.PlannedAdapters
import org.webvex.app.delivery.TelegramDeliveryAdapter
import org.webvex.app.security.AppLockManager
import org.webvex.app.security.KeystoreCryptoManager
import org.webvex.app.security.SecureConfigStore

/**
 * Manual dependency container keeping all security, storage, capture, and delivery wiring explicit.
 */
class WebvexContainer(context: Context) {
    private val appContext = context.applicationContext

    val cryptoManager: KeystoreCryptoManager by lazy { KeystoreCryptoManager() }
    val secureConfigStore: SecureConfigStore by lazy { SecureConfigStore(appContext, cryptoManager) }
    val appLockManager: AppLockManager by lazy { AppLockManager(appContext, secureConfigStore) }
    val capabilityDetector: CapabilityDetector by lazy { CapabilityDetector(appContext, appLockManager) }
    val preferences: ProtectionPreferences by lazy { ProtectionPreferences(appContext) }
    val database: WebvexDatabase by lazy { WebvexDatabase.build(appContext) }
    val vault: EncryptedEvidenceVault by lazy { EncryptedEvidenceVault(appContext, cryptoManager) }

    val telegramAdapter: TelegramDeliveryAdapter by lazy { TelegramDeliveryAdapter(secureConfigStore) }
    val plannedAdapters by lazy { PlannedAdapters.all() }
    val deliveryScheduler: DeliveryScheduler by lazy { DeliveryScheduler(appContext) }

    val cameraCapturer: Camera2SingleShotCapturer by lazy { Camera2SingleShotCapturer(appContext) }
    val locationProvider: LocationSnapshotProvider by lazy { LocationSnapshotProvider(appContext) }

    val captureCoordinator: EvidenceCaptureCoordinator by lazy {
        EvidenceCaptureCoordinator(
            preferences = preferences,
            vault = vault,
            eventDao = database.securityEventDao(),
            auditDao = database.auditLogDao(),
            cameraCapturer = cameraCapturer,
            locationProvider = locationProvider,
            telegramAdapter = telegramAdapter,
            deliveryScheduler = deliveryScheduler
        )
    }
}
