package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LifeOSFormatters
import com.example.data.model.LifeOSConstants
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LifeOSHeroGradientBox
import com.example.ui.components.MetricStatTile
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TealGlow
import com.example.ui.theme.TealLuminous
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    viewModel: LifeOSViewModel,
    onNavigateToRoute: (String) -> Unit,
    onQuickAddTask: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickAddReminder: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val briefingText by viewModel.briefingText.collectAsStateWithLifecycle()
    val briefingLoading by viewModel.briefingLoading.collectAsStateWithLifecycle()
    val briefingError by viewModel.briefingError.collectAsStateWithLifecycle()

    val currency = profile?.currency ?: "INR"
    val userName = profile?.displayName?.ifBlank { "Friend" } ?: "Friend"
    val enabledModules = profile?.enabledModules?.takeIf { it.isNotEmpty() } ?: LifeOSConstants.DASHBOARD_MODULES

    val now = System.currentTimeMillis()
    val monthKey = LifeOSFormatters.currentMonthKey(now)
    val todayKey = LifeOSFormatters.todayDateKey(now)
    val dateFormatted = remember(todayKey) {
        SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date(now))
    }

    val monthTransactions = remember(transactions, monthKey) {
        transactions.filter { LifeOSFormatters.currentMonthKey(it.dateMillis) == monthKey }
    }
    val monthlySpend = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    }
    val monthlyIncome = remember(monthTransactions) {
        monthTransactions.filter { it.type == "INCOME" }.sumOf { it.amount }
    }

    val pendingTasks = remember(tasks) { tasks.filter { !it.completed } }
    val activeReminders = remember(reminders) { reminders.filter { !it.completed } }
    val upcomingEvents = remember(events, now) { events.filter { it.endAtMillis >= now }.take(3) }
    val unpaidBills = remember(bills) { bills.filter { !it.paidThisMonth } }
    val activeGoals = remember(goals) { goals.filter { !it.completed } }

    var showCustomizeDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Greeting Hero Card
        item {
            LifeOSHeroGradientBox {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dateFormatted,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF99F6E4)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${LifeOSFormatters.greetingForHour()}, ${userName.substringBefore(" ")}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onNavigateToRoute("search") },
                                modifier = Modifier.testTag("home_search_button")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = "Universal Search", tint = Color.White)
                            }
                            IconButton(
                                onClick = { showCustomizeDialog = true },
                                modifier = Modifier.testTag("home_customize_button")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Customize Dashboard", tint = Color.White)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SyncStatusPill(
                            isOnline = isOnline,
                            pendingCount = pendingSync,
                            onClick = { viewModel.triggerManualSync() }
                        )
                        Surface(
                            color = TealLuminous.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onNavigateToRoute("ai_assistant") }
                                .testTag("home_ai_shortcut")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = "Ask LifeOS AI", tint = TealGlow, modifier = Modifier.size(16.dp))
                                Text("Ask LifeOS AI", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // 2. Quick Actions Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill(Icons.Filled.AddTask, "Add Task", TealVibrant, onQuickAddTask, "qa_add_task")
                QuickActionPill(Icons.Filled.AccountBalanceWallet, "Log Expense", GoldAccent, onQuickAddExpense, "qa_log_expense")
                QuickActionPill(Icons.Filled.NotificationsActive, "Reminder", CoralAlert, onQuickAddReminder, "qa_add_reminder")
                QuickActionPill(Icons.Filled.AutoAwesome, "AI Chat", TealLuminous, { onNavigateToRoute("ai_assistant") }, "qa_ai_chat")
                QuickActionPill(Icons.Filled.Search, "Search", MaterialTheme.colorScheme.primary, { onNavigateToRoute("search") }, "qa_search")
            }
        }

        // 3. Daily AI Briefing Widget
        if ("AI Briefing" in enabledModules) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = TealVibrant, modifier = Modifier.size(20.dp))
                                Text("Daily AI Briefing", style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton(
                                onClick = { viewModel.refreshDailyBriefing() },
                                enabled = !briefingLoading,
                                modifier = Modifier.testTag("refresh_briefing_button")
                            ) {
                                if (briefingLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Generate Daily Briefing", tint = TealVibrant)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        when {
                            briefingError != null -> {
                                Text(
                                    text = briefingError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            briefingText != null -> {
                                Text(
                                    text = briefingText!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            else -> {
                                Text(
                                    text = "Tap refresh to generate a Gemini briefing tailored to your ${pendingTasks.size} open task(s), ${unpaidBills.size} upcoming bill(s), and ${activeGoals.size} active goal(s).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Financial Overview Tiles
        if ("Money" in enabledModules) {
            item {
                SectionHeader(
                    title = "Money Snapshot",
                    actionLabel = "Open Money",
                    onActionClick = { onNavigateToRoute("money") }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricStatTile(
                        label = "Month Spend",
                        value = LifeOSFormatters.formatCurrency(monthlySpend, currency),
                        accent = CoralAlert,
                        icon = Icons.Filled.AccountBalanceWallet,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToRoute("money") }
                    )
                    MetricStatTile(
                        label = "Net Savings",
                        value = LifeOSFormatters.formatCurrency(monthlyIncome - monthlySpend, currency),
                        accent = EmeraldPositive,
                        icon = Icons.Filled.Flag,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToRoute("money") }
                    )
                }
            }
        }

        // 5. Today's Tasks
        if ("Tasks" in enabledModules) {
            item {
                SectionHeader(
                    title = "Today's Tasks (${pendingTasks.size})",
                    actionLabel = "Planner",
                    onActionClick = { onNavigateToRoute("planner") }
                )
                Spacer(Modifier.height(8.dp))
                if (pendingTasks.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.AddTask,
                        title = "All clear for today",
                        subtitle = "Add your top priorities so LifeOS can organize your schedule.",
                        actionLabel = "Create First Task",
                        onAction = onQuickAddTask
                    )
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pendingTasks.take(4).forEach { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.toggleTask(task) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Toggle task",
                                        tint = if (task.completed) EmeraldPositive else TealVibrant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${task.category} • ${LifeOSFormatters.formatShortDate(task.dueDateMillis)}${if (task.startTimeLabel.isNotBlank()) " • ${task.startTimeLabel}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PriorityBadge(task.priority)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Upcoming Reminders
        if ("Reminders" in enabledModules) {
            item {
                SectionHeader(
                    title = "Upcoming Reminders (${activeReminders.size})",
                    actionLabel = "All",
                    onActionClick = { onNavigateToRoute("reminders") }
                )
                Spacer(Modifier.height(8.dp))
                if (activeReminders.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.NotificationsActive,
                        title = "No scheduled reminders",
                        subtitle = "Set a one-time or recurring reminder with native device alerts.",
                        actionLabel = "Schedule Reminder",
                        onAction = onQuickAddReminder
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeReminders.take(3).forEach { rem ->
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
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = GoldAccent)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${LifeOSFormatters.formatDateTime(rem.triggerAtMillis)} • ${rem.recurrence}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { viewModel.snoozeReminder(rem, 15) }) {
                                        Text("+15m")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Calendar Events
        if ("Events" in enabledModules && upcomingEvents.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Calendar Events",
                    actionLabel = "Planner",
                    onActionClick = { onNavigateToRoute("planner") }
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    upcomingEvents.forEach { ev ->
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
                                Column {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${LifeOSFormatters.formatDateTime(ev.startAtMillis)}${if (ev.location.isNotBlank()) " • ${ev.location}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Upcoming Bills
        if ("Bills" in enabledModules && unpaidBills.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Upcoming Bills (${unpaidBills.size})",
                    actionLabel = "Manage",
                    onActionClick = { onNavigateToRoute("money") }
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        unpaidBills.take(3).forEach { bill ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(bill.title, style = MaterialTheme.typography.titleSmall)
                                        Text("Due day ${bill.dueDayOfMonth} • ${bill.billingCycle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    text = LifeOSFormatters.formatCurrency(bill.amount, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 9. Goals & Habits Preview
        if ("Goals" in enabledModules || "Habits" in enabledModules) {
            item {
                SectionHeader(
                    title = "Goals & Daily Habits",
                    actionLabel = "Track",
                    onActionClick = { onNavigateToRoute("goals") }
                )
                Spacer(Modifier.height(8.dp))
                if (activeGoals.isEmpty() && habits.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.LocalFireDepartment,
                        title = "Build unstoppable momentum",
                        subtitle = "Track savings milestones and daily streaks in one place.",
                        actionLabel = "Set a Goal or Habit",
                        onAction = { onNavigateToRoute("goals") }
                    )
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            activeGoals.take(2).forEach { goal ->
                                val progress = if (goal.targetValue > 0) (goal.currentValue / goal.targetValue).toFloat().coerceIn(0f, 1f) else 0f
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(goal.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${(progress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                            color = TealVibrant
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = TealVibrant
                                    )
                                }
                            }
                            habits.take(3).forEach { habit ->
                                val doneToday = todayKey in habit.completedDates
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.toggleHabitToday(habit, todayKey) }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (doneToday) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = "Check in habit",
                                            tint = if (doneToday) EmeraldPositive else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(habit.title, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text(
                                        text = "${habit.currentStreak}d streak",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        var selection by remember(enabledModules) { mutableStateOf(enabledModules.toSet()) }
        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = { Text("Customize Dashboard Widgets") },
            text = {
                Column {
                    LifeOSConstants.DASHBOARD_MODULES.forEach { mod ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selection = if (mod in selection && selection.size > 1) selection - mod else selection + mod
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = mod in selection,
                                onCheckedChange = { checked ->
                                    selection = if (!checked && selection.size > 1) selection - mod else selection + mod
                                }
                            )
                            Text(mod, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateProfileSettings(enabledModules = selection.toList())
                    showCustomizeDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomizeDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
