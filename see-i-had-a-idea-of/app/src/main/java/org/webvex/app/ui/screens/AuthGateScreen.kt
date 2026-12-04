package org.webvex.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.webvex.app.security.AppLockManager

@Composable
fun AuthGateScreen(
    biometricStatus: AppLockManager.BiometricStatus,
    hasLocalPin: Boolean,
    errorMessage: String?,
    onRequestBiometric: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onCancel: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Locked",
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Protected Access",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Authenticate to view decrypted evidence or modify security settings. Screenshots are blocked on protected screens.",
            style = MaterialTheme.typography.bodyMedium
        )

        if (biometricStatus == AppLockManager.BiometricStatus.AVAILABLE) {
            Button(
                onClick = onRequestBiometric,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Unlock with Biometrics / Device Credential")
            }
        }

        if (hasLocalPin) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it },
                label = { Text("Webvex PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val candidate = pinInput
                    pinInput = ""
                    onSubmitPin(candidate)
                },
                enabled = pinInput.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Unlock with PIN")
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back to Overview")
        }
    }
}
