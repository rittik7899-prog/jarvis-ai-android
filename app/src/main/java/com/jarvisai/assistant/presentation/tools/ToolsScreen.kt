package com.jarvisai.assistant.presentation.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme

@Composable
fun ToolsScreen(
    viewModel: ToolsViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = JarvisTheme.extendedColors
    val clipboard = LocalClipboardManager.current
    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshProvider()
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadPdf(uri)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.loadImage(uri)
    }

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
                title = "AI Tools Hub",
                subtitle = uiState.activeProvider?.let { "${it.name} • ${it.modelId}" }
                    ?: "Configure a provider in Providers to run tools",
                onBack = onBack,
                actions = {
                    if (uiState.activeProvider == null) {
                        IconButton(onClick = onOpenProviders) {
                            Icon(Icons.Rounded.Key, contentDescription = "Providers", tint = ext.cyan)
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiToolKind.entries.forEach { tool ->
                        FilterChip(
                            selected = uiState.selectedTool == tool,
                            onClick = { viewModel.selectTool(tool) },
                            label = { Text(tool.title, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                JarvisCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ext.cyan.copy(alpha = 0.35f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.cyan)
                        Column {
                            Text(uiState.selectedTool.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                uiState.selectedTool.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    when (uiState.selectedTool) {
                        AiToolKind.WEB -> {
                            StatusPill(
                                label = "FETCHES LIVE URL OR WEB SUMMARY",
                                dotColor = ext.green
                            )
                        }

                        AiToolKind.PDF -> {
                            OutlinedButton(
                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    uiState.pdfFileName?.let {
                                        "$it (${uiState.pdfPageCount} pages)"
                                    } ?: "Select PDF File"
                                )
                            }
                            if (uiState.pdfExtractedText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                StatusPill(
                                    label = "EXTRACTED ${uiState.pdfExtractedText.length} CHARS",
                                    dotColor = ext.green
                                )
                            }
                        }

                        AiToolKind.IMAGE -> {
                            val visionOk = uiState.activeProvider?.supportsVision == true
                            if (uiState.activeProvider != null && !visionOk) {
                                StatusPill(
                                    label = "ACTIVE MODEL MAY NOT SUPPORT VISION",
                                    dotColor = ext.warning
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            OutlinedButton(
                                onClick = { imagePicker.launch("image/*") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(uiState.imageFileName ?: "Select Image")
                            }
                            if (uiState.imageBase64 != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                StatusPill(label = "IMAGE ENCODED & READY", dotColor = ext.green)
                            }
                        }

                        AiToolKind.TRANSLATE -> {
                            val targets = listOf("Bengali (বাংলা)", "English", "Hindi (हिन्दी)", "Arabic", "Spanish")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                targets.forEach { lang ->
                                    FilterChip(
                                        selected = uiState.targetLanguage == lang,
                                        onClick = { viewModel.setTargetLanguage(lang) },
                                        label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        AiToolKind.WRITING -> {
                            val modes = listOf("Polish & Improve", "Professional Email", "Short Summary", "Expand Draft")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                modes.forEach { mode ->
                                    FilterChip(
                                        selected = uiState.writingMode == mode,
                                        onClick = { viewModel.setWritingMode(mode) },
                                        label = { Text(mode, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        AiToolKind.CODING -> {
                            val langs = listOf("Kotlin", "Python", "JavaScript/TS", "Java", "SQL", "Bash")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                langs.forEach { lang ->
                                    FilterChip(
                                        selected = uiState.codingLanguage == lang,
                                        onClick = { viewModel.setCodingLanguage(lang) },
                                        label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        AiToolKind.STUDY -> {
                            val modes = listOf("Explain Simply", "5 Practice Quiz Questions", "Flashcards", "Exam Notes")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                modes.forEach { mode ->
                                    FilterChip(
                                        selected = uiState.studyMode == mode,
                                        onClick = { viewModel.setStudyMode(mode) },
                                        label = { Text(mode, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = {
                            Text(
                                when (uiState.selectedTool) {
                                    AiToolKind.WEB -> "Paste https://... URL or topic to research"
                                    AiToolKind.PDF -> "Question or leave blank to summarize"
                                    AiToolKind.IMAGE -> "What should AI inspect in this image?"
                                    AiToolKind.TRANSLATE -> "Enter text to translate"
                                    AiToolKind.WRITING -> "Enter topic or draft"
                                    AiToolKind.CODING -> "Describe task or paste code"
                                    AiToolKind.STUDY -> "Enter topic or notes"
                                }
                            )
                        },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (uiState.isRunning) {
                        Button(
                            onClick = viewModel::stop,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop")
                        }
                    } else {
                        Button(
                            onClick = { viewModel.runTool(inputText) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.cyan,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run ${uiState.selectedTool.title}")
                        }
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

                if (uiState.outputText.isNotBlank()) {
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ext.green.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Result", style = MaterialTheme.typography.titleSmall, color = ext.green)
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(uiState.outputText)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy result", modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.outputText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
