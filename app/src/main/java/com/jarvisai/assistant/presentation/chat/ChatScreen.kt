package com.jarvisai.assistant.presentation.chat

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.data.local.db.entity.ChatMessageEntity
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    conversationId: String?,
    initialPrompt: String?,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenPersonality: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = JarvisTheme.extendedColors
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var showPromptDialog by remember { mutableStateOf(false) }

    LaunchedEffect(conversationId, initialPrompt) {
        viewModel.openConversation(conversationId, initialPrompt)
    }

    LaunchedEffect(uiState.messages.size, uiState.streamingText) {
        val total = uiState.messages.size + if (uiState.isStreaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.attachImage(uri)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.attachPdf(uri)
    }

    val speechActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .safeDrawingPadding()
            .imePadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            JarvisTopBar(
                title = uiState.conversationTitle,
                subtitle = uiState.activeProvider?.let { "${it.name} • ${it.modelId}" }
                    ?: "Free AI Ready",
                onBack = onBack,
                actions = {
                    IconButton(onClick = viewModel::toggleAutoSpeak) {
                        Icon(
                            imageVector = if (uiState.autoSpeakEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = "Toggle Auto-Speak",
                            tint = if (uiState.autoSpeakEnabled) ext.green else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenProviders) {
                        Icon(Icons.Rounded.Key, contentDescription = "Providers", tint = ext.cyan)
                    }
                    IconButton(onClick = onOpenVoice) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = "Voice mode", tint = ext.green)
                    }
                    if (uiState.conversationId != null) {
                        IconButton(onClick = {
                            viewModel.buildExportIntent { intent ->
                                context.startActivity(Intent.createChooser(intent, "Export Conversation"))
                            }
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Export chat")
                        }
                    }
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Rounded.History, contentDescription = "History")
                    }
                    IconButton(onClick = viewModel::startNewConversation) {
                        Icon(Icons.Rounded.Add, contentDescription = "New conversation")
                    }
                }
            )

            if (uiState.statusBanner != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(label = uiState.statusBanner.orEmpty(), dotColor = ext.cyan)
                    TextButton(onClick = viewModel::clearBanner) { Text("Hide") }
                }
            }

            // Messages area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (uiState.messages.isEmpty() && !uiState.isStreaming) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "JARVIS Neural Command & Chat",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Chat with Free AI (or your own API key), search the web, or control your phone:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val starters = listOf(
                            "Weather in Kolkata",
                            "Open YouTube",
                            "Search YouTube for lo-fi music",
                            "Send WhatsApp message saying Hello",
                            "Turn on flashlight",
                            "Remind me in 5 minutes to drink water",
                            "Explain quantum computing simply"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            starters.forEach { sample ->
                                JarvisCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { viewModel.sendMessage(sample) }
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.cyan
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.messages, key = { it.id }) { msg ->
                            ChatMessageBubble(
                                message = msg,
                                isSpeaking = uiState.speakingMessageId == msg.id,
                                onToggleSpeak = if (msg.role == "assistant") {
                                    { viewModel.toggleSpeakMessage(msg) }
                                } else null,
                                onRetry = if (msg.isError && msg == uiState.messages.lastOrNull()) {
                                    viewModel::retryLastMessage
                                } else null
                            )
                        }

                        if (uiState.isStreaming) {
                            item(key = "streaming_bubble") {
                                ChatMessageBubble(
                                    message = ChatMessageEntity(
                                        id = "streaming",
                                        conversationId = uiState.conversationId.orEmpty(),
                                        role = "assistant",
                                        content = uiState.streamingText.ifBlank { "Thinking..." },
                                        providerLabel = uiState.activeProvider?.let { "${it.name} • ${it.modelId}" },
                                        createdAtEpochMs = System.currentTimeMillis()
                                    ),
                                    isSpeaking = false,
                                    onToggleSpeak = null,
                                    onRetry = null
                                )
                            }
                        }
                    }
                }
            }

            // Attachment preview chip
            uiState.pendingAttachment?.let { att ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = att.label, dotColor = ext.green)
                    IconButton(onClick = viewModel::clearAttachment, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Quick utility chips above input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = uiState.webSearchEnabled,
                    onClick = viewModel::toggleWebSearch,
                    label = { Text("Web Search", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.green.copy(alpha = 0.16f),
                        selectedLabelColor = ext.green
                    )
                )
                AssistChip(
                    onClick = { imagePicker.launch("image/*") },
                    label = { Text("Image", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    label = { Text("PDF", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onOpenPersonality,
                    label = {
                        Text(
                            uiState.activePersonality?.name ?: "Personality",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { showPromptDialog = true },
                    label = { Text("Prompt", style = MaterialTheme.typography.labelSmall) }
                )
            }

            // Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your message or command")
                    }
                    runCatching { speechActivityLauncher.launch(intent) }
                        .onFailure { onOpenVoice() }
                }) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Dictate", tint = ext.green)
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask AI or type a command...") },
                    maxLines = 4,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp)
                )

                if (uiState.isStreaming) {
                    Button(
                        onClick = viewModel::stopGeneration,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(12.dp),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                    }
                } else {
                    Button(
                        onClick = {
                            val toSend = inputText
                            inputText = ""
                            viewModel.sendMessage(toSend)
                        },
                        enabled = inputText.isNotBlank() || uiState.pendingAttachment != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.cyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(12.dp),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }

    if (showPromptDialog) {
        var draftPrompt by remember { mutableStateOf(uiState.customSystemPromptOverride) }
        AlertDialog(
            onDismissRequest = { showPromptDialog = false },
            title = { Text("Custom System Prompt") },
            text = {
                OutlinedTextField(
                    value = draftPrompt,
                    onValueChange = { draftPrompt = it },
                    label = { Text("Leave blank to use active personality") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setSystemPromptOverride(draftPrompt)
                    showPromptDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showPromptDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    isSpeaking: Boolean,
    onToggleSpeak: (() -> Unit)?,
    onRetry: (() -> Unit)?
) {
    val ext = JarvisTheme.extendedColors
    val isUser = message.role == "user"
    val clipboard = LocalClipboardManager.current
    val timeText = remember(message.createdAtEpochMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.createdAtEpochMs))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                message.isError -> MaterialTheme.colorScheme.errorContainer
                isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                when {
                    message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    isUser -> ext.cyan.copy(alpha = 0.45f)
                    else -> ext.cardBorder
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!message.attachmentLabel.isNullOrBlank()) {
                    StatusPill(label = message.attachmentLabel, dotColor = ext.green)
                }

                FormattedMessageBody(
                    content = message.content,
                    textColor = when {
                        message.isError -> MaterialTheme.colorScheme.onErrorContainer
                        isUser -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = listOfNotNull(message.providerLabel, timeText).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onToggleSpeak != null) {
                            IconButton(onClick = onToggleSpeak, modifier = Modifier.size(26.dp)) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                    contentDescription = if (isSpeaking) "Stop audio" else "Speak reply",
                                    tint = if (isSpeaking) ext.green else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        if (onRetry != null) {
                            IconButton(onClick = onRetry, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry", modifier = Modifier.size(15.dp))
                            }
                        }
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(message.content)) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormattedMessageBody(
    content: String,
    textColor: Color
) {
    val clipboard = LocalClipboardManager.current
    val segments = remember(content) { splitCodeBlocks(content) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        segments.forEach { (isCode, segmentText) ->
            if (isCode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF060B10),
                    border = BorderStroke(1.dp, JarvisTheme.extendedColors.cyan.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisTheme.extendedColors.cyan
                            )
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(segmentText)) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text(
                            text = segmentText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color(0xFFE6EDF3)
                        )
                    }
                }
            } else {
                Text(
                    text = segmentText.replace("**", ""),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (segmentText.startsWith("#")) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = textColor
                )
            }
        }
    }
}

private fun splitCodeBlocks(raw: String): List<Pair<Boolean, String>> {
    val result = mutableListOf<Pair<Boolean, String>>()
    val regex = Regex("""```[a-zA-Z0-9_-]*\n?([\s\S]*?)```""")
    var lastIndex = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > lastIndex) {
            val prose = raw.substring(lastIndex, match.range.first).trim()
            if (prose.isNotEmpty()) result.add(false to prose)
        }
        val code = match.groupValues[1].trim()
        if (code.isNotEmpty()) result.add(true to code)
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val tail = raw.substring(lastIndex).trim()
        if (tail.isNotEmpty()) result.add(false to tail)
    }
    if (result.isEmpty()) result.add(false to raw)
    return result
}
