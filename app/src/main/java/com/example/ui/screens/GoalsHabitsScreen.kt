package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LifeOSFormatters
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.model.LifeOSConstants
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HorizontalBarChart
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel

@Composable
fun GoalsHabitsScreen(
    viewModel: LifeOSViewModel
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()

    val currency = profile?.currency ?: "INR"
    var tabIndex by remember { mutableIntStateOf(0) } // 0=Goals, 1=Habits, 2=Achievements
    val tabs = listOf("Goals", "Habits", "Badges")

    var showGoalDialog by remember { mutableStateOf(false) }
    var showHabitDialog by remember { mutableStateOf(false) }
    var progressGoal by remember { mutableStateOf<GoalItem?>(null) }

    val last7Days = remember { (6 downTo 0).map { LifeOSFormatters.dateKeyOffsetDays(it) } }
    val todayKey = last7Days.last()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("goals_habits_list"),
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
                    Text("Goals & Habits", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${goals.count { !it.completed }} active goals • ${habits.size} habits tracked",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { if (tabIndex == 1) showHabitDialog = true else showGoalDialog = true },
                    modifier = Modifier.testTag("goals_habits_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (tabIndex == 1) "Habit" else "Goal")
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        label = { Text(label) }
                    )
                }
            }
        }

        when (tabIndex) {
            0 -> {
                if (goals.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Flag,
                            title = "Set meaningful milestones",
                            subtitle = "Examples: Save ₹50,000, Read 12 books, Run 100 km, or Learn Kotlin.",
                            actionLabel = "Create First Goal",
                            onAction = { showGoalDialog = true }
                        )
                    }
                } else {
                    items(goals, key = { it.id }) { goal ->
                        val ratio = if (goal.targetValue > 0) (goal.currentValue / goal.targetValue).toFloat().coerceIn(0f, 1f) else 0f
                        val pct = (ratio * 100).toInt()
                        val displayCurrent = if (goal.unit == currency) LifeOSFormatters.formatCurrency(goal.currentValue, currency) else "${goal.currentValue.toInt()} ${goal.unit}"
                        val displayTarget = if (goal.unit == currency) LifeOSFormatters.formatCurrency(goal.targetValue, currency) else "${goal.targetValue.toInt()} ${goal.unit}"

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(goal.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${goal.category} • Target ${LifeOSFormatters.formatDate(goal.targetDateMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "$pct%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = if (goal.completed) EmeraldPositive else TealVibrant
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (goal.completed) EmeraldPositive else TealVibrant
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "$displayCurrent / $displayTarget",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row {
                                        OutlinedButton(onClick = { progressGoal = goal }) {
                                            Text("+ Update")
                                        }
                                        IconButton(onClick = { viewModel.deleteGoal(goal.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (habits.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.LocalFireDepartment,
                            title = "Start building daily habits",
                            subtitle = "Examples: Exercise 4x weekly, Read 20 pages daily, Improve sleep schedule.",
                            actionLabel = "Add First Habit",
                            onAction = { showHabitDialog = true }
                        )
                    }
                } else {
                    items(habits, key = { it.id }) { habit ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(habit.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${habit.frequency} • Streak ${habit.currentStreak}d • Best ${habit.bestStreak}d",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GoldAccent
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteHabit(habit.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete habit", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                // Interactive 7-day habit calendar strip
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    last7Days.forEach { dayKey ->
                                        val checked = dayKey in habit.completedDates
                                        val dayLabel = dayKey.takeLast(2)
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (checked) TealVibrant
                                                        else MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                                    .clickable { viewModel.toggleHabitToday(habit, dayKey) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (checked) {
                                                    Icon(Icons.Filled.Check, contentDescription = "Completed $dayKey", tint = Color.White, modifier = Modifier.size(18.dp))
                                                } else {
                                                    Text(dayLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            if (dayKey == todayKey) {
                                                Text("Today", style = MaterialTheme.typography.labelSmall, color = TealVibrant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Habit Consistency (Total Check-Ins)", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(10.dp))
                                HorizontalBarChart(
                                    entries = habits.map { it.title to it.completedDates.size.toDouble() },
                                    valueFormatter = { "${it.toInt()} days" }
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                val totalCheckIns = habits.sumOf { it.completedDates.size }
                val maxStreak = habits.maxOfOrNull { it.bestStreak } ?: 0
                val completedGoals = goals.count { it.completed }

                val badges = listOf(
                    Triple("First Step", "Create your first goal or habit", goals.isNotEmpty() || habits.isNotEmpty()),
                    Triple("Consistency Spark", "Reach a 3-day habit streak", maxStreak >= 3),
                    Triple("Unstoppable Week", "Reach a 7-day habit streak", maxStreak >= 7),
                    Triple("Habit Master", "Log 25 total habit check-ins", totalCheckIns >= 25),
                    Triple("Goal Crusher", "Complete 1 personal or savings goal", completedGoals >= 1),
                    Triple("LifeOS Champion", "Complete 3 goals", completedGoals >= 3)
                )

                items(badges) { (name, desc, unlocked) ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (unlocked) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.EmojiEvents,
                                contentDescription = name,
                                tint = if (unlocked) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                if (unlocked) "Unlocked" else "Locked",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (unlocked) EmeraldPositive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        GoalEditorDialog(
            defaultCurrency = currency,
            onDismiss = { showGoalDialog = false },
            onSave = { g ->
                viewModel.saveGoal(g)
                showGoalDialog = false
            }
        )
    }

    if (showHabitDialog) {
        HabitEditorDialog(
            onDismiss = { showHabitDialog = false },
            onSave = { h ->
                viewModel.saveHabit(h)
                showHabitDialog = false
            }
        )
    }

    progressGoal?.let { g ->
        var deltaText by remember { mutableStateOf("") }
        val delta = deltaText.toDoubleOrNull() ?: 0.0
        AlertDialog(
            onDismissRequest = { progressGoal = null },
            title = { Text("Add Progress: ${g.title}") },
            text = {
                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { deltaText = it },
                    label = { Text("Amount to add (${g.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addGoalProgress(g, delta)
                        progressGoal = null
                    },
                    enabled = delta > 0.0
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { progressGoal = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (GoalItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Finance") }
    var targetText by remember { mutableStateOf("50000") }
    var unit by remember { mutableStateOf(defaultCurrency) }
    var targetDays by remember { mutableIntStateOf(90) }

    val target = targetText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal Title (e.g. Save ₹50,000)*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_title_input")
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Target Amount / Quantity*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit (e.g. INR, books, km, hours)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChipRow(LifeOSConstants.GOAL_CATEGORIES, category, { category = it })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "1 mo", 90 to "3 mo", 180 to "6 mo", 365 to "1 yr").forEach { (d, lbl) ->
                        FilterChip(selected = targetDays == d, onClick = { targetDays = d }, label = { Text(lbl) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        GoalItem(
                            title = title.trim(),
                            category = category,
                            targetValue = target,
                            currentValue = 0.0,
                            unit = unit.trim().ifBlank { defaultCurrency },
                            targetDateMillis = System.currentTimeMillis() + targetDays.toLong() * 86_400_000L
                        )
                    )
                },
                enabled = title.trim().isNotEmpty() && target > 0.0,
                modifier = Modifier.testTag("save_goal_button")
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun HabitEditorDialog(
    onDismiss: () -> Unit,
    onSave: (HabitItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("DAILY") }
    var category by remember { mutableStateOf("Health") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Habit (e.g. Read 20 pages daily)*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = frequency == "DAILY", onClick = { frequency = "DAILY" }, label = { Text("Daily") })
                    FilterChip(selected = frequency == "WEEKLY", onClick = { frequency = "WEEKLY" }, label = { Text("Weekly") })
                }
                CategoryChipRow(LifeOSConstants.GOAL_CATEGORIES, category, { category = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        HabitItem(
                            title = title.trim(),
                            frequency = frequency,
                            targetPerWeek = if (frequency == "DAILY") 7 else 4,
                            category = category
                        )
                    )
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_habit_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
