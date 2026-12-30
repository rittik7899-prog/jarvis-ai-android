package com.jarvisai.assistant.presentation.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.presentation.components.AICoreVisualizer
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme
import com.jarvisai.assistant.util.Constants

private val VoiceLanguages = listOf(
    Constants.LANG_EN_US to "EN-US",
    Constants.LANG_EN_IN to "EN-IN",
    Constants.LANG_BN_BD to "বাংলা BD",
    Constants.LANG_BN_IN to "বাংলা IN",
    Constants.LANG_HI_IN to "हिन्दी IN"
)

@Composable
fun VoiceScreen(
    viewModel: VoiceViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = JarvisTheme.extendedColors
    val context = LocalContext.current
    var commandInput by remember { mutableStateOf("") }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.startListening()
        }
    }

    val speechPopupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.processSpokenQuery(spoken)
            }
        }
    }

    fun launchSystemVoicePopup() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, uiState.selectedLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS")
        }
        runCatching { speechPopupLauncher.launch(intent) }
    }

    LaunchedEffect(uiState.shouldLaunchSystemSpeechFallback) {
        if (uiState.shouldLaunchSystemSpeechFallback) {
            viewModel.consumeSystemSpeechFallback()
            launchSystemVoicePopup()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshProviderStatus()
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
                title = "Voice Assistant",
                subtitle = uiState.activeProviderLabel,
                onBack = onBack,
                actions = {
                    if (!uiState.hasActiveProvider) {
                        IconButton(onClick = onOpenProviders) {
                            Icon(Icons.Rounded.Key, contentDescription = "Providers", tint = ext.cyan)
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Language switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceLanguages.forEach { (tag, label) ->
                        FilterChip(
                            selected = uiState.selectedLanguageTag == tag,
                            onClick = { viewModel.selectLanguage(tag) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // AI Core Visualizer
                AICoreVisualizer(
                    state = uiState.coreState,
                    size = 210.dp,
                    audioLevel = uiState.audioLevel,
                    onClick = {
                        when (uiState.coreState) {
                            AICoreState.LISTENING -> viewModel.stopListening()
                            AICoreState.SPEAKING -> viewModel.stopSpeaking()
                            else -> {
                                if (hasMicPermission) viewModel.startListening()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                )

                StatusPill(
                    label = uiState.coreState.statusLabel,
                    dotColor = when (uiState.coreState) {
                        AICoreState.LISTENING, AICoreState.SPEAKING -> ext.green
                        AICoreState.ERROR -> MaterialTheme.colorScheme.error
                        else -> ext.cyan
                    }
                )

                // Big Mic / Stop button
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (uiState.coreState == AICoreState.LISTENING) {
                                viewModel.stopListening()
                            } else if (hasMicPermission) {
                                viewModel.startListening()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.coreState == AICoreState.LISTENING) {
                                MaterialTheme.colorScheme.error
                            } else {
                                ext.green
                            },
                            contentColor = if (uiState.coreState == AICoreState.LISTENING) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSecondary
                            }
                        )
                    ) {
                        Icon(
                            imageVector = if (uiState.coreState == AICoreState.LISTENING) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.Rounded.Mic
                            },
                            contentDescription = "Speak",
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    if (uiState.coreState == AICoreState.SPEAKING) {
                        OutlinedButton(onClick = viewModel::stopSpeaking) {
                            Icon(Icons.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop TTS")
                        }
                    } else if (uiState.assistantReply.isNotBlank()) {
                        OutlinedButton(onClick = viewModel::replayLastReply) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Replay")
                        }
                    } else {
                        OutlinedButton(onClick = { launchSystemVoicePopup() }) {
                            Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Voice Popup")
                        }
                    }
                }

                // Live transcript & error & response
                if (uiState.partialTranscript.isNotBlank() || uiState.lastHeardText.isNotBlank()) {
                    JarvisCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "You said:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.cyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.partialTranscript.ifBlank { uiState.lastHeardText },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (uiState.errorMessage != null) {
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (uiState.assistantReply.isNotBlank()) {
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ext.green.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.actionNote ?: "JARVIS Response",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.green
                            )
                            IconButton(
                                onClick = viewModel::replayLastReply,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak", modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.assistantReply,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Voice Settings Card
                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Continuous listening loop", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = uiState.continuousMode,
                            onCheckedChange = viewModel::toggleContinuousMode
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Speak replies aloud (TTS)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = uiState.autoSpeak,
                            onCheckedChange = viewModel::toggleAutoSpeak
                        )
                    }
                    Text(
                        text = "Speech Speed: ${"%.1f".format(uiState.speechRate)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = uiState.speechRate,
                        onValueChange = viewModel::updateSpeechRate,
                        valueRange = 0.6f..1.8f
                    )
                    Text(
                        text = "Voice Pitch: ${"%.1f".format(uiState.speechPitch)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = uiState.speechPitch,
                        onValueChange = viewModel::updateSpeechPitch,
                        valueRange = 0.6f..1.6f
                    )
                    if (uiState.availableVoices.isNotEmpty()) {
                        Text(
                            text = "TTS Voices (${uiState.availableVoices.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.availableVoices.forEach { voice ->
                                FilterChip(
                                    selected = uiState.selectedVoiceName == voice,
                                    onClick = { viewModel.selectVoice(voice) },
                                    label = {
                                        Text(
                                            voice.substringAfterLast("-").take(14),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Quick Voice Command Hints
                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Try saying or typing:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.cyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• \"Open WhatsApp\" / \"YouTube kholo\"\n" +
                            "• \"Send WhatsApp message saying Hello\"\n" +
                            "• \"Send message to 9876543210 Hi\"\n" +
                            "• \"Turn on flashlight\" / \"Torch off\"\n" +
                            "• \"Remind me in 10 minutes to call home\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Text fallback command bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = { Text("Or type a voice command...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val txt = commandInput
                        commandInput = ""
                        viewModel.processSpokenQuery(txt)
                    },
                    enabled = commandInput.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Run command", tint = ext.cyan)
                }
            }
        }
    }
}
