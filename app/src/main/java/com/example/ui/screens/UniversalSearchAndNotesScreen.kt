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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LifeOSFormatters
import com.example.data.model.LifeOSConstants
import com.example.data.model.PersonalNote
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel

private data class UniversalResult(
    val id: String,
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val targetRoute: String
)

@Composable
fun UniversalSearchScreen(
    viewModel: LifeOSViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val currency = profile?.currency ?: "INR"

    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val vaultDocs by viewModel.vaultDocs.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("All") }
    val types = listOf("All", "Tasks", "Reminders", "Money", "Bills", "Goals", "Notes", "Vault", "Events")

    val allResults = remember(query, filterType, tasks, reminders, events, transactions, bills, goals, notes, vaultDocs, currency) {
        val q = query.trim()
        val combined = mutableListOf<UniversalResult>()
        if (filterType == "All" || filterType == "Tasks") {
            tasks.filter { q.isEmpty() || it.title.contains(q, true) || it.notes.contains(q, true) || it.category.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("t_${it.id}", "Tasks", it.title, "${it.category} • ${it.priority}", Icons.Filled.CheckCircle, "planner"))
                }
        }
        if (filterType == "All" || filterType == "Reminders") {
            reminders.filter { q.isEmpty() || it.title.contains(q, true) || it.notes.contains(q, true) || it.category.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("r_${it.id}", "Reminders", it.title, LifeOSFormatters.formatDateTime(it.triggerAtMillis), Icons.Filled.NotificationsActive, "reminders"))
                }
        }
        if (filterType == "All" || filterType == "Money") {
            transactions.filter { q.isEmpty() || it.title.contains(q, true) || it.category.contains(q, true) || it.notes.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("tx_${it.id}", "Money", it.title, "${it.type} • ${LifeOSFormatters.formatCurrency(it.amount, currency)} • ${it.category}", Icons.Filled.AccountBalanceWallet, "money"))
                }
        }
        if (filterType == "All" || filterType == "Bills") {
            bills.filter { q.isEmpty() || it.title.contains(q, true) || it.category.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("b_${it.id}", "Bills", it.title, "Due day ${it.dueDayOfMonth} • ${LifeOSFormatters.formatCurrency(it.amount, currency)}", Icons.Filled.ReceiptLong, "money"))
                }
        }
        if (filterType == "All" || filterType == "Goals") {
            goals.filter { q.isEmpty() || it.title.contains(q, true) || it.category.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("g_${it.id}", "Goals", it.title, "${it.currentValue.toInt()} / ${it.targetValue.toInt()} ${it.unit}", Icons.Filled.Flag, "goals"))
                }
        }
        if (filterType == "All" || filterType == "Notes") {
            notes.filter { q.isEmpty() || it.title.contains(q, true) || it.content.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("n_${it.id}", "Notes", it.title, it.content.take(80), Icons.Filled.StickyNote2, "notes"))
                }
        }
        if (filterType == "All" || filterType == "Vault") {
            vaultDocs.filter { q.isEmpty() || it.title.contains(q, true) || it.category.contains(q, true) || it.tags.any { tag -> tag.contains(q, true) } }
                .forEach {
                    combined.add(UniversalResult("v_${it.id}", "Vault", it.title, "${it.category} • ${it.fileName}", Icons.Filled.Description, "vault"))
                }
        }
        if (filterType == "All" || filterType == "Events") {
            events.filter { q.isEmpty() || it.title.contains(q, true) || it.location.contains(q, true) }
                .forEach {
                    combined.add(UniversalResult("e_${it.id}", "Events", it.title, LifeOSFormatters.formatDateTime(it.startAtMillis), Icons.Filled.Event, "planner"))
                }
        }
        combined
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Universal Search", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Search strictly across your private tasks, finances, reminders, vault, notes, and events.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search anything in your LifeOS...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("universal_search_input")
            )
            Spacer(Modifier.height(8.dp))
            CategoryChipRow(
                options = types,
                selected = filterType,
                onSelected = { filterType = it }
            )
        }

        if (allResults.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Search,
                    title = "No matching records",
                    subtitle = if (query.isBlank()) "Start adding tasks, bills, notes, or documents to see them indexed here." else "No records matched \"$query\"."
                )
            }
        } else {
            items(allResults, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRoute(item.targetRoute) }
                        .testTag("search_result_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(item.icon, contentDescription = item.type, tint = TealVibrant, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                item.type,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalNotesScreen(
    viewModel: LifeOSViewModel,
    openCreateDialogImmediately: Boolean = false,
    onConsumedCreateTrigger: () -> Unit = {}
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<PersonalNote?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openCreateDialogImmediately) {
        if (openCreateDialogImmediately) {
            editingNote = null
            showNoteDialog = true
            onConsumedCreateTrigger()
        }
    }

    val filtered = remember(notes, search) {
        notes.filter {
            search.isBlank() || it.title.contains(search, true) || it.content.contains(search, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Personal Notes", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Button(
                    onClick = { editingNote = null; showNoteDialog = true },
                    modifier = Modifier.testTag("notes_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Note")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search personal notes...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.StickyNote2,
                    title = "No notes yet",
                    subtitle = "Capture quick ideas, meeting notes, journal entries, or checklists.",
                    actionLabel = "Write a Note",
                    onAction = { editingNote = null; showNoteDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { note ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (note.pinned) {
                                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = GoldAccent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row {
                                IconButton(onClick = { editingNote = note; showNoteDialog = true }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit note", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteNote(note.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (note.content.isNotBlank()) {
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(note.category, style = MaterialTheme.typography.labelSmall, color = TealVibrant)
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        NoteEditorDialog(
            initial = editingNote,
            onDismiss = { showNoteDialog = false },
            onSave = { note ->
                viewModel.saveNote(note)
                showNoteDialog = false
            }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    initial: PersonalNote?,
    onDismiss: () -> Unit,
    onSave: (PersonalNote) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Personal") }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Personal Note" else "Edit Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                )
                CategoryChipRow(
                    options = LifeOSConstants.TASK_CATEGORIES,
                    selected = category,
                    onSelected = { category = it }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pin to top", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            (initial ?: PersonalNote()).copy(
                                title = title.trim(),
                                content = content.trim(),
                                category = category,
                                pinned = pinned
                            )
                        )
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("note_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
