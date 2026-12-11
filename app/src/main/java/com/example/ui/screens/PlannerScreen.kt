package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LifeOSFormatters
import com.example.data.model.CalendarEvent
import com.example.data.model.LifeOSConstants
import com.example.data.model.TaskItem
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel

@Composable
fun PlannerScreen(
    viewModel: LifeOSViewModel,
    openCreateDialogImmediately: Boolean = false,
    onConsumedCreateTrigger: () -> Unit = {}
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()

    var scopeIndex by remember { mutableIntStateOf(0) } // 0=Daily, 1=Weekly, 2=Monthly, 3=History
    val scopes = listOf("Daily", "Weekly", "Monthly", "History")
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedPriority by remember { mutableStateOf("All") }

    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showTaskDialog by remember { mutableStateOf(openCreateDialogImmediately) }
    var showEventDialog by remember { mutableStateOf(false) }

    if (openCreateDialogImmediately) {
        showTaskDialog = true
        onConsumedCreateTrigger()
    }

    val startToday = LifeOSFormatters.startOfTodayMillis()
    val endToday = LifeOSFormatters.endOfDaysFromNowMillis(0)
    val endWeek = LifeOSFormatters.endOfDaysFromNowMillis(7)
    val endMonth = LifeOSFormatters.endOfDaysFromNowMillis(31)

    val filteredTasks = remember(tasks, scopeIndex, searchQuery, selectedCategory, selectedPriority) {
        tasks.filter { t ->
            val matchesScope = when (scopeIndex) {
                0 -> !t.completed && t.dueDateMillis <= endToday
                1 -> !t.completed && t.dueDateMillis <= endWeek
                2 -> !t.completed && t.dueDateMillis <= endMonth
                else -> t.completed
            }
            val matchesSearch = searchQuery.isBlank() ||
                t.title.contains(searchQuery, ignoreCase = true) ||
                t.notes.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "All" || t.category == selectedCategory
            val matchesPrio = selectedPriority == "All" || t.priority == selectedPriority
            matchesScope && matchesSearch && matchesCat && matchesPrio
        }
    }

    val upcomingEvents = remember(events, startToday) {
        events.filter { it.endAtMillis >= startToday }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("planner_screen_list"),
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
                    Text("Smart Planner", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${tasks.count { !it.completed }} active • ${tasks.count { it.completed }} completed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEventDialog = true },
                        modifier = Modifier.testTag("planner_add_event_button")
                    ) {
                        Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Event")
                    }
                    Button(
                        onClick = {
                            editingTask = null
                            showTaskDialog = true
                        },
                        modifier = Modifier.testTag("planner_add_task_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Task")
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                scopes.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = scopeIndex == idx,
                        onClick = { scopeIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = scopes.size),
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tasks & notes...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("planner_search_input")
            )
            Spacer(Modifier.height(8.dp))
            CategoryChipRow(
                options = listOf("All") + LifeOSConstants.TASK_CATEGORIES,
                selected = selectedCategory,
                onSelected = { selectedCategory = it }
            )
            Spacer(Modifier.height(4.dp))
            CategoryChipRow(
                options = listOf("All") + LifeOSConstants.PRIORITIES,
                selected = selectedPriority,
                onSelected = { selectedPriority = it }
            )
        }

        if (filteredTasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.TaskAlt,
                    title = if (scopeIndex == 3) "No completed tasks yet" else "No tasks in this view",
                    subtitle = "Tap + Task to plan your day with priorities, categories, and recurrence.",
                    actionLabel = "Add Task",
                    onAction = {
                        editingTask = null
                        showTaskDialog = true
                    }
                )
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onToggle = { viewModel.toggleTask(task) },
                    onEdit = {
                        editingTask = task
                        showTaskDialog = true
                    },
                    onDelete = { viewModel.deleteTask(task.id) }
                )
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(
                title = "Upcoming Calendar Events (${upcomingEvents.size})",
                actionLabel = "+ Add Event",
                onActionClick = { showEventDialog = true }
            )
        }

        if (upcomingEvents.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "No upcoming calendar events. Add meetings, doctor visits, or family appointments.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(upcomingEvents, key = { it.id }) { ev ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Event, contentDescription = null, tint = TealVibrant)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${LifeOSFormatters.formatDateTime(ev.startAtMillis)}${if (ev.location.isNotBlank()) " • ${ev.location}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteEvent(ev.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete event", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            existing = editingTask,
            onDismiss = { showTaskDialog = false },
            onSave = { task ->
                viewModel.saveTask(task)
                showTaskDialog = false
            }
        )
    }

    if (showEventDialog) {
        EventEditorDialog(
            onDismiss = { showEventDialog = false },
            onSave = { ev ->
                viewModel.saveEvent(ev)
                showEventDialog = false
            }
        )
    }
}

