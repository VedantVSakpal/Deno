package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMessage
import com.example.ui.components.DenoEmptyState
import com.example.ui.components.DenoGlassCard
import com.example.ui.theme.DenoCyan
import com.example.ui.theme.DenoElectricBlue
import com.example.ui.theme.DenoObsidian
import com.example.ui.theme.DenoSurface
import com.example.ui.theme.DenoSurfaceBorder
import com.example.ui.viewmodel.DenoViewModel
import com.example.ui.viewmodel.LoadableList

@Composable
fun ChatScreen(viewModel: DenoViewModel) {
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isAnalyzingImage by viewModel.isAnalyzingImage.collectAsStateWithLifecycle()
    val visionResult by viewModel.visionResult.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val prompt = input.trim()
            input = ""
            viewModel.analyzeImageUri(uri, prompt)
        }
    }

    val messages = (messagesState as? LoadableList.Ready)?.items.orEmpty()
    LaunchedEffect(messages.size, streamingReply.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("AI CHAT & VISION", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text("Streaming Gemini + configured providers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (isAnalyzingImage) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = DenoCyan, strokeWidth = 2.dp)
            }
        }

        if (visionResult != null && messages.isEmpty()) {
            DenoGlassCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Text("VISION RESULT", style = MaterialTheme.typography.labelMedium, color = DenoCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(visionResult.orEmpty(), style = MaterialTheme.typography.bodyLarge)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messagesState is LoadableList.Loading) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = DenoCyan)
                    }
                }
            } else if (messages.isEmpty() && streamingReply.isBlank()) {
                item {
                    DenoEmptyState(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Start a conversation, Sir",
                        message = "Ask questions, run device commands, search the web, or attach an image for visual analysis."
                    )
                }
            }

            items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                ChatBubbleCard(
                    message = msg,
                    onSpeak = { viewModel.speakText(msg.content) },
                    onDelete = { if (msg.id.isNotBlank()) viewModel.deleteMessage(msg.id) },
                    onOpenSource = { url -> viewModel.controls.openUrl(url) }
                )
            }

            if (streamingReply.isNotBlank()) {
                item(key = "streaming_bubble") {
                    ChatBubbleCard(
                        message = ChatMessage(
                            role = "ASSISTANT",
                            content = streamingReply,
                            provider = "Streaming…",
                            model = "live"
                        ),
                        onSpeak = {},
                        onDelete = {},
                        onOpenSource = {}
                    )
                }
            }
        }

        // Composer bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(top = 6.dp),
            shape = RoundedCornerShape(22.dp),
            color = DenoSurface,
            border = BorderStroke(1.dp, DenoSurfaceBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Attach image for visual intelligence",
                        tint = DenoCyan
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask DENO anything…", style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DenoCyan.copy(alpha = 0f),
                        unfocusedBorderColor = DenoCyan.copy(alpha = 0f),
                        focusedContainerColor = DenoSurface,
                        unfocusedContainerColor = DenoSurface
                    ),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.width(4.dp))

                FilledIconButton(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotBlank()) {
                            input = ""
                            viewModel.handleUserInput(trimmed, spokenSource = false)
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = DenoCyan,
                        contentColor = DenoObsidian
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message"
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleCard(
    message: ChatMessage,
    onSpeak: () -> Unit,
    onDelete: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val isUser = message.role == "USER"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) DenoElectricBlue.copy(alpha = 0.24f) else DenoSurface,
            border = BorderStroke(
                1.dp,
                if (isUser) DenoElectricBlue.copy(alpha = 0.55f) else DenoSurfaceBorder
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "YOU" else "DENO · ${message.provider.take(20)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) DenoCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message.latencyMs > 0L) {
                        Text(
                            text = "${message.latencyMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = DenoCyan.copy(alpha = 0.8f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (message.sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("SOURCES", style = MaterialTheme.typography.labelSmall, color = DenoCyan)
                    message.sources.take(4).forEach { url ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSource(url) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open source link",
                                tint = DenoCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = url,
                                style = MaterialTheme.typography.labelSmall,
                                color = DenoCyan,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!isUser && message.id.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = onSpeak) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Read response aloud",
                                tint = DenoCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
