package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LifeOSFormatters
import com.example.data.ai.LifeOSAiService
import com.example.data.model.LifeOSConstants
import com.example.data.model.ReminderItem
import com.example.notifications.ReminderScheduler
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PriorityBadge
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.GoldAccent
import com.example.viewmodel.LifeOSViewModel

@Composable
fun RemindersScreen(
    viewModel: LifeOSViewModel,
    openCreateDialogImmediately: Boolean = false,
    onConsumedCreateTrigger: () -> Unit = {}
) {
    val context = LocalContext.current
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    var showCompleted by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(openCreateDialogImmediately) }
    var testNotice by remember { mutableStateOf<String?>(null) }

    if (openCreateDialogImmediately) {
        showCreateDialog = true
        onConsumedCreateTrigger()
    }

    val displayed = remember(reminders, showCompleted) {
        reminders.filter { it.completed == showCompleted }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reminders_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Smart Reminders", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Scheduled with native Android alarms & reboot recovery",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_reminder_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = GoldAccent)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Enable notifications so LifeOS can alert you even when the app is closed.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showCompleted,
                        onClick = { showCompleted = false },
                        label = { Text("Active (${reminders.count { !it.completed }})") }
                    )
                    FilterChip(
                        selected = showCompleted,
                        onClick = { showCompleted = true },
                        label = { Text("History (${reminders.count { it.completed }})") }
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val sent = ReminderScheduler.sendTestNotification(
                                context,
                                "LifeOS Reminder Active",
                                "Notifications are configured and working on your device."
                            )
                            testNotice = if (sent) "Test notification sent!" else "Notification permission required."
                        }
                    },
                    modifier = Modifier.testTag("test_notification_button")
                ) {
                    Text("Test Alert")
                }
            }
            if (testNotice != null) {
                Spacer(Modifier.height(4.dp))
                Text(testNotice!!, style = MaterialTheme.typography.labelMedium, color = EmeraldPositive)
            }
        }

        if (displayed.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.NotificationsActive,
                    title = if (showCompleted) "No completed reminders" else "No active reminders",
                    subtitle = "Try: Pay electricity bill on the 15th, or Exercise every morning at 6 AM.",
                    actionLabel = "Create Reminder",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(displayed, key = { it.id }) { rem ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (rem.completed) EmeraldPositive else GoldAccent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${LifeOSFormatters.formatDateTime(rem.triggerAtMillis)} • ${rem.category} • ${rem.recurrence}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (rem.notes.isNotBlank()) {
                                    Text(rem.notes, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            PriorityBadge(rem.priority)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!rem.completed) {
                                TextButton(onClick = { viewModel.snoozeReminder(rem, 15) }) {
                                    Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Snooze 15m")
                                }
                            }
                            TextButton(onClick = { viewModel.toggleReminder(rem) }) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (rem.completed) "Restore" else "Complete")
                            }
                            IconButton(onClick = { viewModel.deleteReminder(rem.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ReminderEditorDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { rem ->
                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.saveReminder(rem)
                showCreateDialog = false
            }
        )
    }
}

@Composable
fun ReminderEditorDialog(
    onDismiss: () -> Unit,
    onSave: (ReminderItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }
    var priority by remember { mutableStateOf("HIGH") }
    var recurrence by remember { mutableStateOf("NONE") }
    var delayChoice by remember { mutableIntStateOf(0) } // 0=+15m, 1=+1h, 2=Today 7PM, 3=Tomorrow 6AM, 4=+7d 9AM

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Reminder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Remind me to...*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Trigger Time", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(
                    options = listOf("In 15 min", "In 1 hour", "Today 7 PM", "Tomorrow 6 AM", "Next Week"),
                    selected = listOf("In 15 min", "In 1 hour", "Today 7 PM", "Tomorrow 6 AM", "Next Week")[delayChoice],
                    onSelected = { chosen ->
                        delayChoice = listOf("In 15 min", "In 1 hour", "Today 7 PM", "Tomorrow 6 AM", "Next Week").indexOf(chosen).coerceAtLeast(0)
                    }
                )
                Text("Repeat", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.RECURRENCES, recurrence, { recurrence = it })
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.PRIORITIES, priority, { priority = it })
                Text("Category", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.TASK_CATEGORIES, category, { category = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    val triggerAt = when (delayChoice) {
                        0 -> now + 15L * 60_000L
                        1 -> now + 60L * 60_000L
                        2 -> LifeOSAiService.computeTriggerMillis(0, 19, 0)
                        3 -> LifeOSAiService.computeTriggerMillis(1, 6, 0)
                        else -> LifeOSAiService.computeTriggerMillis(7, 9, 0)
                    }
                    onSave(
                        ReminderItem(
                            title = title.trim(),
                            notes = notes.trim(),
                            category = category,
                            priority = priority,
                            recurrence = recurrence,
                            triggerAtMillis = triggerAt
                        )
                    )
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_reminder_button")
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
