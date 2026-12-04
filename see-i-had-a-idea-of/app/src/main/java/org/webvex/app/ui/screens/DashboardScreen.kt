package org.webvex.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.webvex.app.capability.CapabilityStatus
import org.webvex.app.ui.WebvexUiState

@Composable
fun DashboardScreen(
    state: WebvexUiState,
    onRunFakeEventTest: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val readyCount = state.capabilities.count { it.status == CapabilityStatus.SUPPORTED_READY }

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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Protection Overview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text("Device ownership confirmed: Yes")
                Text(
                    "Failed-unlock listener: " +
                        if (state.settings.failedUnlockTriggerEnabled && state.isDeviceAdminActive) {
                            "Enabled (threshold ${state.settings.failedUnlockThreshold})"
                        } else {
                            "Off"
                        }
                )
                Text(
                    "Telegram delivery: " +
                        if (state.settings.telegramDeliveryEnabled && state.hasTelegramCredentials) {
                            "Enabled (offline queue active)"
                        } else {
                            "Off (local encrypted vault only)"
                        }
                )
                Text("Local encrypted events stored: ${state.events.size}")
                Text("Capabilities ready: $readyCount of ${state.capabilities.size}")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Fake-Event Test Harness",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Generates a synthetic encrypted event (and queues Telegram delivery if enabled) to verify storage, encryption, and offline retry without triggering lock-screen failures.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = onRunFakeEventTest,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("  Run Fake-Event Test")
                }
            }
        }

        OutlinedButton(
            onClick = onOpenCapabilities,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Info, contentDescription = null)
            Text("  Device Capabilities & Fallbacks")
        }

        OutlinedButton(
            onClick = onOpenTimeline,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.History, contentDescription = null)
            Text("  Encrypted Timeline & Audit Log (${state.events.size})")
        }

        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Settings, contentDescription = null)
            Text("  Protection & Delivery Settings")
        }

        OutlinedButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.PrivacyTip, contentDescription = null)
            Text("  Privacy Policy & Security Baseline")
        }
    }
}
