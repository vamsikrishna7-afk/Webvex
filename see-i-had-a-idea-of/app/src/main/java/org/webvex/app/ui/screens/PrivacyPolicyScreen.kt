package org.webvex.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyPolicyScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Webvex Privacy Policy & Security Baseline",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "1. Local-First Ownership: Webvex does not operate a mandatory cloud service, require an account, or include advertising, telemetry, or third-party analytics SDKs."
        )
        Text(
            text = "2. Local Encryption: Evidence metadata, photos, and delivery credentials are encrypted at rest inside app-private storage using keys managed by Android Keystore (AES-256-GCM). Android cloud backups and device transfers are disabled."
        )
        Text(
            text = "3. Least-Privilege Permissions: Camera, location, notification, and Device Administrator permissions remain disabled until you explicitly turn on the corresponding feature."
        )
        Text(
            text = "4. User-Controlled Delivery: If you enable Telegram delivery, alerts are transmitted directly over modern TLS (HTTPS) to api.telegram.org using your own bot token and chat ID. No intermediary Webvex server receives your data."
        )
        Text(
            text = "5. Deletion & Auditability: Every capture, delivery attempt, setting change, and deletion is logged locally in your audit timeline. You can permanently overwrite and delete individual events or wipe the entire vault at any time."
        )
        Text(
            text = "6. Authorized Use Only: Webvex is strictly for devices you own or administer. Covert monitoring or credential collection is never supported."
        )
    }
}
