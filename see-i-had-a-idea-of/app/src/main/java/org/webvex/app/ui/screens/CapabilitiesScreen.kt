package org.webvex.app.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.webvex.app.capability.CapabilityStatus
import org.webvex.app.capability.DeviceCapability

@Composable
fun CapabilitiesScreen(
    capabilities: List<DeviceCapability>,
    onRefresh: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Runtime Compatibility Report",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • ${Build.MANUFACTURER} ${Build.MODEL}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Webvex detects features at runtime and explains OS or OEM limits honestly instead of pretending every device behaves identically.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp)
            )
            Button(
                onClick = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Text("Re-check Capabilities")
            }
        }

        items(capabilities, key = { it.id.name }) { cap ->
            CapabilityCard(cap)
        }
    }
}

@Composable
private fun CapabilityCard(capability: DeviceCapability) {
    val statusColor = when (capability.status) {
        CapabilityStatus.SUPPORTED_READY -> MaterialTheme.colorScheme.secondary
        CapabilityStatus.NEEDS_PERMISSION,
        CapabilityStatus.NEEDS_SYSTEM_SETTING -> MaterialTheme.colorScheme.primary
        CapabilityStatus.OEM_RESTRICTED,
        CapabilityStatus.UNSUPPORTED -> MaterialTheme.colorScheme.error
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = capability.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            text = capability.status.label,
                            color = statusColor
                        )
                    }
                )
            }
            Text(
                text = capability.explanation,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Fallback: ${capability.fallbackNote}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