@Composable
private fun TaskRowCard(
    task: TaskItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = "Complete task",
                tint = if (task.completed) EmeraldPositive else TealVibrant,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null
                )
                if (task.notes.isNotBlank()) {
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PriorityBadge(task.priority)
                    Text(
                        text = "${task.category} • ${LifeOSFormatters.formatShortDate(task.dueDateMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (task.recurrence != "NONE") {
                        Icon(Icons.Filled.Repeat, contentDescription = task.recurrence, modifier = Modifier.size(14.dp), tint = TealVibrant)
                    }
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit task", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    existing: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Personal") }
    var priority by remember { mutableStateOf(existing?.priority ?: "MEDIUM") }
    var recurrence by remember { mutableStateOf(existing?.recurrence ?: "NONE") }
    var startTime by remember { mutableStateOf(existing?.startTimeLabel ?: "09:00 AM") }
    var dueOffsetDays by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Task" else "Edit Task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("Start Time (e.g. 09:00 AM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Due Date", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Today", 1 to "Tomorrow", 3 to "+3d", 7 to "+1w").forEach { (days, label) ->
                        FilterChip(
                            selected = dueOffsetDays == days,
                            onClick = { dueOffsetDays = days },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.PRIORITIES, priority, { priority = it })
                Text("Category", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.TASK_CATEGORIES, category, { category = it })
                Text("Recurrence", style = MaterialTheme.typography.labelMedium)
                CategoryChipRow(LifeOSConstants.RECURRENCES, recurrence, { recurrence = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dueMillis = if (existing != null && dueOffsetDays == 0) {
                        existing.dueDateMillis
                    } else {
                        System.currentTimeMillis() + dueOffsetDays * 86_400_000L
                    }
                    onSave(
                        (existing ?: TaskItem()).copy(
                            title = title.trim(),
                            notes = notes.trim(),
                            category = category,
                            priority = priority,
                            recurrence = recurrence,
                            startTimeLabel = startTime.trim(),
                            dueDateMillis = dueMillis
                        )
                    )
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_task_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EventEditorDialog(
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }
    var daysFromNow by remember { mutableIntStateOf(0) }
    var hourOfDay by remember { mutableIntStateOf(10) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Calendar Event") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event Title*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("When", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Today", 1 to "Tomorrow", 2 to "+2d", 7 to "+1w").forEach { (d, lbl) ->
                        FilterChip(selected = daysFromNow == d, onClick = { daysFromNow = d }, label = { Text(lbl) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(9 to "9 AM", 11 to "11 AM", 15 to "3 PM", 19 to "7 PM").forEach { (h, lbl) ->
                        FilterChip(selected = hourOfDay == h, onClick = { hourOfDay = h }, label = { Text(lbl) })
                    }
                }
                CategoryChipRow(LifeOSConstants.TASK_CATEGORIES, category, { category = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val start = com.example.data.ai.LifeOSAiService.computeTriggerMillis(daysFromNow, hourOfDay, 0)
                    onSave(
                        CalendarEvent(
                            title = title.trim(),
                            location = location.trim(),
                            notes = notes.trim(),
                            category = category,
                            startAtMillis = start,
                            endAtMillis = start + 3_600_000L
                        )
                    )
                },
                enabled = title.trim().isNotEmpty()
            ) { Text("Save Event") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
