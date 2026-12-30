package com.jarvisai.assistant.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.SectionHeader
import com.jarvisai.assistant.presentation.theme.JarvisTheme
import com.jarvisai.assistant.util.Constants

private data class LanguageOption(val tag: String, val label: String)

private val SupportedLanguageOptions = listOf(
    LanguageOption(Constants.LANG_EN_US, "English (US)"),
    LanguageOption(Constants.LANG_EN_IN, "English (IN)"),
    LanguageOption(Constants.LANG_BN_BD, "বাংলা (BD)"),
    LanguageOption(Constants.LANG_BN_IN, "বাংলা (IN)"),
    LanguageOption(Constants.LANG_HI_IN, "हिन्दी (IN)")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    preferredLanguageTag: String,
    autoFallbackFreeAi: Boolean,
    hudSfxEnabled: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleAutoFallbackFreeAi: (Boolean) -> Unit,
    onToggleHudSfx: (Boolean) -> Unit,
    onOpenProviders: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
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
                title = "Settings",
                subtitle = "Appearance, language & privacy",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SectionHeader(title = "Appearance")
                JarvisCard(modifier = Modifier.fillMaxWidth()) {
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
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = ext.cyan
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "AMOLED Dark Theme",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isDarkTheme) "Pure black #000000 active" else "High-contrast Light active",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = ext.cyan.copy(alpha = 0.35f),
                                checkedThumbColor = ext.cyan
                            )
                        )
                    }
                }

                SectionHeader(title = "Preferred Assistant Language")
                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = ext.green,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Default language for voice & prompts",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SupportedLanguageOptions.forEach { option ->
                            val selected = preferredLanguageTag == option.tag
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLanguage(option.tag) },
                                label = {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.green.copy(alpha = 0.16f),
                                    selectedLabelColor = ext.green
                                )
                            )
                        }
                    }
                }

                SectionHeader(title = "Assistant Intelligence & Audio")
                JarvisCard(modifier = Modifier.fillMaxWidth()) {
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
                            Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.green)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Auto-Fallback to Free AI", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Use Free AI automatically if a keyed provider fails",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = autoFallbackFreeAi,
                            onCheckedChange = onToggleAutoFallbackFreeAi
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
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
                            Icon(imageVector = Icons.Rounded.GraphicEq, contentDescription = null, tint = ext.cyan)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("HUD Sound Effects", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Sci-fi audio cues on voice wake, send & reply",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = hudSfxEnabled,
                            onCheckedChange = onToggleHudSfx
                        )
                    }
                }

                SectionHeader(title = "System & Security")
                SettingsNavCard(
                    icon = Icons.Rounded.Key,
                    title = "AI Providers (Free + BYOK Keys)",
                    subtitle = "Built-in Free AI, Groq, Gemini, OpenAI, Claude & Custom",
                    onClick = onOpenProviders
                )
                SettingsNavCard(
                    icon = Icons.Rounded.Memory,
                    title = "AI Memory",
                    subtitle = "Opt-in personal context & export",
                    onClick = onOpenMemory
                )
                SettingsNavCard(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications & Alerts",
                    subtitle = "Channels, permissions & history",
                    onClick = onOpenNotifications
                )
                SettingsNavCard(
                    icon = Icons.Rounded.Shield,
                    title = "Privacy & Security Policy",
                    subtitle = "Keystore encryption, zero tracking & terms",
                    onClick = onOpenPrivacyPolicy
                )
                SettingsNavCard(
                    icon = Icons.Rounded.Info,
                    title = "About",
                    subtitle = "Version, architecture & branding note",
                    onClick = onOpenAbout
                )
            }
        }
    }
}

@Composable
private fun SettingsNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    JarvisCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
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
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = JarvisTheme.extendedColors.cyan
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
