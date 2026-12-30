package com.jarvisai.assistant.presentation.providers

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.repository.ProviderUiItem
import com.jarvisai.assistant.domain.model.ProviderType
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme

@Composable
fun ProvidersScreen(
    viewModel: ProvidersViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = JarvisTheme.extendedColors
    val context = LocalContext.current

    var editingItem by remember { mutableStateOf<ProviderUiItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text != null) viewModel.importConfigJson(text)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.safeDrawingPadding(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    viewModel.clearFetchedModels()
                    showEditor = true
                },
                containerColor = ext.cyan,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add provider")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            JarvisTopBar(
                title = "AI Providers (Free + BYOK)",
                subtitle = "Free AI included • Add your own API keys anytime",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Import config")
                    }
                    IconButton(onClick = {
                        viewModel.buildExportIntent { intent ->
                            context.startActivity(Intent.createChooser(intent, "Export Provider Config"))
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Export non-secret config")
                    }
                }
            )

            if (uiState.statusMessage != null) {
                JarvisCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    borderColor = if (uiState.isErrorStatus) {
                        MaterialTheme.colorScheme.error
                    } else {
                        ext.green.copy(alpha = 0.5f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = uiState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.isErrorStatus) MaterialTheme.colorScheme.error else ext.green,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::clearStatus) {
                            Text("OK")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val hasFree = uiState.providers.any {
                    ProviderType.fromNameOrDefault(it.entity.type) == ProviderType.FREE_AI
                }
                if (!hasFree) {
                    item {
                        JarvisCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = ext.green.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Built-In Free AI", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Zero API key required",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = viewModel::addBuiltInFreeAi) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restore Free AI")
                                }
                            }
                        }
                    }
                }

                item {
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ext.cyan.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = ext.cyan)
                                Column {
                                    Text("Add Custom / BYOK API Key", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Groq, Gemini, OpenAI, Claude, OpenRouter, DeepSeek or Ollama",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    editingItem = null
                                    viewModel.clearFetchedModels()
                                    showEditor = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.cyan,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Key")
                            }
                        }
                    }
                }

                items(uiState.providers, key = { it.entity.id }) { item ->
                    val p = item.entity
                    val type = ProviderType.fromNameOrDefault(p.type)
                    val isTesting = uiState.testingProviderId == p.id
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (p.isDefault) ext.green.copy(alpha = 0.55f) else ext.cardBorder
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${p.type} • ${p.modelId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.cyan
                                )
                            }
                            if (p.isDefault) {
                                StatusPill(label = "ACTIVE", dotColor = ext.green)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = p.baseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when {
                                !type.requiresApiKey -> StatusPill(label = "FREE • NO KEY", dotColor = ext.green)
                                item.hasApiKey -> StatusPill(label = "KEY ENCRYPTED", dotColor = ext.green)
                                else -> StatusPill(label = "NO KEY", dotColor = ext.warning)
                            }
                            if (p.supportsVision) {
                                StatusPill(label = "VISION", dotColor = ext.cyan)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!p.isDefault) {
                                OutlinedButton(onClick = { viewModel.setDefault(p) }) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Use")
                                }
                            }
                            OutlinedButton(
                                onClick = { viewModel.testConnection(p) },
                                enabled = !isTesting
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Test")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                editingItem = item
                                viewModel.clearFetchedModels()
                                showEditor = true
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = { viewModel.deleteProvider(p) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showEditor) {
        ProviderEditorDialog(
            existing = editingItem?.entity,
            hasExistingKey = editingItem?.hasApiKey == true,
            fetchedModels = uiState.fetchedModels,
            isFetchingModels = uiState.isFetchingModels,
            fetchModelsError = uiState.fetchModelsError,
            onFetchModels = { type, baseUrl, key ->
                viewModel.fetchModels(type, baseUrl, key, editingItem?.entity?.id)
            },
            onDismiss = { showEditor = false },
            onSave = { name, type, baseUrl, modelId, apiKey, vision, makeDefault ->
                viewModel.saveProvider(
                    existingId = editingItem?.entity?.id,
                    name = name,
                    type = type,
                    baseUrl = baseUrl,
                    modelId = modelId,
                    apiKey = apiKey,
                    supportsVision = vision,
                    makeDefault = makeDefault
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun ProviderEditorDialog(
    existing: ProviderConfigEntity?,
    hasExistingKey: Boolean,
    fetchedModels: List<String>,
    isFetchingModels: Boolean,
    fetchModelsError: String?,
    onFetchModels: (ProviderType, String, String?) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        type: ProviderType,
        baseUrl: String,
        modelId: String,
        apiKey: String?,
        supportsVision: Boolean,
        makeDefault: Boolean
    ) -> Unit
) {
    val initialType = if (existing != null) {
        ProviderType.fromNameOrDefault(existing.type)
    } else {
        ProviderType.GROQ
    }
    var selectedType by remember { mutableStateOf(initialType) }
    var name by remember { mutableStateOf(existing?.name ?: initialType.displayName) }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: initialType.defaultBaseUrl) }
    var modelId by remember { mutableStateOf(existing?.modelId ?: initialType.defaultModel) }
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var supportsVision by remember {
        mutableStateOf(existing?.supportsVision ?: initialType.defaultSupportsVision)
    }
    var makeDefault by remember { mutableStateOf(existing?.isDefault ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add AI Provider" else "Edit AI Provider") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Preset", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProviderType.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedType == preset,
                            onClick = {
                                selectedType = preset
                                if (existing == null) {
                                    name = preset.displayName
                                    baseUrl = preset.defaultBaseUrl
                                    modelId = preset.defaultModel
                                    supportsVision = preset.defaultSupportsVision
                                }
                            },
                            label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedType.requiresApiKey || selectedType == ProviderType.CUSTOM) {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = {
                            Text(
                                if (hasExistingKey) "API Key (leave blank to keep current)"
                                else if (selectedType.requiresApiKey) "API Key"
                                else "API Key (optional for local)"
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick suggested & live fetched models
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (fetchedModels.isNotEmpty()) "Live Models (${fetchedModels.size})" else "Suggested Models",
                        style = MaterialTheme.typography.labelSmall
                    )
                    TextButton(
                        onClick = {
                            onFetchModels(
                                selectedType,
                                baseUrl,
                                apiKey.takeIf { it.isNotBlank() }
                            )
                        },
                        enabled = !isFetchingModels
                    ) {
                        if (isFetchingModels) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fetch Models", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (fetchModelsError != null) {
                    Text(
                        text = fetchModelsError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                val modelChips = if (fetchedModels.isNotEmpty()) fetchedModels else selectedType.suggestedModels
                if (modelChips.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        modelChips.take(25).forEach { id ->
                            FilterChip(
                                selected = modelId == id,
                                onClick = { modelId = id },
                                label = { Text(id, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vision / Image support", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = supportsVision, onCheckedChange = { supportsVision = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Set as active default", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = makeDefault, onCheckedChange = { makeDefault = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    name,
                    selectedType,
                    baseUrl,
                    modelId,
                    apiKey.takeIf { it.isNotBlank() },
                    supportsVision,
                    makeDefault
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
