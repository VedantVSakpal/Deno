package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AssistantOrbState
import com.example.data.model.DenoLanguage
import com.example.ui.components.DenoEnergyCore
import com.example.ui.components.DenoGlassCard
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

@Composable
fun VoiceAssistantScreen(viewModel: DenoViewModel) {
    val context = LocalContext.current
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialText by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val lastReply by viewModel.lastAssistantReply.collectAsStateWithLifecycle()
    val lastLatency by viewModel.lastLatencyMs.collectAsStateWithLifecycle()
    val plannedSteps by viewModel.plannedSteps.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val micMuted by viewModel.micMuted.collectAsStateWithLifecycle()
    val wakeWordActive by viewModel.wakeWordActive.collectAsStateWithLifecycle()
    val laptopTelemetry by viewModel.laptopTelemetry.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.RECORD_AUDIO] == true) {
            viewModel.startVoiceListening()
        }
    }

    val startListeningWithPermission = {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startVoiceListening()
        } else {
            val perms = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
    }

    val stateColor = when (orbState) {
        AssistantOrbState.ERROR -> DenoCrimson
        AssistantOrbState.COMPLETED -> DenoEmerald
        AssistantOrbState.SLEEPING -> DenoAmber
        AssistantOrbState.LISTENING, AssistantOrbState.WAKE_UP -> DenoCyan
        AssistantOrbState.THINKING, AssistantOrbState.EXECUTING -> DenoElectricBlue
        else -> DenoCyan
    }

    val lang = DenoLanguage.fromRaw(profile?.preferredLanguage)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DENO",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Your Intelligence. Your Command.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DenoStatusPill(
                    text = lang.displayName.uppercase(),
                    dotColor = DenoCyan
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { viewModel.setMicPrivacyMuted(!micMuted) },
                    modifier = Modifier.testTag("mic_privacy_toggle")
                ) {
                    Icon(
                        imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (micMuted) "Unmute microphone privacy" else "Mute microphone privacy",
                        tint = if (micMuted) DenoCrimson else DenoCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live telemetry strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DenoStatusPill(text = orbState.label, dotColor = stateColor)
            DenoStatusPill(
                text = if (laptopTelemetry.connected) "PC ONLINE" else "PC OFFLINE",
                dotColor = if (laptopTelemetry.connected) DenoEmerald else DenoAmber
            )
            lastLatency?.let { ms ->
                DenoStatusPill(text = "${ms}ms", dotColor = DenoElectricBlue)
            }
            if (wakeWordActive) {
                DenoStatusPill(text = "STANDBY ON", dotColor = DenoEmerald)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Hero Energy Core (tap to speak / interrupt)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clickable {
                    if (isListening || isSpeaking || orbState == AssistantOrbState.THINKING) {
                        viewModel.stopVoiceOrInterrupt()
                    } else {
                        startListeningWithPermission()
                    }
                }
                .testTag("deno_core_trigger")
        ) {
            DenoEnergyCore(
                state = if (micMuted) AssistantOrbState.SLEEPING else orbState,
                audioLevel = audioLevel,
                coreSize = 276.dp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Primary Voice Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.setWakeWordServiceEnabled(!wakeWordActive) },
                modifier = Modifier.testTag("standby_service_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Toggle foreground voice standby service",
                    tint = if (wakeWordActive) DenoEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            FilledIconButton(
                onClick = {
                    if (isListening || isSpeaking || orbState == AssistantOrbState.THINKING) {
                        viewModel.stopVoiceOrInterrupt()
                    } else {
                        startListeningWithPermission()
                    }
                },
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isListening || isSpeaking) DenoCrimson else DenoCyan,
                    contentColor = DenoObsidian
                ),
                modifier = Modifier
                    .size(72.dp)
                    .testTag("primary_mic_button")
            ) {
                Icon(
                    imageVector = if (isListening || isSpeaking || orbState == AssistantOrbState.THINKING) {
                        Icons.Rounded.Stop
                    } else if (micMuted) {
                        Icons.Rounded.MicOff
                    } else {
                        Icons.Rounded.Mic
                    },
                    contentDescription = if (isListening || isSpeaking) "Stop or interrupt DENO" else "Speak to DENO",
                    modifier = Modifier.size(32.dp)
                )
            }

            IconButton(
                onClick = {
                    if (isSpeaking) viewModel.stopVoiceOrInterrupt()
                    else viewModel.speakText(streamingReply.ifBlank { lastReply })
                },
                modifier = Modifier.testTag("speak_toggle_button")
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isSpeaking) "Stop speaking" else "Read last reply aloud",
                    tint = DenoCyan,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                micMuted -> "Microphone muted for privacy"
                isListening -> "Listening… tap core or stop to interrupt"
                isSpeaking -> "Speaking… tap to barge in"
                orbState == AssistantOrbState.THINKING -> "Processing command…"
                else -> "Tap the core and say \"Hello Deno\""
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Live transcript / response readout
        DenoGlassCard(modifier = Modifier.widthIn(max = 600.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = DenoCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (partialText.isNotBlank()) "LIVE TRANSCRIPT" else "DENO RESPONSE",
                    style = MaterialTheme.typography.labelMedium,
                    color = DenoCyan
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    partialText.isNotBlank() -> partialText
                    streamingReply.isNotBlank() -> streamingReply
                    else -> lastReply
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Real-time Task Execution Plan Steps
        AnimatedVisibility(visible = plannedSteps.isNotEmpty()) {
            Column(modifier = Modifier.widthIn(max = 600.dp)) {
                Spacer(modifier = Modifier.height(12.dp))
                DenoGlassCard(borderColor = DenoElectricBlue.copy(alpha = 0.5f)) {
                    Text(
                        text = "EXECUTION PLAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = DenoElectricBlue
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    plannedSteps.forEach { step ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (step.status == "DONE") DenoEmerald else DenoElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${step.stepOrder}. ${step.argumentsSummary}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick command chips (real offline + AI commands)
        val quickCommands = listOf(
            "What time is it?",
            "Battery status",
            "Flashlight on",
            "Calculate 128 * 6",
            "Set timer for 5 minutes",
            "Draft a leave email"
        )
        Text(
            text = "QUICK COMMANDS",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickCommands.forEach { cmd ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = DenoSurface,
                    border = BorderStroke(1.dp, DenoSurfaceBorder),
                    modifier = Modifier
                        .clickable { viewModel.handleUserInput(cmd, spokenSource = false) }
                        .testTag("quick_cmd_${cmd.lowercase().replace(" ", "_").take(14)}")
                ) {
                    Text(
                        text = cmd,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}
