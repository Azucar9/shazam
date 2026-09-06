package com.shzm.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shzm.ui.theme.ShzmBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val currentUrl by viewModel.serverUrl.collectAsState()
    var inputUrl by remember(currentUrl) { mutableStateOf(currentUrl) }
    var showSavedMessage by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            // Backend Connectivity Section
            Text(
                text = "Backend Server Connection",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ShzmBlue
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Default backend is https://shzm-api.heybram.com/. You can also customize this for local testing or custom environments.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = inputUrl,
                onValueChange = {
                    inputUrl = it
                    showSavedMessage = false
                },
                label = { Text("API Server Base URL") },
                leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Preset Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = inputUrl == "http://10.0.2.2:8080/",
                    onClick = { inputUrl = "http://10.0.2.2:8080/" },
                    label = { Text("Emulator") }
                )
                FilterChip(
                    selected = inputUrl == "http://localhost:8080/",
                    onClick = { inputUrl = "http://localhost:8080/" },
                    label = { Text("Localhost") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    viewModel.updateServerUrl(inputUrl)
                    showSavedMessage = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShzmBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Server Configuration", fontWeight = FontWeight.SemiBold)
            }

            if (showSavedMessage) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Server URL saved successfully!",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))

            // App Information Section
            Text(
                text = "About Shzm",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = ShzmBlue)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Shzm Music Recognition", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Version 1.0.0 • Clean Architecture", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Features: 11 kHz mono PCM audio fingerprinting, Hann window STFT peak detection, 256-partition PostgreSQL inverted index, and offline-cached recognition history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
