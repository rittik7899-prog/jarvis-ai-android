package com.jarvisai.assistant.presentation.utilities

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.domain.action.SystemSettingTarget
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.SectionHeader
import com.jarvisai.assistant.presentation.theme.JarvisTheme

@Composable
fun DeviceUtilitiesScreen(
    viewModel: DeviceUtilitiesViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val torchOn by viewModel.torchEnabled.collectAsStateWithLifecycle()
    val ext = JarvisTheme.extendedColors

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    val filteredApps = remember(uiState.apps, uiState.appSearch) {
        val q = uiState.appSearch.trim().lowercase()
        if (q.isEmpty()) uiState.apps
        else uiState.apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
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
                title = "Device Utilities",
                subtitle = "Torch, Audio, Brightness & App Launcher",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.feedback != null) {
                    item {
                        JarvisCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = ext.warning
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = uiState.feedback.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::clearFeedback) { Text("OK") }
                            }
                        }
                    }
                }

                // Flashlight
                item {
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (torchOn) ext.green.copy(alpha = 0.55f) else ext.cardBorder
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                    contentDescription = null,
                                    tint = if (torchOn) ext.green else ext.cyan
                                )
                                Column {
                                    Text("Flashlight", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (!uiState.hasFlashlight) "Not supported on this hardware"
                                        else if (torchOn) "Torch is ON" else "Torch is OFF",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = torchOn,
                                enabled = uiState.hasFlashlight,
                                onCheckedChange = { viewModel.toggleTorch() }
                            )
                        }
                    }
                }

                // Volume sliders
                item {
                    JarvisCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = ext.cyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Volume Controls", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        val vols = uiState.volumes
                        Text("Media (${vols.media}/${vols.mediaMax})", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = vols.media.toFloat(),
                            onValueChange = { viewModel.setMediaVolume(it.toInt()) },
                            valueRange = 0f..vols.mediaMax.toFloat()
                        )
                        Text("Ring (${vols.ring}/${vols.ringMax})", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = vols.ring.toFloat(),
                            onValueChange = { viewModel.setRingVolume(it.toInt()) },
                            valueRange = 0f..vols.ringMax.toFloat()
                        )
                        Text("Alarm (${vols.alarm}/${vols.alarmMax})", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = vols.alarm.toFloat(),
                            onValueChange = { viewModel.setAlarmVolume(it.toInt()) },
                            valueRange = 0f..vols.alarmMax.toFloat()
                        )
                    }
                }

                // Brightness
                item {
                    JarvisCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Brightness6, contentDescription = null, tint = ext.cyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Screen Brightness", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (uiState.canWriteBrightness) {
                            Slider(
                                value = uiState.brightness.toFloat(),
                                onValueChange = { viewModel.setBrightness(it.toInt()) },
                                valueRange = 10f..255f
                            )
                        } else {
                            Text(
                                text = "Grant \"Modify system settings\" permission to adjust brightness directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = viewModel::requestWriteSettings,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.cyan,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Allow Modify Settings")
                            }
                        }
                    }
                }

                // Quick System Settings
                item {
                    SectionHeader(title = "System Settings Shortcuts")
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.openSetting(SystemSettingTarget.WIFI) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Wi-Fi")
                        }
                        OutlinedButton(
                            onClick = { viewModel.openSetting(SystemSettingTarget.BLUETOOTH) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bluetooth")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.openSetting(SystemSettingTarget.NOTIFICATIONS) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Notifs")
                        }
                        OutlinedButton(
                            onClick = { viewModel.openSetting(SystemSettingTarget.GENERAL) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Settings")
                        }
                    }
                }

                // App Launcher
                item {
                    SectionHeader(title = "Installed App Launcher (${filteredApps.size})")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.appSearch,
                        onValueChange = viewModel::updateAppSearch,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text("Search installed apps...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(filteredApps, key = { it.packageName }) { app ->
                    JarvisCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.launchApp(app) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Launch", tint = ext.cyan)
                        }
                    }
                }
            }
        }
    }
}
