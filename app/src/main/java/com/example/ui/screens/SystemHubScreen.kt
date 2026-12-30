package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiProviderId
import com.example.data.model.DenoLanguage
import com.example.data.model.ResponseLength
import com.example.data.model.SearchProviderId
import com.example.ui.components.DenoEmptyState
import com.example.ui.components.DenoGlassCard
import com.example.ui.components.DenoSectionHeader
import com.example.ui.components.DenoStatusPill
import com.example.ui.theme.DenoAmber
import com.example.ui.theme.DenoCrimson
import com.example.ui.theme.DenoCyan
import com.example.ui.theme.DenoEmerald
import com.example.ui.theme.DenoObsidian
import com.example.ui.theme.DenoSurface
import com.example.ui.theme.DenoSurfaceBorder
import com.example.ui.viewmodel.DenoViewModel
import com.example.ui.viewmodel.LoadableList

@Composable
fun SystemHubScreen(
    viewModel: DenoViewModel,
    userEmail: String,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Providers", "Memory", "Activity", "Diagnostics", "Security", "Settings")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text("SYSTEM HUB", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("AI providers, memory, diagnostics, security & preferences", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> ProvidersTab(viewModel)
                1 -> MemoryTab(viewModel)
                2 -> ActivityTab(viewModel)
                3 -> DiagnosticsTab(viewModel)
                4 -> SecurityTab(viewModel, userEmail, onSignOut)
                else -> SettingsTab(viewModel)
            }
        }
    }
}

