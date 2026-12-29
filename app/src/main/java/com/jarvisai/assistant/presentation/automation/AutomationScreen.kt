package com.jarvisai.assistant.presentation.automation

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.data.repository.RoutineStep
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutomationScreen(
    viewModel: AutomationViewModel,
    onBack: () -> Unit
) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val ext = JarvisTheme.extendedColors

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddReminder by remember { mutableStateOf(false) }
    var showAddRoutine by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.safeDrawingPadding(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showAddReminder = true else showAddRoutine = true
                },
                containerColor = ext.cyan,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            JarvisTopBar(
                title = "Automation & Reminders",
                subtitle = "AlarmManager alerts & multi-step routines",
                onBack = onBack
            )

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Reminders (${reminders.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Routines (${routines.size})") })
            }

            if (statusMessage != null) {
                JarvisCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    borderColor = ext.green.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearStatus) { Text("OK") }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    if (reminders.isEmpty()) {
                        item {
                            JarvisCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = ext.cyan)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        "No reminders scheduled. Tap + to create one or say \"Remind me in 10 minutes...\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(reminders, key = { it.id }) { reminder ->
                        val triggerStr = remember(reminder.triggerAtEpochMs) {
                            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                                .format(Date(reminder.triggerAtEpochMs))
                        }
                        JarvisCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reminder.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        reminder.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (reminder.repeatIntervalMinutes > 0L) {
                                            "Next: $triggerStr • Repeats every ${reminder.repeatIntervalMinutes}m"
                                        } else {
                                            "Scheduled: $triggerStr"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.cyan
                                    )
                                }
                                Switch(
                                    checked = reminder.isEnabled,
                                    onCheckedChange = { viewModel.toggleReminder(reminder, it) }
                                )
                                IconButton(onClick = { viewModel.deleteReminder(reminder.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                } else {
                    items(routines, key = { it.id }) { routine ->
                        JarvisCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(routine.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        routine.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(label = "READY", dotColor = ext.green)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(onClick = { viewModel.runRoutine(routine) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Run Now")
                                }
                                IconButton(onClick = { viewModel.deleteRoutine(routine.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showAddReminder) {
        AddReminderDialog(
            onDismiss = { showAddReminder = false },
            onSave = { title, message, delayMin, repeatMin ->
                viewModel.addReminder(title, message, delayMin, repeatMin)
                showAddReminder = false
            }
        )
    }

    if (showAddRoutine) {
        AddRoutineDialog(
            onDismiss = { showAddRoutine = false },
            onSave = { name, desc, steps ->
                viewModel.createRoutine(name, desc, steps)
                showAddRoutine = false
            }
        )
    }
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableStateOf("5") }
    var repeatMinutes by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = delayMinutes,
                    onValueChange = { delayMinutes = it.filter { c -> c.isDigit() } },
                    label = { Text("Trigger in (minutes)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = repeatMinutes,
                    onValueChange = { repeatMinutes = it.filter { c -> c.isDigit() } },
                    label = { Text("Repeat interval (minutes, 0 = once)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    title,
                    message,
                    delayMinutes.toLongOrNull()?.coerceAtLeast(1L) ?: 5L,
                    repeatMinutes.toLongOrNull() ?: 0L
                )
            }) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddRoutineDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, List<RoutineStep>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var appToOpen by remember { mutableStateOf("") }
    var includeTorch by remember { mutableStateOf(true) }
    var includeNotify by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Turn on Flashlight")
                    FilterChip(
                        selected = includeTorch,
                        onClick = { includeTorch = !includeTorch },
                        label = { Text(if (includeTorch) "Yes" else "No") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Post Notification")
                    FilterChip(
                        selected = includeNotify,
                        onClick = { includeNotify = !includeNotify },
                        label = { Text(if (includeNotify) "Yes" else "No") }
                    )
                }
                OutlinedTextField(
                    value = appToOpen,
                    onValueChange = { appToOpen = it },
                    label = { Text("Optional: App name to open") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val steps = buildList {
                    if (includeTorch) add(RoutineStep("TORCH_ON"))
                    if (appToOpen.isNotBlank()) add(RoutineStep("OPEN_APP", appToOpen.trim()))
                    if (includeNotify) add(RoutineStep("NOTIFY", "Routine \"$name\" executed"))
                }
                onSave(name, "Custom routine (${steps.size} step(s))", steps)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
