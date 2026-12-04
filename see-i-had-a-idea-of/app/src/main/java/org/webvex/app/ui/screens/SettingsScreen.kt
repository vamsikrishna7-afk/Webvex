package org.webvex.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.webvex.app.delivery.PlannedAdapters
import org.webvex.app.ui.WebvexUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: WebvexUiState,
    onRequestDeviceAdmin: () -> Unit,
    onToggleFailedUnlock: (Boolean) -> Unit,
    onThresholdChange: (Int) -> Unit,
    onToggleFrontCamera: (Boolean) -> Unit,
    onToggleRearCamera: (Boolean) -> Unit,
    onToggleLocation: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleTelegramDelivery: (Boolean) -> Unit,
    onSaveTelegramCredentials: (String, String) -> Unit,
    onClearTelegramCredentials: () -> Unit,
    onSendTelegramTestPing: () -> Unit,
    onSavePin: (String) -> Unit,
    onClearPin: () -> Unit,
    onToggleRequireLock: (Boolean) -> Unit,
    onLockNow: () -> Unit
) {
    var botTokenInput by remember { mutableStateOf("") }
    var chatIdInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Trigger & Permissions (Least Privilege)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Device Administrator: " + if (state.isDeviceAdminActive) "Active" else "Not active",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!state.isDeviceAdminActive) {
                    OutlinedButton(
                        onClick = onRequestDeviceAdmin,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Activate Optional Device Admin")
                    }
                }

                SettingSwitchRow(
                    title = "Failed-unlock trigger",
                    subtitle = "Listen for Device Admin failed unlock attempts (OS/OEM dependent).",
                    checked = state.settings.failedUnlockTriggerEnabled,
                    onCheckedChange = onToggleFailedUnlock
                )

                Text(
                    text = "Failed-attempt threshold: ${state.settings.failedUnlockThreshold}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = state.settings.failedUnlockThreshold.toFloat(),
                    onValueChange = { onThresholdChange(it.roundToInt()) },
                    valueRange = 1f..5f,
                    steps = 3
                )

                SettingSwitchRow(
                    title = "Front camera capture",
                    subtitle = "Requests CAMERA permission only when turned on.",
                    checked = state.settings.frontCameraEnabled,
                    onCheckedChange = onToggleFrontCamera
                )
                SettingSwitchRow(
                    title = "Rear camera capture (optional)",
                    subtitle = "Also attempt rear lens capture when triggered.",
                    checked = state.settings.rearCameraEnabled,
                    onCheckedChange = onToggleRearCamera
                )
                SettingSwitchRow(
                    title = "Location tagging (optional)",
                    subtitle = "Requests location permission only when turned on.",
                    checked = state.settings.locationTaggingEnabled,
                    onCheckedChange = onToggleLocation
                )
                OutlinedButton(
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Check / Request Notification Permission (Android 13+)")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Telegram Delivery Adapter (Opt-In)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (state.hasTelegramCredentials) {
                        "Encrypted credentials saved locally (Chat ID: ${state.savedTelegramChatIdPreview})."
                    } else {
                        "No Telegram credentials saved. Evidence stays local until configured."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                SettingSwitchRow(
                    title = "Enable Telegram delivery queue",
                    subtitle = "Delivers encrypted-at-rest evidence via WorkManager when online.",
                    checked = state.settings.telegramDeliveryEnabled,
                    onCheckedChange = onToggleTelegramDelivery
                )

                OutlinedTextField(
                    value = botTokenInput,
                    onValueChange = { botTokenInput = it },
                    label = { Text("Telegram Bot Token (@BotFather)") },
                    singleLine = true,
                    visualTransformation = if (showToken) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = "Toggle token visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = chatIdInput,
                    onValueChange = { chatIdInput = it },
                    label = { Text("Telegram Chat ID or @channel") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveTelegramCredentials(botTokenInput, chatIdInput)
                            botTokenInput = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Encrypted")
                    }
                    OutlinedButton(
                        onClick = onSendTelegramTestPing,
                        enabled = state.hasTelegramCredentials && !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test Ping")
                    }
                }

                if (state.hasTelegramCredentials) {
                    OutlinedButton(
                        onClick = onClearTelegramCredentials,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete Saved Telegram Credentials")
                    }
                }

                Text(
                    text = "Other delivery adapters (behind same DeliveryAdapter interface, post-MVP): " +
                        PlannedAdapters.all().joinToString { it.displayName },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Biometric & PIN Settings Lock",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                SettingSwitchRow(
                    title = "Require authentication for Settings & Vault",
                    subtitle = "Protects decrypted evidence and delivery secrets with FLAG_SECURE.",
                    checked = state.settings.requireLockForVaultAndSettings,
                    onCheckedChange = onToggleRequireLock
                )

                OutlinedTextField(
                    value = newPinInput,
                    onValueChange = { newPinInput = it },
                    label = { Text("Set or Update Local PIN (6-12 chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val candidate = newPinInput
                            newPinInput = ""
                            onSavePin(candidate)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save PIN")
                    }
                    if (state.hasLocalPin) {
                        OutlinedButton(
                            onClick = onClearPin,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Remove PIN")
                        }
                    }
                }

                OutlinedButton(
                    onClick = onLockNow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lock Vault Session Now")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