@Composable
private fun ProvidersTab(viewModel: DenoViewModel) {
    val stats by viewModel.providerStats.collectAsStateWithLifecycle()
    val testMsg by viewModel.providerTestMessage.collectAsStateWithLifecycle()

    var searchProvider by remember { mutableStateOf(viewModel.prefs.activeSearchProvider) }
    var searchKey by remember { mutableStateOf("") }

    if (testMsg != null) {
        DenoGlassCard(borderColor = DenoCyan.copy(alpha = 0.5f)) {
            Text("CONNECTION TEST", style = MaterialTheme.typography.labelSmall, color = DenoCyan)
            Spacer(modifier = Modifier.height(4.dp))
            Text(testMsg.orEmpty(), style = MaterialTheme.typography.bodyMedium)
        }
    }

    stats.forEach { stat ->
        var enabled by remember(stat.provider, stat.enabled) { mutableStateOf(stat.enabled) }
        var model by remember(stat.provider, stat.modelName) { mutableStateOf(stat.modelName) }
        var endpoint by remember(stat.provider, stat.endpoint) { mutableStateOf(stat.endpoint) }
        var apiKeyInput by remember(stat.provider) { mutableStateOf("") }
        var priority by remember(stat.provider, stat.priority) { mutableStateOf(stat.priority.toString()) }

        DenoGlassCard(
            borderColor = if (stat.inCooldown) DenoAmber.copy(alpha = 0.6f)
            else if (stat.enabled) DenoCyan.copy(alpha = 0.4f)
            else DenoSurfaceBorder
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stat.provider.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Requests: ${stat.requestsUsed} · ~${stat.estimatedTokens} tok · Avg: ${stat.avgLatencyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            if (stat.inCooldown) {
                Spacer(modifier = Modifier.height(4.dp))
                DenoStatusPill("COOLDOWN", DenoAmber)
            }
            if (stat.lastError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Last error: ${stat.lastError}", style = MaterialTheme.typography.labelSmall, color = DenoCrimson)
            }

            Spacer(modifier = Modifier.height(8.dp))
            if (stat.provider == AiProviderId.GEMINI) {
                Text(
                    "Powered by Firebase AI Logic with App Check. Automatic failover: gemini-4-hydrogen → gemini-3.5-flash-lite. No API key required.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DenoEmerald
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = priority,
                        onValueChange = { priority = it.filter(Char::isDigit) },
                        label = { Text("Priority") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (stat.provider.needsApiKey) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Key (${viewModel.prefs.maskKey(viewModel.prefs.getProviderKey(stat.provider))})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        viewModel.saveProviderConfig(
                            stat.provider,
                            enabled,
                            priority.toIntOrNull() ?: stat.priority,
                            model,
                            endpoint,
                            apiKeyInput.ifBlank { null }
                        )
                        apiKeyInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian)
                ) { Text("Save") }
                OutlinedButton(onClick = { viewModel.testProvider(stat.provider) }) { Text("Test") }
                if (stat.provider.needsApiKey && stat.hasKeyConfigured) {
                    OutlinedButton(onClick = { viewModel.clearProviderKey(stat.provider) }) { Text("Clear Key") }
                }
            }
        }
    }

    DenoGlassCard {
        DenoSectionHeader("REAL-TIME WEB SEARCH", "Optional Tavily or Brave Search API key (stored locally)")
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchProviderId.entries.forEach { p ->
                FilterChip(
                    selected = searchProvider == p,
                    onClick = { searchProvider = p },
                    label = { Text(p.displayName) }
                )
            }
        }
        if (searchProvider != SearchProviderId.NONE) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchKey,
                onValueChange = { searchKey = it },
                label = { Text("API Key (${viewModel.prefs.maskKey(viewModel.prefs.getSearchKey(searchProvider))})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.saveSearchConfig(searchProvider, searchKey)
                searchKey = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Save Web Search Settings") }
    }
}

@Composable
private fun MemoryTab(viewModel: DenoViewModel) {
    val state by viewModel.memoriesState.collectAsStateWithLifecycle()
    val memories = (state as? LoadableList.Ready)?.items.orEmpty()

    var keyText by remember { mutableStateOf("") }
    var valText by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Preferences") }

    DenoGlassCard {
        DenoSectionHeader("ADD PERSONAL MEMORY", "You control what DENO remembers across conversations")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = keyText,
            onValueChange = { keyText = it },
            label = { Text("Key (e.g. Preferred IDE)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("memory_key_input")
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = valText,
            onValueChange = { valText = it },
            label = { Text("Value (e.g. Visual Studio Code)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("memory_value_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.addMemory(keyText, valText, cat)
                keyText = ""
                valText = ""
            },
            enabled = keyText.isNotBlank() && valText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_memory_button")
        ) { Text("Remember") }
    }

    if (memories.isEmpty()) {
        DenoEmptyState(
            icon = Icons.Rounded.Memory,
            title = "No stored memories",
            message = "Add preferences, ongoing projects, or favorite tools so DENO personalizes replies."
        )
    } else {
        memories.forEach { mem ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DenoSurface,
                border = BorderStroke(1.dp, DenoSurfaceBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mem.memoryKey, style = MaterialTheme.typography.titleMedium)
                        Text(mem.memoryValue, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = mem.enabled, onCheckedChange = { viewModel.toggleMemory(mem) })
                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", tint = DenoCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityTab(viewModel: DenoViewModel) {
    val state by viewModel.activityState.collectAsStateWithLifecycle()
    val logs = (state as? LoadableList.Ready)?.items.orEmpty()

    DenoSectionHeader("AUTOMATION & AUDIT LOG", "Recent mobile, cloud AI, and laptop actions")
    if (logs.isEmpty()) {
        Text("No logged activity yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        logs.forEach { log ->
            val color = when (log.status) {
                "SUCCESS" -> DenoEmerald
                "ERROR" -> DenoCrimson
                else -> DenoAmber
            }
            DenoGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(log.action, style = MaterialTheme.typography.titleMedium)
                    DenoStatusPill(log.status, color)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("${log.targetDevice} · ${log.detail}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DiagnosticsTab(viewModel: DenoViewModel) {
    val diag by viewModel.diagnostics.collectAsStateWithLifecycle()
    val telemetry by viewModel.laptopTelemetry.collectAsStateWithLifecycle()

    DenoGlassCard {
        DenoSectionHeader("SYSTEM DIAGNOSTICS", "Real-time Android telemetry")
        Spacer(modifier = Modifier.height(10.dp))
        DiagRow("Platform", diag.androidVersion)
        DiagRow("CPU Cores", "${diag.cpuCores} cores")
        DiagRow("RAM Usage", "${diag.ramUsedMb} / ${diag.ramTotalMb} MB")
        DiagRow("Storage Free", String.format("%.1f / %.1f GB", diag.storageFreeGb, diag.storageTotalGb))
        DiagRow("Battery", "${diag.batteryPercent}% (${if (diag.isCharging) "Charging" else "Discharging"})")
        DiagRow("Network", diag.networkLabel)
        DiagRow("Flashlight HW", if (diag.flashlightAvailable) "Available" else "Unavailable")
        DiagRow("Mic Permission", if (diag.micPermissionGranted) "Granted" else "Not granted")
        DiagRow("Contacts Permission", if (diag.contactsPermissionGranted) "Granted" else "Not granted")
        DiagRow("Windows Bridge", telemetry.statusMessage)
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { viewModel.refreshDiagnostics() },
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("refresh_diagnostics_button")
        ) { Text("Refresh Diagnostics") }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SecurityTab(
    viewModel: DenoViewModel,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val micMuted by viewModel.micMuted.collectAsStateWithLifecycle()
    var requireConfirm by remember { mutableStateOf(viewModel.prefs.requireActionConfirmation) }

    DenoGlassCard {
        DenoSectionHeader("SECURITY & PRIVACY", "Signed in as $userEmail")
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Microphone Privacy Mute", style = MaterialTheme.typography.titleMedium)
                Text("Blocks listening and stops standby service.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = micMuted, onCheckedChange = { viewModel.setMicPrivacyMuted(it) })
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Confirm Sensitive Actions", style = MaterialTheme.typography.titleMedium)
                Text("Requires approval before shutdown, restart, calls, or emails.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = requireConfirm,
                onCheckedChange = {
                    requireConfirm = it
                    viewModel.prefs.requireActionConfirmation = it
                }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = { viewModel.controls.openAssistantSettings() },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Default Digital Assistant Settings") }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { viewModel.controls.openAppSettings() },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Manage Android Permissions") }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = { viewModel.emergencyStop() },
            colors = ButtonDefaults.buttonColors(containerColor = DenoCrimson),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("emergency_stop_button")
        ) {
            Icon(Icons.Rounded.Emergency, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Emergency Stop All Actions")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.Rounded.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sign Out")
        }
    }
}

@Composable
private fun SettingsTab(viewModel: DenoViewModel) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "Sir") }
    var addressAs by remember(profile?.addressAs) { mutableStateOf(profile?.addressAs ?: "Sir") }
    var language by remember(profile?.preferredLanguage) { mutableStateOf(DenoLanguage.fromRaw(profile?.preferredLanguage)) }
    var responseLength by remember(profile?.responseLength) { mutableStateOf(ResponseLength.fromRaw(profile?.responseLength)) }
    var autoSpeak by remember(profile?.autoSpeak) { mutableStateOf(profile?.autoSpeak ?: true) }
    var speechRate by remember { mutableFloatStateOf(viewModel.prefs.speechRate) }

    DenoGlassCard {
        DenoSectionHeader("DENO PERSONA & VOICE", "Synced to your account")
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Your Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = addressAs,
            onValueChange = { addressAs = it },
            label = { Text("Address me as") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text("LANGUAGE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DenoLanguage.entries.take(2).forEach { lang ->
                FilterChip(selected = language == lang, onClick = { language = lang }, label = { Text(lang.displayName) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DenoLanguage.entries.drop(2).forEach { lang ->
                FilterChip(selected = language == lang, onClick = { language = lang }, label = { Text(lang.displayName) })
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text("RESPONSE LENGTH", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ResponseLength.entries.forEach { len ->
                FilterChip(selected = responseLength == len, onClick = { responseLength = len }, label = { Text(len.displayName) })
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-speak responses", style = MaterialTheme.typography.titleMedium)
            Switch(checked = autoSpeak, onCheckedChange = { autoSpeak = it })
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("Speech Rate (${String.format("%.2fx", speechRate)})", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = speechRate,
            onValueChange = {
                speechRate = it
                viewModel.prefs.speechRate = it
            },
            valueRange = 0.7f..1.5f
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { viewModel.updateProfile(displayName, language, addressAs, responseLength, autoSpeak) },
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button")
        ) { Text("Save Preferences") }
    }
}
