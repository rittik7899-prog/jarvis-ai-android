package com.jarvisai.assistant.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.theme.JarvisTheme

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val ext = JarvisTheme.extendedColors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.safeDrawingPadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            JarvisTopBar(
                title = "Privacy & Security",
                subtitle = "Local-first BYOK data policy",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PolicySection(
                    title = "1. Bring-Your-Own-Key (BYOK) Billing",
                    body = "You supply your own API keys for OpenAI, Google Gemini, Anthropic Claude, or a custom OpenAI-compatible server. Prompts and attachments are sent directly to the endpoint you choose and billed solely by that provider under their privacy terms.",
                    accent = ext.cyan
                )
                PolicySection(
                    title = "2. Local Key Encryption",
                    body = "API keys are encrypted on-device with AES-256-GCM backed by Android Keystore in a dedicated DataStore excluded from Android Auto Backup and device transfer rules. Keys are never written to Logcat or plain-text JSON exports.",
                    accent = ext.green
                )
                PolicySection(
                    title = "3. Opt-In Memory & Local Storage",
                    body = "Conversation history, personality profiles, reminders, and optional AI Memory entries remain stored locally on your device. Memory is strictly opt-in, editable, and clearable at any time. Never store passwords or financial credentials in Memory.",
                    accent = ext.cyan
                )
                PolicySection(
                    title = "4. Permissions & Hardware Identifiers",
                    body = "Runtime permissions such as Microphone (for Voice Assistant) and Notifications (for Reminders) are requested just-in-time. This app never requests QUERY_ALL_PACKAGES and never collects IMEI, serial numbers, or restricted hardware identifiers.",
                    accent = ext.green
                )
                PolicySection(
                    title = "5. Voice Processing",
                    body = "Voice input uses Android SpeechRecognizer and voice output uses Android TextToSpeech. No always-on background hotword listener runs without explicit user action.",
                    accent = ext.cyan
                )
                PolicySection(
                    title = "6. Terms & Responsibility",
                    body = "AI-generated outputs may contain inaccuracies. Verify critical medical, legal, financial, or technical information before acting on it. By configuring an external API key, you agree to comply with your chosen provider's acceptable use policies.",
                    accent = ext.warning
                )
            }
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color
) {
    JarvisCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
