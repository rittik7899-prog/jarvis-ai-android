package com.jarvisai.assistant.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvisai.assistant.R
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.presentation.components.AICoreVisualizer
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.QuickActionCard
import com.jarvisai.assistant.presentation.components.SectionHeader
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    torchEnabled: Boolean,
    onToggleTorch: () -> Unit,
    onCycleCoreState: () -> Unit,
    onSelectCoreState: (AICoreState) -> Unit,
    onResetCoreState: () -> Unit,
    onOpenChat: () -> Unit,
    onSendQuickPrompt: (String) -> Unit,
    onOpenRecentChat: (String) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenPersonality: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenDeviceUtilities: () -> Unit,
    onOpenAutomation: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = JarvisTheme.extendedColors
    val isOnline = uiState.deviceStatus.isOnline
    var quickPrompt by remember { mutableStateOf("") }
    val statusColor = when (uiState.coreState) {
        AICoreState.IDLE -> ext.cyan
        AICoreState.LISTENING -> ext.green
        AICoreState.THINKING -> ext.cyan
        AICoreState.SPEAKING -> ext.green
        AICoreState.ERROR -> MaterialTheme.colorScheme.error
        AICoreState.OFFLINE -> ext.offline
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.safeDrawingPadding()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Header Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                label = if (isOnline) {
                                    uiState.deviceStatus.connectionLabel.uppercase()
                                } else {
                                    "OFFLINE"
                                },
                                dotColor = if (isOnline) ext.green else ext.offline
                            )
                            Text(
                                text = uiState.preferredLanguageTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenNotifications) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onOpenHistory) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = stringResource(R.string.cd_open_history),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_open_settings),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            // 2. Hero AI Core HUD Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        statusColor.copy(alpha = if (ext.isDark) 0.08f else 0.05f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(vertical = 18.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "CORE • ${uiState.coreState.statusLabel}",
                                dotColor = statusColor
                            )
                            if (uiState.isPreviewingCoreState) {
                                TextButton(
                                    onClick = onResetCoreState,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reset to live status",
                                        tint = ext.cyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Live",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.cyan
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.dashboard_welcome).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        AICoreVisualizer(
                            state = uiState.coreState,
                            size = 200.dp,
                            onClick = onCycleCoreState
                        )

                        Text(
                            text = "Tap AI Core or pick a state below to preview animations",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AICoreState.entries.forEach { state ->
                                val selected = uiState.coreState == state
                                val chipAccent = when (state) {
                                    AICoreState.ERROR -> MaterialTheme.colorScheme.error
                                    AICoreState.OFFLINE -> ext.offline
                                    AICoreState.LISTENING, AICoreState.SPEAKING -> ext.green
                                    else -> ext.cyan
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectCoreState(state) },
                                    label = {
                                        Text(
                                            text = state.displayName,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = chipAccent.copy(alpha = 0.18f),
                                        selectedLabelColor = chipAccent
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        selectedBorderColor = chipAccent.copy(alpha = 0.6f),
                                        borderColor = MaterialTheme.colorScheme.outline
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 3. Instant Command / AI Bar
            item {
                JarvisCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ext.cyan.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onOpenVoice) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice command",
                                tint = ext.green
                            )
                        }
                        OutlinedTextField(
                            value = quickPrompt,
                            onValueChange = { quickPrompt = it },
                            placeholder = { Text("Ask AI, open app, weather...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        IconButton(
                            onClick = {
                                val text = quickPrompt.trim()
                                if (text.isNotEmpty()) {
                                    quickPrompt = ""
                                    onSendQuickPrompt(text)
                                }
                            },
                            enabled = quickPrompt.isNotBlank()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (quickPrompt.isNotBlank()) ext.cyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. Active Provider / Model Status Card
            item {
                val hasProvider = !uiState.activeProviderName.isNullOrBlank()
                JarvisCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (hasProvider) ext.green.copy(alpha = 0.35f) else ext.cyan.copy(alpha = 0.35f),
                    onClick = onOpenProviders
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        (if (hasProvider) ext.green else ext.cyan).copy(alpha = 0.14f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = "AI Provider",
                                    tint = if (hasProvider) ext.green else ext.cyan
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = uiState.activeProviderName
                                        ?: stringResource(R.string.dashboard_no_provider),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = uiState.activeModelId
                                        ?: stringResource(R.string.dashboard_setup_byok),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Manage providers",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Device Status Telemetry Strip
            item {
                val status = uiState.deviceStatus
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        modifier = Modifier.weight(1f),
                        icon = if (status.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        value = "${status.batteryPercent}%",
                        label = if (status.isCharging) "Charging" else "Battery",
                        accent = if (status.batteryPercent <= 15 && !status.isCharging) {
                            MaterialTheme.colorScheme.error
                        } else {
                            ext.green
                        }
                    )
                    TelemetryTile(
                        modifier = Modifier.weight(1f),
                        icon = if (status.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        value = status.formattedTime,
                        label = status.formattedDate.ifBlank { status.connectionLabel },
                        accent = if (status.isOnline) ext.cyan else ext.offline
                    )
                    TelemetryTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.PhoneAndroid,
                        value = status.deviceModel.ifBlank { "Android" },
                        label = status.connectionLabel,
                        accent = ext.cyan
                    )
                }
            }

            // 5. Primary Quick Actions (Voice / Chat / AI Tools)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.dashboard_quick_actions))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = "Voice",
                            subtitle = "EN • BN • HI",
                            icon = Icons.Rounded.GraphicEq,
                            accent = ext.green,
                            onClick = onOpenVoice,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "AI Chat",
                            subtitle = "Streaming",
                            icon = Icons.Rounded.ChatBubbleOutline,
                            accent = ext.cyan,
                            onClick = onOpenChat,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "AI Tools",
                            subtitle = "7 Assistants",
                            icon = Icons.Rounded.AutoAwesome,
                            accent = ext.cyan,
                            onClick = onOpenTools,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 6. Quick Commands Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.dashboard_quick_commands))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickCommandChip(
                            icon = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            label = if (torchEnabled) "Torch: ON" else "Torch: OFF",
                            onClick = onToggleTorch
                        )
                        QuickCommandChip(
                            icon = Icons.Rounded.Translate,
                            label = "Translate EN/BN/HI",
                            onClick = onOpenTools
                        )
                        QuickCommandChip(
                            icon = Icons.Rounded.Summarize,
                            label = "Analyze PDF",
                            onClick = onOpenTools
                        )
                        QuickCommandChip(
                            icon = Icons.Rounded.Code,
                            label = "Code Helper",
                            onClick = onOpenTools
                        )
                        QuickCommandChip(
                            icon = Icons.Rounded.Alarm,
                            label = "Set Reminder",
                            onClick = onOpenAutomation
                        )
                    }
                }
            }

            // 7. System Modules Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.dashboard_modules))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModuleRowTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Psychology,
                            title = "Personality",
                            subtitle = "Presets & Custom",
                            onClick = onOpenPersonality
                        )
                        ModuleRowTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Memory,
                            title = "AI Memory",
                            subtitle = "Opt-in & Editable",
                            onClick = onOpenMemory
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModuleRowTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Build,
                            title = "Device Utilities",
                            subtitle = "Torch, Audio & Info",
                            onClick = onOpenDeviceUtilities
                        )
                        ModuleRowTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Alarm,
                            title = "Automation",
                            subtitle = "Routines & Alarms",
                            onClick = onOpenAutomation
                        )
                    }
                }
            }

            // 8. Recent Conversations (Real Empty State - zero fake data)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.dashboard_recent_chats),
                        trailing = {
                            TextButton(
                                onClick = onOpenHistory,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "View All",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.cyan
                                )
                            }
                        }
                    )

                    if (uiState.recentChats.isEmpty()) {
                        JarvisCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onOpenChat
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = stringResource(R.string.dashboard_no_chats_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.dashboard_no_chats_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        uiState.recentChats.forEach { chat ->
                            JarvisCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onOpenRecentChat(chat.id) }
                            ) {
                                Text(
                                    text = chat.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = chat.lastMessagePreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, JarvisTheme.extendedColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickCommandChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val ext = JarvisTheme.extendedColors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cyan.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.cyan,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModuleRowTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = JarvisTheme.extendedColors
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(ext.cyan.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = ext.cyan,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
