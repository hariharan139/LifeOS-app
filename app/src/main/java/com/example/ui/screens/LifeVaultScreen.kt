package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BiometricLockHelper
import com.example.core.LifeOSFormatters
import com.example.data.model.LifeOSConstants
import com.example.data.model.ReminderItem
import com.example.data.model.VaultDocument
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.LifeOSViewModel
import java.io.File

@Composable
fun LifeVaultScreen(
    viewModel: LifeOSViewModel
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val docs by viewModel.vaultDocs.collectAsStateWithLifecycle()

    val lockEnabled = profile?.biometricVaultLock == true
    var unlocked by remember(lockEnabled) { mutableStateOf(!lockEnabled) }
    var authError by remember { mutableStateOf<String?>(null) }

    if (!unlocked) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Filled.Lock, contentDescription = "Vault locked", tint = TealVibrant, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(16.dp))
            Text("Life Vault is Locked", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Authenticate with fingerprint, face, or device PIN to view your private documents.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (authError != null) {
                Spacer(Modifier.height(10.dp))
                Text(authError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    authError = null
                    BiometricLockHelper.authenticate(
                        context = context,
                        onSuccess = { unlocked = true },
                        onError = { err -> authError = err }
                    )
                },
                modifier = Modifier.testTag("unlock_vault_button")
            ) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Unlock Life Vault")
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var pendingPickedUri by remember { mutableStateOf<Uri?>(null) }
    var editingDoc by remember { mutableStateOf<VaultDocument?>(null) }
    var viewerError by remember { mutableStateOf<String?>(null) }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingPickedUri = uri
        }
    }

    val filteredDocs = remember(docs, searchQuery, selectedCategory) {
        docs.filter { d ->
            val matchesCat = selectedCategory == "All" || d.category == selectedCategory
            val matchesSearch = searchQuery.isBlank() ||
                d.title.contains(searchQuery, ignoreCase = true) ||
                d.description.contains(searchQuery, ignoreCase = true) ||
                d.tags.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCat && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("life_vault_list"),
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
                    Text("Life Vault", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${docs.size} private documents • Metadata synced to Firestore",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.testTag("upload_vault_doc_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Files are stored privately in app-sandboxed device storage while encrypted metadata, tags, and expiry alerts sync via Firestore. Enable Firebase Storage in Firebase Console for multi-device binary file backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search documents, tags, descriptions...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            CategoryChipRow(
                options = listOf("All") + LifeOSConstants.VAULT_CATEGORIES,
                selected = selectedCategory,
                onSelected = { selectedCategory = it }
            )
            if (viewerError != null) {
                Spacer(Modifier.height(6.dp))
                Text(viewerError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        if (filteredDocs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Description,
                    title = "Your private vault is ready",
                    subtitle = "Import Aadhaar, PAN, Passport, Insurance, Vehicle RC, or Medical PDFs with expiry alerts.",
                    actionLabel = "Import Document",
                    onAction = { docPickerLauncher.launch(arrayOf("*/*")) }
                )
            }
        } else {
            items(filteredDocs, key = { it.id }) { doc ->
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
                            Icon(Icons.Filled.Description, contentDescription = null, tint = TealVibrant)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${doc.category} • ${doc.fileName} • ${(doc.fileSizeBytes / 1024).coerceAtLeast(1)} KB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (doc.expiryDateMillis > 0L) {
                                    Text(
                                        "Expires: ${LifeOSFormatters.formatDate(doc.expiryDateMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldAccent
                                    )
                                }
                                if (doc.description.isNotBlank()) {
                                    Text(doc.description, style = MaterialTheme.typography.bodySmall)
                                }
                                if (doc.tags.isNotEmpty()) {
                                    Text(
                                        doc.tags.joinToString(" • ") { "#$it" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealVibrant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewerError = null
                                    val file = File(doc.localUri)
                                    if (!file.exists()) {
                                        viewerError = "File copy is stored on the device that imported it."
                                    } else {
                                        try {
                                            val contentUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(contentUri, doc.mimeType)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(openIntent, "Open Document"))
                                        } catch (e: Exception) {
                                            viewerError = "No installed viewer found for ${doc.mimeType}."
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("View")
                            }
                            IconButton(onClick = { editingDoc = doc }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Rename or edit document")
                            }
                            IconButton(onClick = { viewModel.deleteVaultDoc(doc) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete document", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingPickedUri?.let { uri ->
        VaultMetadataDialog(
            initialTitle = "",
            initialCategory = "Identity",
            initialDescription = "",
            initialTags = "",
            isNew = true,
            onDismiss = { pendingPickedUri = null },
            onSave = { title, category, desc, tags, expiryDays, createReminder ->
                val expiryMillis = if (expiryDays > 0) System.currentTimeMillis() + expiryDays.toLong() * 86_400_000L else 0L
                viewModel.importAndSaveVaultDocument(uri, title, category, desc, tags, expiryMillis)
                if (createReminder && expiryMillis > 0L) {
                    viewModel.saveReminder(
                        ReminderItem(
                            title = "Renew document: ${title.ifBlank { "Vault Document" }}",
                            category = "Finance",
                            priority = "HIGH",
                            triggerAtMillis = (expiryMillis - 7L * 86_400_000L).coerceAtLeast(System.currentTimeMillis() + 3_600_000L),
                            recurrence = "NONE"
                        )
                    )
                }
                pendingPickedUri = null
            }
        )
    }

    editingDoc?.let { doc ->
        VaultMetadataDialog(
            initialTitle = doc.title,
            initialCategory = doc.category,
            initialDescription = doc.description,
            initialTags = doc.tags.joinToString(", "),
            isNew = false,
            onDismiss = { editingDoc = null },
            onSave = { title, category, desc, tags, expiryDays, _ ->
                val expiryMillis = if (expiryDays > 0) System.currentTimeMillis() + expiryDays.toLong() * 86_400_000L else doc.expiryDateMillis
                viewModel.updateVaultDoc(
                    doc.copy(
                        title = title,
                        category = category,
                        description = desc,
                        tags = tags,
                        expiryDateMillis = expiryMillis
                    )
                )
                editingDoc = null
            }
        )
    }
}

@Composable
private fun VaultMetadataDialog(
    initialTitle: String,
    initialCategory: String,
    initialDescription: String,
    initialTags: String,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<String>, Int, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var category by remember { mutableStateOf(initialCategory) }
    var description by remember { mutableStateOf(initialDescription) }
    var tagsText by remember { mutableStateOf(initialTags) }
    var expiryDays by remember { mutableIntStateOf(0) }
    var addExpiryReminder by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Save Vault Document" else "Edit Document Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Name*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChipRow(LifeOSConstants.VAULT_CATEGORIES, category, { category = it })
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Expiry Date", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "None", 90 to "3 mo", 365 to "1 yr", 1825 to "5 yr").forEach { (d, lbl) ->
                        FilterChip(selected = expiryDays == d, onClick = { expiryDays = d }, label = { Text(lbl) })
                    }
                }
                if (isNew && expiryDays > 0) {
                    FilterChip(
                        selected = addExpiryReminder,
                        onClick = { addExpiryReminder = !addExpiryReminder },
                        label = { Text("Schedule expiry reminder 7 days before") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(title.trim(), category, description.trim(), tags, expiryDays, addExpiryReminder)
                },
                enabled = title.trim().isNotEmpty()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
