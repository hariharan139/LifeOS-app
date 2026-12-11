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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LifeOSConstants
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.LifeOSHeroGradientBox
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealLuminous
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel

@Composable
fun MoreHubScreen(
    viewModel: LifeOSViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

    val displayName = profile?.displayName?.ifBlank { "LifeOS Member" } ?: "LifeOS Member"
    val email = profile?.email.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LifeOSHeroGradientBox {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(TealLuminous.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = TealLuminous)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            if (email.isNotBlank()) {
                                Text(email, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                            }
                        }
                    }
                    SyncStatusPill(
                        isOnline = isOnline,
                        pendingCount = pendingSync,
                        onClick = { viewModel.triggerManualSync() }
                    )
                }
            }
        }

        item {
            Text("LifeOS Modules", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    MoreMenuRow(
                        icon = Icons.Filled.AutoAwesome,
                        accent = TealLuminous,
                        title = "LifeOS AI Assistant",
                        subtitle = "Grounded personal assistant & action proposals",
                        tag = "more_ai_assistant",
                        onClick = { onNavigateToRoute("ai_assistant") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    MoreMenuRow(
                        icon = Icons.Filled.NotificationsActive,
                        accent = GoldAccent,
                        title = "Smart Reminders",
                        subtitle = "Alarms, recurring schedules & snooze",
                        tag = "more_reminders",
                        onClick = { onNavigateToRoute("reminders") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    MoreMenuRow(
                        icon = Icons.Filled.FolderOpen,
                        accent = TealVibrant,
                        title = "Life Vault",
                        subtitle = "Secure personal documents, tags & biometric lock",
                        tag = "more_vault",
                        onClick = { onNavigateToRoute("vault") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    MoreMenuRow(
                        icon = Icons.Filled.Groups,
                        accent = EmeraldPositive,
                        title = "Family Space",
                        subtitle = "Shared shopping lists, events & family invite codes",
                        tag = "more_family",
                        onClick = { onNavigateToRoute("family") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    MoreMenuRow(
                        icon = Icons.Filled.StickyNote2,
                        accent = GoldAccent,
                        title = "Personal Notes",
                        subtitle = "Private notes, checklists & pinned memos",
                        tag = "more_notes",
                        onClick = { onNavigateToRoute("notes") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    MoreMenuRow(
                        icon = Icons.Filled.Search,
                        accent = MaterialTheme.colorScheme.primary,
                        title = "Universal Search",
                        subtitle = "Find anything across your entire LifeOS",
                        tag = "more_search",
                        onClick = { onNavigateToRoute("search") }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MoreMenuRow(
                    icon = Icons.Filled.Settings,
                    accent = MaterialTheme.colorScheme.primary,
                    title = "Account & App Settings",
                    subtitle = "Profile, INR currency, theme, privacy, sync & account deletion",
                    tag = "more_settings",
                    onClick = { onNavigateToRoute("settings") }
                )
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SettingsScreen(
    viewModel: LifeOSViewModel,
    onSignOut: () -> Unit,
    onAccountDeleted: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var timeZone by remember(profile?.timeZone) { mutableStateOf(profile?.timeZone ?: "Asia/Kolkata") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val themeModes = listOf("SYSTEM", "LIGHT", "DARK")
    val currentTheme = profile?.themeMode ?: "SYSTEM"
    val currentCurrency = profile?.currency ?: "INR"
    val currentLang = profile?.language ?: "English"
    val biometricLock = profile?.biometricVaultLock ?: false
    val aiHistory = profile?.aiHistoryEnabled ?: true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Account & Settings", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        // Profile Editing Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Profile", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_name_input")
                    )
                    OutlinedTextField(
                        value = timeZone,
                        onValueChange = { timeZone = it },
                        label = { Text("Time Zone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!profile?.email.isNullOrBlank()) {
                        Text(
                            "Signed in via Google: ${profile?.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            if (displayName.isNotBlank()) {
                                viewModel.updateProfileSettings(
                                    displayName = displayName.trim(),
                                    timeZone = timeZone.trim().ifBlank { "Asia/Kolkata" }
                                )
                            }
                        },
                        enabled = displayName.isNotBlank(),
                        modifier = Modifier.testTag("settings_save_profile_button")
                    ) {
                        Text("Save Profile")
                    }
                }
            }
        }

        // Preferences Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance & Regional", style = MaterialTheme.typography.titleMedium)

                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        themeModes.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = currentTheme.equals(mode, ignoreCase = true),
                                onClick = { viewModel.updateProfileSettings(themeMode = mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, themeModes.size)
                            ) {
                                Text(mode.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }

                    Text("Currency (Default INR ₹)", style = MaterialTheme.typography.labelLarge)
                    CategoryChipRow(
                        options = LifeOSConstants.CURRENCIES,
                        selected = currentCurrency,
                        onSelected = { viewModel.updateProfileSettings(currency = it) }
                    )

                    Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
                    CategoryChipRow(
                        options = LifeOSConstants.LANGUAGES,
                        selected = currentLang,
                        onSelected = { viewModel.updateProfileSettings(language = it) }
                    )
                }
            }
        }

        // Security, Privacy & Offline Sync Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Security, AI Privacy & Cloud Sync", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = TealVibrant)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Biometric Life Vault Lock", style = MaterialTheme.typography.titleSmall)
                                Text("Require fingerprint, face, or device PIN to open Vault", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = biometricLock,
                            onCheckedChange = { viewModel.updateProfileSettings(biometricVaultLock = it) },
                            modifier = Modifier.testTag("settings_biometric_switch")
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = GoldAccent)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Save AI Conversation History", style = MaterialTheme.typography.titleSmall)
                                Text("Store assistant chats privately in your Firestore account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = aiHistory,
                            onCheckedChange = { viewModel.updateProfileSettings(aiHistoryEnabled = it) },
                            modifier = Modifier.testTag("settings_ai_history_switch")
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Sync Queue", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (isOnline) "Connected • $pendingSync pending item(s)" else "Offline • $pendingSync queued locally",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.triggerManualSync() },
                            modifier = Modifier.testTag("settings_sync_now_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }
                }
            }
        }

        // Firebase Configuration Info Note
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Cloud Services Status", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Active: Google Sign-In, Cloud Firestore, Firebase AI Logic (Gemini), Firebase App Check, and local AlarmManager notifications. Optional Firebase Console additions: Email/Password provider, Firebase Storage buckets, and FCM push campaigns.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Account Actions (Sign Out & Delete)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account Management", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("settings_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                    Button(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralAlert, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("settings_delete_account_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Account & Private Data")
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign Out of LifeOS?") },
            text = { Text("Your cloud records remain safely backed up in Firestore. You can sign back in anytime with Google.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Permanently Delete Account?") },
            text = {
                Text("This permanently deletes your private tasks, reminders, transactions, bills, goals, habits, notes, vault metadata, and Firebase Auth account. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteAccount(onAccountDeleted)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}
