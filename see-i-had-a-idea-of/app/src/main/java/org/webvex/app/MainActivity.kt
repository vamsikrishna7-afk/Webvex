package org.webvex.app

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.webvex.app.capability.PermissionGate
import org.webvex.app.capability.WebvexDeviceAdminReceiver
import org.webvex.app.ui.WebvexViewModel
import org.webvex.app.ui.screens.AuthGateScreen
import org.webvex.app.ui.screens.CapabilitiesScreen
import org.webvex.app.ui.screens.DashboardScreen
import org.webvex.app.ui.screens.OnboardingScreen
import org.webvex.app.ui.screens.PrivacyPolicyScreen
import org.webvex.app.ui.screens.SettingsScreen
import org.webvex.app.ui.screens.TimelineScreen
import org.webvex.app.ui.theme.WebvexTheme

private enum class WebvexRoute(val title: String, val isProtected: Boolean) {
    DASHBOARD("Webvex", false),
    CAPABILITIES("Capabilities", false),
    TIMELINE("Encrypted Vault & Audit", true),
    SETTINGS("Settings", true),
    PRIVACY("Privacy Policy", false)
}

class MainActivity : FragmentActivity() {

    private val viewModel: WebvexViewModel by viewModels {
        WebvexViewModel.Factory((application as WebvexApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as WebvexApplication).container

        setContent {
            WebvexTheme {
                WebvexAppRoot(
                    activity = this,
                    container = container,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshEnvironmentState()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebvexAppRoot(
    activity: FragmentActivity,
    container: WebvexContainer,
    viewModel: WebvexViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var route by remember { mutableStateOf(WebvexRoute.DASHBOARD) }
    var pendingCameraTarget by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingCameraTarget
        pendingCameraTarget = null
        if (granted) {
            when (target) {
                "front" -> viewModel.setFrontCameraEnabled(true)
                "rear" -> viewModel.setRearCameraEnabled(true)
            }
        } else {
            viewModel.postStatusMessage("Camera permission denied; photo capture remains off.")
        }
        viewModel.refreshEnvironmentState()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.setLocationTaggingEnabled(true)
        } else {
            viewModel.postStatusMessage("Location permission denied; location tagging remains off.")
        }
        viewModel.refreshEnvironmentState()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshEnvironmentState()
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshEnvironmentState()
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissStatusMessage()
    }

    val needsSecureWindow = route.isProtected || state.inspectedEvent != null
    DisposableEffect(needsSecureWindow) {
        container.appLockManager.applySecureScreenFlag(activity, needsSecureWindow)
        onDispose {
            container.appLockManager.applySecureScreenFlag(activity, false)
        }
    }

    if (!state.settings.onboardingCompleted || !state.settings.ownershipConfirmed) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Webvex Setup") }) },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                OnboardingScreen(
                    onConfirmOwnership = { viewModel.confirmOwnershipAndFinishOnboarding() }
                )
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route.title) },
                navigationIcon = {
                    if (route != WebvexRoute.DASHBOARD) {
                        IconButton(
                            onClick = {
                                viewModel.closeInspectedEvent()
                                route = WebvexRoute.DASHBOARD
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (route.isProtected && state.isLockActive) {
                AuthGateScreen(
                    biometricStatus = state.biometricStatus,
                    hasLocalPin = state.hasLocalPin,
                    errorMessage = state.statusMessage,
                    onRequestBiometric = {
                        container.appLockManager.promptBiometric(
                            activity = activity,
                            onSuccess = { viewModel.markUnlockedByBiometric() },
                            onUsePinFallback = {
                                if (!state.hasLocalPin) {
                                    viewModel.postStatusMessage(
                                        "Biometric cancelled. Set a local Webvex PIN or retry biometrics."
                                    )
                                }
                            },
                            onError = { err -> viewModel.postStatusMessage(err) }
                        )
                    },
                    onSubmitPin = { pin -> viewModel.unlockWithPin(pin) },
                    onCancel = { route = WebvexRoute.DASHBOARD }
                )
            } else {
                when (route) {
                    WebvexRoute.DASHBOARD -> DashboardScreen(
                        state = state,
                        onRunFakeEventTest = { viewModel.runFakeEventTestHarness() },
                        onOpenCapabilities = {
                            viewModel.refreshEnvironmentState()
                            route = WebvexRoute.CAPABILITIES
                        },
                        onOpenTimeline = { route = WebvexRoute.TIMELINE },
                        onOpenSettings = { route = WebvexRoute.SETTINGS },
                        onOpenPrivacyPolicy = { route = WebvexRoute.PRIVACY }
                    )
                    WebvexRoute.CAPABILITIES -> CapabilitiesScreen(
                        capabilities = state.capabilities,
                        onRefresh = { viewModel.refreshEnvironmentState() }
                    )
                    WebvexRoute.TIMELINE -> TimelineScreen(
                        events = state.events,
                        auditLogs = state.auditLogs,
                        inspectedEvent = state.inspectedEvent,
                        onInspectEvent = { viewModel.inspectEvent(it) },
                        onCloseInspectedEvent = { viewModel.closeInspectedEvent() },
                        onRetryDelivery = { viewModel.retryDelivery(it) },
                        onDeleteEvent = { viewModel.deleteEvent(it) },
                        onWipeAllEvidence = { viewModel.wipeAllVaultEvidence() }
                    )
                    WebvexRoute.SETTINGS -> SettingsScreen(
                        state = state,
                        onRequestDeviceAdmin = {
                            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(
                                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                    ComponentName(activity, WebvexDeviceAdminReceiver::class.java)
                                )
                                putExtra(
                                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                    activity.getString(R.string.device_admin_description)
                                )
                            }
                            deviceAdminLauncher.launch(intent)
                        },
                        onToggleFailedUnlock = { viewModel.setFailedUnlockEnabled(it) },
                        onThresholdChange = { viewModel.setFailedUnlockThreshold(it) },
                        onToggleFrontCamera = { enabled ->
                            if (!enabled) {
                                viewModel.setFrontCameraEnabled(false)
                            } else if (PermissionGate.hasCameraPermission(activity)) {
                                viewModel.setFrontCameraEnabled(true)
                            } else {
                                pendingCameraTarget = "front"
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onToggleRearCamera = { enabled ->
                            if (!enabled) {
                                viewModel.setRearCameraEnabled(false)
                            } else if (PermissionGate.hasCameraPermission(activity)) {
                                viewModel.setRearCameraEnabled(true)
                            } else {
                                pendingCameraTarget = "rear"
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onToggleLocation = { enabled ->
                            if (!enabled) {
                                viewModel.setLocationTaggingEnabled(false)
                            } else if (PermissionGate.hasLocationPermission(activity)) {
                                viewModel.setLocationTaggingEnabled(true)
                            } else {
                                locationPermissionLauncher.launch(
                                    PermissionGate.locationPermissionsToRequest()
                                )
                            }
                        },
                        onRequestNotificationPermission = {
                            val perms = PermissionGate.notificationPermissionsToRequest()
                            if (perms.isEmpty() || PermissionGate.hasNotificationPermission(activity)) {
                                viewModel.postStatusMessage("Notification permission is already granted.")
                            } else {
                                notificationPermissionLauncher.launch(perms)
                            }
                        },
                        onToggleTelegramDelivery = { viewModel.setTelegramDeliveryEnabled(it) },
                        onSaveTelegramCredentials = { token, chat ->
                            viewModel.saveTelegramCredentials(token, chat)
                        },
                        onClearTelegramCredentials = { viewModel.clearTelegramCredentials() },
                        onSendTelegramTestPing = { viewModel.sendTelegramTestPing() },
                        onSavePin = { viewModel.setLocalPin(it) },
                        onClearPin = { viewModel.clearLocalPin() },
                        onToggleRequireLock = { viewModel.setRequireLock(it) },
                        onLockNow = {
                            viewModel.lockVaultSession()
                            route = WebvexRoute.DASHBOARD
                        }
                    )
                    WebvexRoute.PRIVACY -> PrivacyPolicyScreen()
                }
            }
        }
    }
}

