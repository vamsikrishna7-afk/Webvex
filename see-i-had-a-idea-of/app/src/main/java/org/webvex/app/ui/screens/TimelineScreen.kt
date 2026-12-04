package org.webvex.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.webvex.app.data.db.AuditLogEntity
import org.webvex.app.data.db.DeliveryStatus
import org.webvex.app.data.db.SecurityEventEntity
import org.webvex.app.data.db.TriggerType
import org.webvex.app.data.vault.DecryptedEvidence
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TimelineScreen(
    events: List<SecurityEventEntity>,
    auditLogs: List<AuditLogEntity>,
    inspectedEvent: DecryptedEvidence?,
    onInspectEvent: (SecurityEventEntity) -> Unit,
    onCloseInspectedEvent: () -> Unit,
    onRetryDelivery: (SecurityEventEntity) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onWipeAllEvidence: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Evidence Vault (${events.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Audit Log (${auditLogs.size})") }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (events.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { showWipeConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Text("  Wipe All Encrypted Evidence")
                        }
                    }
                } else {
                    item {
                        Text(
                            text = "No encrypted events recorded yet. Use the Fake-Event Test Harness on the overview screen to verify local vault encryption.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                items(events, key = { it.id }) { event ->
                    EventCard(
                        event = event,
                        onInspect = { onInspectEvent(event) },
                        onRetry = { onRetryDelivery(event) },
                        onDelete = { onDeleteEvent(event.id) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (auditLogs.isEmpty()) {
                    item {
                        Text("No audit entries yet.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                items(auditLogs, key = { it.id }) { log ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${log.category} • ${formatLocalTime(log.timestampEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = log.message,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (inspectedEvent != null) {
        InspectedEvidenceDialog(
            evidence = inspectedEvent,
            onDismiss = onCloseInspectedEvent
        )
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Wipe all local evidence?") },
            text = {
                Text("This permanently overwrites and deletes all locally encrypted photos and metadata files.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirm = false
                        onWipeAllEvidence()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Wipe Vault")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EventCard(
    event: SecurityEventEntity,
    onInspect: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val triggerLabel = runCatching { TriggerType.valueOf(event.triggerType).label }
        .getOrDefault(event.triggerType)
    val statusLabel = runCatching { DeliveryStatus.valueOf(event.deliveryStatus).label }
        .getOrDefault(event.deliveryStatus)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = triggerLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text("Time: ${formatLocalTime(event.createdAtEpochMs)}")
            Text("Status: $statusLabel")
            if (!event.lastError.isNullOrBlank()) {
                Text(
                    text = "Last notice: ${event.lastError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onInspect) {
                    Text("Decrypt & Inspect")
                }
                Row {
                    IconButton(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = "Retry delivery")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete event",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectedEvidenceDialog(
    evidence: DecryptedEvidence,
    onDismiss: () -> Unit
) {
    val frontBitmap = remember(evidence.frontPhotoBytes) {
        evidence.frontPhotoBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    val rearBitmap = remember(evidence.rearPhotoBytes) {
        evidence.rearPhotoBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Decrypted Evidence") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Event ID: ${evidence.payload.eventId.take(12)}")
                Text("Trigger: ${evidence.payload.triggerType}")
                Text("UTC Time: ${evidence.payload.timestampIso}")
                Text("Device: ${evidence.payload.deviceLabel}")
                if (evidence.payload.latitude != null && evidence.payload.longitude != null) {
                    Text("Location: ${evidence.payload.latitude}, ${evidence.payload.longitude}")
                } else {
                    Text("Location: Not recorded")
                }
                if (evidence.payload.notes.isNotBlank()) {
                    Text("Notes: ${evidence.payload.notes}")
                }
                if (frontBitmap != null) {
                    Text("Front / Sample Image:", fontWeight = FontWeight.Medium)
                    Image(
                        bitmap = frontBitmap,
                        contentDescription = "Decrypted front photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
                if (rearBitmap != null) {
                    Text("Rear Image:", fontWeight = FontWeight.Medium)
                    Image(
                        bitmap = rearBitmap,
                        contentDescription = "Decrypted rear photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close & Wipe Memory")
            }
        }
    )
}

private fun formatLocalTime(epochMs: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return fmt.format(Date(epochMs))
}
