package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PairedDevice
import com.example.data.model.PendingConfirmation
import com.example.ui.components.DenoEmptyState
import com.example.ui.components.DenoGlassCard
import com.example.ui.components.DenoSectionHeader
import com.example.ui.components.DenoStatusPill
import com.example.ui.theme.DenoAmber
import com.example.ui.theme.DenoCrimson
import com.example.ui.theme.DenoCyan
import com.example.ui.theme.DenoElectricBlue
import com.example.ui.theme.DenoEmerald
import com.example.ui.theme.DenoObsidian
import com.example.ui.theme.DenoSurface
import com.example.ui.theme.DenoSurfaceBorder
import com.example.ui.viewmodel.DenoViewModel
import com.example.ui.viewmodel.LoadableList
import java.util.UUID

@Composable
fun ControlCenterScreen(viewModel: DenoViewModel) {
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val torchOn by viewModel.torchOn.collectAsStateWithLifecycle()
    val volume by viewModel.mediaVolume.collectAsStateWithLifecycle()
    val telemetry by viewModel.laptopTelemetry.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()

    var pcName by remember { mutableStateOf("My Windows PC") }
    var pcHost by remember { mutableStateOf("") }
    var pcPort by remember { mutableStateOf("8765") }
    var pcMac by remember { mutableStateOf("") }
    var pcToken by remember { mutableStateOf("") }
    var useTls by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshDiagnostics() }

    val devices = (devicesState as? LoadableList.Ready)?.items.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp)) {
            Text("CONTROL CENTER", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Native Android APIs & paired Windows laptop bridge", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // --- Mobile Control Center ---
        DenoGlassCard(modifier = Modifier.widthIn(max = 680.dp)) {
            DenoSectionHeader("ANDROID MOBILE CONTROL", "${diagnostics.networkLabel} · Battery ${diagnostics.batteryPercent}%")
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ControlTile(
                    icon = Icons.Rounded.FlashlightOn,
                    label = if (torchOn) "Torch ON" else "Flashlight",
                    accent = if (torchOn) DenoEmerald else DenoCyan,
                    modifier = Modifier.weight(1f).testTag("ctrl_flashlight")
                ) { viewModel.toggleTorch() }
                ControlTile(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Camera",
                    accent = DenoCyan,
                    modifier = Modifier.weight(1f).testTag("ctrl_camera")
                ) { viewModel.controls.openCamera() }
                ControlTile(
                    icon = Icons.Rounded.Map,
                    label = "Maps",
                    accent = DenoElectricBlue,
                    modifier = Modifier.weight(1f).testTag("ctrl_maps")
                ) { viewModel.controls.openMaps() }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ControlTile(
                    icon = Icons.Rounded.Wifi,
                    label = "Wi-Fi",
                    accent = DenoCyan,
                    modifier = Modifier.weight(1f).testTag("ctrl_wifi")
                ) { viewModel.controls.openWifiSettings() }
                ControlTile(
                    icon = Icons.Rounded.Bluetooth,
                    label = "Bluetooth",
                    accent = DenoElectricBlue,
                    modifier = Modifier.weight(1f).testTag("ctrl_bluetooth")
                ) { viewModel.controls.openBluetoothSettings() }
                ControlTile(
                    icon = Icons.Rounded.Brightness6,
                    label = "Display",
                    accent = DenoAmber,
                    modifier = Modifier.weight(1f).testTag("ctrl_brightness")
                ) { viewModel.controls.openBrightnessSettings() }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ControlTile(
                    icon = Icons.Rounded.Alarm,
                    label = "Alarm 7AM",
                    accent = DenoCyan,
                    modifier = Modifier.weight(1f).testTag("ctrl_alarm")
                ) { viewModel.controls.openAlarm(7, 0, "DENO Morning Alarm") }
                ControlTile(
                    icon = Icons.Rounded.PlayArrow,
                    label = "Play/Pause",
                    accent = DenoEmerald,
                    modifier = Modifier.weight(1f).testTag("ctrl_media")
                ) { viewModel.controls.toggleMediaPlayPause() }
                ControlTile(
                    icon = Icons.Rounded.Call,
                    label = "Dialer",
                    accent = DenoCyan,
                    modifier = Modifier.weight(1f).testTag("ctrl_dialer")
                ) { viewModel.controls.dialNumber("") }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ControlTile(
                    icon = Icons.Rounded.Message,
                    label = "SMS Draft",
                    accent = DenoCyan,
                    modifier = Modifier.weight(1f)
                ) {
                    viewModel.requestConfirmation(
                        PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Compose SMS",
                            description = "Open your default messaging app to draft an SMS?",
                            actionLabel = "Open SMS"
                        ) { viewModel.controls.composeSms("", "") }
                    )
                }
                ControlTile(
                    icon = Icons.Rounded.Message,
                    label = "WhatsApp",
                    accent = DenoEmerald,
                    modifier = Modifier.weight(1f)
                ) {
                    viewModel.requestConfirmation(
                        PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Compose WhatsApp",
                            description = "Open WhatsApp to send a message?",
                            actionLabel = "Open WhatsApp"
                        ) { viewModel.controls.composeWhatsApp("", "") }
                    )
                }
                ControlTile(
                    icon = Icons.Rounded.BatteryChargingFull,
                    label = "${diagnostics.batteryPercent}%",
                    accent = if (diagnostics.isCharging) DenoEmerald else DenoAmber,
                    modifier = Modifier.weight(1f)
                ) { viewModel.refreshDiagnostics() }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("MEDIA VOLUME ($volume%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = volume.toFloat(),
                onValueChange = { viewModel.setMediaVolume(it.toInt()) },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(thumbColor = DenoCyan, activeTrackColor = DenoCyan)
            )
        }

        // --- Laptop Control Center ---
        DenoGlassCard(
            modifier = Modifier.widthIn(max = 680.dp),
            borderColor = if (telemetry.connected) DenoEmerald.copy(alpha = 0.55f) else DenoSurfaceBorder
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DenoSectionHeader(
                    title = "WINDOWS LAPTOP CONTROL",
                    subtitle = telemetry.statusMessage
                )
                DenoStatusPill(
                    text = if (telemetry.connected) "ONLINE" else "OFFLINE",
                    dotColor = if (telemetry.connected) DenoEmerald else DenoAmber
                )
            }

            if (telemetry.connected) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatBadge("CPU", "${telemetry.cpuPercent}%")
                    StatBadge("RAM", "${telemetry.ramPercent}%")
                    StatBadge("DISK", "${telemetry.diskPercent}%")
                    telemetry.batteryPercent?.let { StatBadge("BAT", "$it%") }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlTile(Icons.Rounded.Computer, "Chrome", DenoCyan, Modifier.weight(1f)) {
                    viewModel.sendLaptopCommand("open_chrome")
                }
                ControlTile(Icons.Rounded.Computer, "VS Code", DenoElectricBlue, Modifier.weight(1f)) {
                    viewModel.sendLaptopCommand("open_vscode")
                }
                ControlTile(Icons.Rounded.Screenshot, "Shot", DenoCyan, Modifier.weight(1f)) {
                    viewModel.sendLaptopCommand("screenshot")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlTile(Icons.Rounded.Lock, "Lock", DenoAmber, Modifier.weight(1f)) {
                    viewModel.sendLaptopCommand("lock", destructive = false)
                }
                ControlTile(Icons.Rounded.RestartAlt, "Restart", DenoAmber, Modifier.weight(1f)) {
                    viewModel.sendLaptopCommand("restart", destructive = true)
                }
                ControlTile(Icons.Rounded.PowerSettingsNew, "Shutdown", DenoCrimson, Modifier.weight(1f)) {
                    viewModel.sendLaptopCommand("shutdown", destructive = true)
                }
            }
        }

        // --- Connected Devices & Pairing Form ---
        DenoGlassCard(modifier = Modifier.widthIn(max = 680.dp)) {
            DenoSectionHeader("CONNECTED DEVICES", "Pair with desktop/deno_companion.py on Windows 10/11")
            Spacer(modifier = Modifier.height(10.dp))

            if (devices.isEmpty()) {
                DenoEmptyState(
                    icon = Icons.Rounded.Computer,
                    title = "No paired laptop yet",
                    message = "Run desktop/deno_companion.py on your Windows PC, then enter its LAN IP, port 8765, and printed pairing token below."
                )
            } else {
                devices.forEach { device ->
                    PairedDeviceRow(
                        device = device,
                        onConnect = { viewModel.connectDevice(device) },
                        onWake = {
                            if (device.macAddress.isNotBlank()) viewModel.wakeLaptop(device.macAddress)
                        },
                        onRevoke = { viewModel.deleteDevice(device) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = pcName,
                onValueChange = { pcName = it },
                label = { Text("Device Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pair_device_name")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pcHost,
                    onValueChange = { pcHost = it },
                    label = { Text("LAN IP or Host") },
                    placeholder = { Text("192.168.1.42") },
                    singleLine = true,
                    modifier = Modifier.weight(2f).testTag("pair_device_host")
                )
                OutlinedTextField(
                    value = pcPort,
                    onValueChange = { pcPort = it.filter(Char::isDigit) },
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = pcToken,
                onValueChange = { pcToken = it },
                label = { Text("Pairing Token (stored locally only)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pair_device_token")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = pcMac,
                onValueChange = { pcMac = it },
                label = { Text("Optional MAC for Wake-on-LAN") },
                placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Use TLS (wss:// for remote proxy)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = useTls, onCheckedChange = { useTls = it })
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    val port = pcPort.toIntOrNull() ?: 8765
                    viewModel.saveAndConnectDevice(pcName, pcHost, port, pcMac, pcToken, useTls)
                },
                enabled = pcHost.isNotBlank() && pcName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pair_connect_button")
            ) {
                Text("Save & Connect Companion")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ControlTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = DenoCyan)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PairedDeviceRow(
    device: PairedDevice,
    onConnect: () -> Unit,
    onWake: () -> Unit,
    onRevoke: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DenoSurface,
        border = BorderStroke(1.dp, DenoSurfaceBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(device.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${if (device.useTls) "wss" else "ws"}://${device.hostAddress}:${device.port}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onConnect) { Text("Connect") }
                if (device.macAddress.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(onClick = onWake) { Text("Wake") }
                }
                IconButton(onClick = onRevoke) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Revoke device", tint = DenoCrimson)
                }
            }
        }
    }
}
