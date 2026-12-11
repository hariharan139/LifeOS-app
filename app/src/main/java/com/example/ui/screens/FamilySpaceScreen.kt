package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.FamilyAiViewModel

@Composable
fun FamilySpaceScreen(
    familyAiViewModel: FamilyAiViewModel,
    currentUserName: String,
    isOnline: Boolean
) {
    val context = LocalContext.current
    val families by familyAiViewModel.families.collectAsStateWithLifecycle()
    val selectedFamilyId by familyAiViewModel.selectedFamilyId.collectAsStateWithLifecycle()
    val sharedItems by familyAiViewModel.sharedItems.collectAsStateWithLifecycle()
    val familyMsg by familyAiViewModel.familyMessage.collectAsStateWithLifecycle()
    val familyErr by familyAiViewModel.familyError.collectAsStateWithLifecycle()

    val selectedFamily = remember(families, selectedFamilyId) {
        families.firstOrNull { it.id == selectedFamilyId } ?: families.firstOrNull()
    }

    var tabIndex by remember { mutableIntStateOf(0) } // 0=Shopping, 1=Events, 2=Reminders, 3=Members
    val tabs = listOf("Shopping", "Events", "Reminders", "Members")

    var showCreateFamily by remember { mutableStateOf(false) }
    var showJoinFamily by remember { mutableStateOf(false) }
    var showAddItem by remember { mutableStateOf(false) }

    val typeForTab = when (tabIndex) {
        0 -> "SHOPPING"
        1 -> "EVENT"
        else -> "REMINDER"
    }
    val filteredItems = remember(sharedItems, tabIndex) {
        sharedItems.filter { it.itemType == typeForTab }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("family_space_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Family Space", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Shared lists, reminders & events • Personal data stays private",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showJoinFamily = true },
                        enabled = isOnline,
                        modifier = Modifier.testTag("join_family_button")
                    ) {
                        Text("Join")
                    }
                    Button(
                        onClick = { showCreateFamily = true },
                        enabled = isOnline,
                        modifier = Modifier.testTag("create_family_button")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }

        if (!isOnline) {
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Family Space collaboration requires an internet connection to synchronize members and invites.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (familyMsg != null || familyErr != null) {
            item {
                Surface(
                    color = if (familyErr != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = familyErr ?: familyMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { familyAiViewModel.clearFamilyFeedback() }) { Text("Dismiss") }
                    }
                }
            }
        }

        if (selectedFamily == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Groups,
                    title = "Create or join your Family Space",
                    subtitle = "Share groceries, family reminders, and events. Your personal Money Manager, Vault, and Notes remain strictly private.",
                    actionLabel = "Create Family Group",
                    onAction = { showCreateFamily = true }
                )
            }
        } else {
            item {
                if (families.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        families.forEach { fam ->
                            FilterChip(
                                selected = fam.id == selectedFamily.id,
                                onClick = { familyAiViewModel.selectFamily(fam.id) },
                                label = { Text(fam.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(selectedFamily.name, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${selectedFamily.memberUids.size} member(s) • Invite Code: ${selectedFamily.inviteCode}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = TealVibrant
                            )
                        }
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join our '${selectedFamily.name}' Family Space on LifeOS using invite code: ${selectedFamily.inviteCode}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Family Invite"))
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share invite code", tint = TealVibrant)
                        }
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
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
            }

            if (tabIndex < 3) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Shared ${tabs[tabIndex]} (${filteredItems.size})", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = { showAddItem = true },
                            enabled = isOnline,
                            modifier = Modifier.testTag("add_family_item_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
                if (filteredItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.ShoppingCart,
                            title = "Nothing shared here yet",
                            subtitle = "Add a shared ${tabs[tabIndex].lowercase()} item visible to everyone in ${selectedFamily.name}.",
                            actionLabel = "Add Item",
                            onAction = { showAddItem = true }
                        )
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.completed,
                                    onCheckedChange = { familyAiViewModel.toggleSharedItem(selectedFamily, item) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Added by ${item.createdByName}${if (item.notes.isNotBlank()) " • ${item.notes}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { familyAiViewModel.deleteSharedItem(selectedFamily.id, item.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete shared item", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            } else {
                items(selectedFamily.memberUids) { memberUid ->
                    val name = selectedFamily.memberNames[memberUid] ?: "Family Member"
                    val isOwner = memberUid == selectedFamily.ownerId
                    val canRemove = (selectedFamily.ownerId == familyAiViewModel.currentUserId && !isOwner) ||
                        (memberUid == familyAiViewModel.currentUserId && !isOwner)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isOwner) "Admin / Owner" else "Member",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TealVibrant
                                )
                            }
                            if (canRemove) {
                                IconButton(onClick = { familyAiViewModel.removeMember(selectedFamily, memberUid) }) {
                                    Icon(Icons.Filled.PersonRemove, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFamily) {
        var famName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFamily = false },
            title = { Text("Create Family Space") },
            text = {
                OutlinedTextField(
                    value = famName,
                    onValueChange = { famName = it },
                    label = { Text("Family Name (e.g. Sharma Household)*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        familyAiViewModel.createFamily(famName, currentUserName)
                        showCreateFamily = false
                    },
                    enabled = famName.trim().isNotEmpty()
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFamily = false }) { Text("Cancel") } }
        )
    }

    if (showJoinFamily) {
        var inviteCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinFamily = false },
            title = { Text("Join Family Space") },
            text = {
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it.uppercase() },
                    label = { Text("Enter 8-Character Invite Code*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        familyAiViewModel.joinFamily(inviteCode, currentUserName)
                        showJoinFamily = false
                    },
                    enabled = inviteCode.trim().length >= 6
                ) { Text("Join") }
            },
            dismissButton = { TextButton(onClick = { showJoinFamily = false }) { Text("Cancel") } }
        )
    }

    if (showAddItem && selectedFamily != null) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddItem = false },
            title = { Text("Add Shared ${tabs[tabIndex]}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Quantity / Time") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        familyAiViewModel.addSharedItem(
                            family = selectedFamily,
                            itemType = typeForTab,
                            title = title,
                            notes = notes,
                            creatorName = currentUserName
                        )
                        showAddItem = false
                    },
                    enabled = title.trim().isNotEmpty()
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddItem = false }) { Text("Cancel") } }
        )
    }
}
