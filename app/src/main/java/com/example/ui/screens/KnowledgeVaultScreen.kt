package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.VaultFlashcardDraft
import com.example.data.model.VaultItem
import com.example.data.model.VaultItemType
import com.example.ui.Phase3UiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine

@Composable
fun KnowledgeVaultScreen(
    state: Phase3UiState,
    selectedDate: String,
    onCreateFolder: (String, String) -> Unit,
    onSaveNote: (VaultItem) -> Unit,
    onToggleFavorite: (VaultItem) -> Unit,
    onDeleteNote: (String) -> Unit,
    onToggleSelectForAi: (String) -> Unit,
    onAskAiAssistant: (String, String) -> Unit,
    onConvertFlashcard: (VaultFlashcardDraft) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var activeFolderId by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("Newest") }

    var folderNameInput by remember { mutableStateOf("") }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var noteTags by remember { mutableStateOf("") }
    var noteType by remember { mutableStateOf(VaultItemType.NOTE) }
    var linkedDomain by remember { mutableStateOf("SUBJECT") }
    var attachedUri by remember { mutableStateOf("") }
    var aiQuestion by remember { mutableStateOf("") }

    LaunchedEffect(state.pendingSharedVaultText) {
        if (!state.pendingSharedVaultText.isNullOrBlank()) {
            noteContent = state.pendingSharedVaultText
            noteTitle = state.pendingSharedVaultText.take(40)
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachedUri = uri.toString()
            if (noteTitle.isBlank()) noteTitle = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Doc"
        }
    }

    val filteredItems = remember(state.vaultItems, search, activeFolderId, favoritesOnly, sortMode) {
        state.vaultItems
            .filter { item ->
                (activeFolderId.isBlank() || item.folderId == activeFolderId) &&
                    (!favoritesOnly || item.favorite) &&
                    (search.isBlank() || item.title.contains(search, true) || item.content.contains(search, true) || item.tags.contains(search, true))
            }
            .let { list ->
                if (sortMode == "Title") list.sortedBy { it.title.lowercase() }
                else list.sortedByDescending { it.date }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard(
            title = "Knowledge Vault — Private Library",
            subtitle = "Encrypted offline • Never exposed to Connect or Community",
            icon = Icons.Default.Lock,
            accentColor = MintSuccess
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search titles, tags, notes...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeFolderId.isBlank(),
                    onClick = { activeFolderId = "" },
                    label = { Text("All Folders") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly },
                    label = { Text("Favorites") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = sortMode == "Title",
                    onClick = { sortMode = if (sortMode == "Title") "Newest" else "Title" },
                    label = { Text("Sort: $sortMode") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                state.vaultFolders.forEach { f ->
                    FilterChip(
                        selected = activeFolderId == f.id,
                        onClick = { activeFolderId = f.id },
                        leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(f.name) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = folderNameInput,
                    onValueChange = { folderNameInput = it },
                    label = { Text("New folder (nested in selected)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        onCreateFolder(folderNameInput, activeFolderId)
                        folderNameInput = ""
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Add")
                }
            }
        }

        SectionCard("Add Note or Import Document", "PDF, DOCX, TXT, CSV, Images via zero-permission SAF") {
            OutlinedTextField(
                value = noteTitle,
                onValueChange = { noteTitle = it },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth().testTag("vault_note_title")
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(VaultItemType.NOTE, VaultItemType.ACADEMIC, VaultItemType.PROGRAMMING, VaultItemType.FINANCE, VaultItemType.BUSINESS_IDEA, VaultItemType.READING).forEach { t ->
                    FilterChip(
                        selected = noteType == t,
                        onClick = { noteType = t },
                        label = { Text(t.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("SUBJECT", "SKILL", "PROJECT", "RESOLUTION", "HABIT", "READING").forEach { dom ->
                    FilterChip(
                        selected = linkedDomain == dom,
                        onClick = { linkedDomain = dom },
                        label = { Text("Link: $dom") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = noteContent,
                onValueChange = { noteContent = it },
                label = { Text("Content / Summary") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("vault_note_content")
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = noteTags,
                onValueChange = { noteTags = it },
                label = { Text("Tags (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            docPicker.launch(arrayOf("application/pdf", "text/*", "image/*", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (attachedUri.isBlank()) "Import File" else "File Attached")
                }
                Button(
                    onClick = {
                        onSaveNote(
                            VaultItem(
                                folderId = activeFolderId,
                                title = noteTitle,
                                itemType = noteType.name,
                                content = noteContent,
                                localUriRef = attachedUri,
                                tags = noteTags,
                                linkedDomain = linkedDomain,
                                date = selectedDate
                            )
                        )
                        noteTitle = ""
                        noteContent = ""
                        noteTags = ""
                        attachedUri = ""
                    },
                    enabled = noteTitle.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vault_save_button")
                ) {
                    Text("Save Privately")
                }
            }
        }

        // Scoped AI Knowledge Assistant (strictly authorized selection only!)
        SectionCard(
            title = "AI Knowledge Assistant (${state.selectedVaultIds.size} Authorized)",
            subtitle = "Checks ONLY selected notes • Separates doc facts vs explanations",
            icon = Icons.Default.AutoAwesome,
            accentColor = SignatureTangerine
        ) {
            OutlinedTextField(
                value = aiQuestion,
                onValueChange = { aiQuestion = it },
                label = { Text("Ask AI to summarise, explain, link notes or make flashcards") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onAskAiAssistant("Summarise & Flashcards", aiQuestion) },
                    enabled = state.selectedVaultIds.isNotEmpty() && !state.isVaultAiLoading,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    if (state.isVaultAiLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Analyse Selected")
                }
            }
            val resp = state.vaultAiResponse
            if (resp != null) {
                Spacer(Modifier.height(10.dp))
                Text("Document-Derived Facts:", style = MaterialTheme.typography.labelLarge, color = MintSuccess)
                resp.documentFacts.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(6.dp))
                Text("Generated Explanation:", style = MaterialTheme.typography.labelLarge, color = BrightAmber)
                Text(resp.generatedExplanations, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(6.dp))
                Text("Sources Cited: ${resp.sourceCitations.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                if (resp.flashcards.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Generated Flashcards (1-tap SM-2):", style = MaterialTheme.typography.labelLarge)
                    resp.flashcards.forEach { fc ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fc.front, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(fc.back, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onConvertFlashcard(fc) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("To SM-2")
                                }
                            }
                        }
                    }
                }
            }
        }

        SectionCard("Saved Notes & Documents (${filteredItems.size})") {
            if (filteredItems.isEmpty()) {
                Text("No private Vault entries yet. Add a note or import a document above.", style = MaterialTheme.typography.bodySmall)
            } else {
                filteredItems.forEach { item ->
                    val checked = item.id in state.selectedVaultIds
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (checked) SignatureTangerine else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleSelectForAi(item.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${item.itemType} • Link: ${item.linkedDomain} • ${item.date}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrightAmber
                                )
                                if (item.content.isNotBlank()) {
                                    Text(
                                        item.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onToggleFavorite(item) }) {
                                Icon(
                                    if (item.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = BrightAmber
                                )
                            }
                            IconButton(onClick = { onDeleteNote(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete note")
                            }
                        }
                    }
                }
            }
        }
    }
}
