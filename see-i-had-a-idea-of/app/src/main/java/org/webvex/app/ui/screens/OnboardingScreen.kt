package org.webvex.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(
    onConfirmOwnership: () -> Unit
) {
    var ownershipChecked by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Welcome to Webvex",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Open-source, privacy-first anti-theft protection for devices you own or administer.",
            style = MaterialTheme.typography.bodyLarge
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Core Guarantees", style = MaterialTheme.typography.titleMedium)
                Text("• No Webvex account, ads, analytics, or tracking.")
                Text("• Evidence is encrypted locally using Android Keystore AES-256-GCM.")
                Text("• Permissions (camera, location, device admin) are off by default and requested only when you enable them.")
                Text("• Alert channels (Telegram first) are strictly opt-in and user-controlled.")
                Text("• Unsupported OEM/Android behaviors are reported honestly on the Capabilities screen.")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Checkbox(
                    checked = ownershipChecked,
                    onCheckedChange = { ownershipChecked = it }
                )
                Text(
                    text = "I confirm that I own or am explicitly authorized to administer this device. I will not use Webvex for covert monitoring or on another person's device.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onConfirmOwnership,
            enabled = ownershipChecked,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Confirm Ownership & Continue")
        }
    }
}
