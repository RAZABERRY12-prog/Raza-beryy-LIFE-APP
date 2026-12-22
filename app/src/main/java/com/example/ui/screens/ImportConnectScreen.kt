package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.core.PriorityEngine
import com.example.data.ai.ExtractedTaskDraft
import com.example.data.model.IntegrationCatalog
import com.example.data.model.IntegrationState
import com.example.data.model.IntegrationStatus
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SkyInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportConnectScreen(
    state: UnifiedScheduleUiState,
    selectedDate: String,
    onExtractText: (sourceApp: String, text: String, todayDate: String) -> Unit,
    onExtractDocumentUri: (sourceApp: String, uri: Uri, todayDate: String) -> Unit,
    onConfirmDraft: (ExtractedTaskDraft, String) -> Unit,
    onConfirmAllValid: (String) -> Unit,
    onDismissDraft: (ExtractedTaskDraft) -> Unit,
    onClearPendingShared: () -> Unit,
    onOpenVaultWithShared: (() -> Unit)? = null,
    onUseAlternative: (String) -> Unit,
    onDisconnectIntegration: (String) -> Unit,
    onSyncIcsUrl: (url: String, todayDate: String) -> Unit = { _, _ -> },
    onClearIcsUrl: () -> Unit = {},
    onStartOAuthConnect: (providerKey: String) -> Unit = {},
    onSyncConnectedProvider: (providerKey: String, todayDate: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var sourceLabel by remember { mutableStateOf("TIMETABLE_DOC") }
    var rawText by remember { mutableStateOf("") }
    var icsFeedInput by remember(state.savedIcsFeedUrl) { mutableStateOf(state.savedIcsFeedUrl) }

    LaunchedEffect(state.pendingSharedText) {
        if (state.pendingSharedText.isNotBlank()) {
            rawText = state.pendingSharedText
            sourceLabel = "WHATSAPP_SHARE"
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onExtractDocumentUri(sourceLabel, uri, selectedDate)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onExtractDocumentUri("SCREENSHOT_OCR", uri, selectedDate)
        }
    }

    val sourceOptions = remember {
        listOf(
            "TIMETABLE_DOC" to "Timetable",
            "EXAM_SCHEDULE" to "Exams",
            "WHATSAPP_SHARE" to "WhatsApp Share",
            "EMAIL_TEXT" to "Email",
            "PORTAL_COPY" to "Portal"
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("import_connect_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            SectionCard(
                title = "Upload Timetable & Exam Docs",
                subtitle = "PDF, JPG, PNG, Excel/CSV, Word text, screenshots & handwritten photos",
                icon = Icons.Default.UploadFile,
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    "Choose source tag before uploading or pasting:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sourceOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = sourceLabel == key,
                            onClick = { sourceLabel = key },
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("source_chip_$key")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/*",
                                    "text/calendar",
                                    "text/csv",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_doc_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick File", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_photo_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Screenshot", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Paste announcement, WhatsApp message, email or CSV text") },
                    placeholder = { Text("e.g. DBMS Internal Exam next Monday 10:00 AM Room 204") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_paste_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            onExtractText(sourceLabel, rawText, selectedDate)
                            if (state.pendingSharedText.isNotBlank()) onClearPendingShared()
                        },
                        enabled = !state.isExtracting && rawText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("extract_tasks_button")
                    ) {
                        if (state.isExtracting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Extracting...")
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Extract Tasks")
                        }
                    }
                    if (state.pendingSharedText.isNotBlank() && onOpenVaultWithShared != null) {
                        OutlinedButton(
                            onClick = onOpenVaultWithShared,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("save_shared_to_vault_button")
                        ) {
                            Text("To Vault")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Uses Android Photo Picker & SAF (zero broad storage permissions). Uncertain items always require your confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.pendingDrafts.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Extracted Draft Verification (${state.pendingDrafts.size})",
                    subtitle = "Confirm accurate items • Flagged or duplicate items need manual check",
                    icon = Icons.Default.CheckCircle,
                    accentColor = MintSuccess,
                    actionLabel = "Confirm Safe",
                    onActionClick = { onConfirmAllValid(selectedDate) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.pendingDrafts.forEachIndexed { idx, draft ->
                            val dupKey = PriorityEngine.buildDuplicateKey(draft.title, draft.deadlineDate, draft.deadlineTime)
                            val isDuplicate = dupKey in state.duplicateWarnings
                            DraftVerificationCard(
                                draft = draft,
                                index = idx,
                                isDuplicate = isDuplicate,
                                onConfirm = { onConfirmDraft(draft, selectedDate) },
                                onDismiss = { onDismissDraft(draft) }
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Live University & Calendar Sync (.ics)",
                subtitle = "Works instantly with ANY university portal, Canvas, Moodle, Blackboard, Outlook, Google or Apple Calendar",
                icon = Icons.Default.Sync,
                accentColor = MintSuccess
            ) {
                Text(
                    "Paste your public/secret calendar subscription URL (https:// or webcal://). Zero OAuth developer setup required — events download directly over HTTPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = icsFeedInput,
                    onValueChange = { icsFeedInput = it },
                    label = { Text("Calendar Feed URL (.ics)") },
                    placeholder = { Text("https://portal.university.edu/timetable.ics") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ics_feed_url_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSyncIcsUrl(icsFeedInput, selectedDate) },
                        enabled = !state.isExtracting && icsFeedInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sync_ics_feed_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Live Feed", maxLines = 1)
                    }
                    if (state.savedIcsFeedUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = onClearIcsUrl,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_ics_feed_button")
                        ) {
                            Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Universal Integration Centre",
                subtitle = "Honest connection status — no fake links or hidden scraping",
                icon = Icons.Default.AddLink,
                accentColor = SkyInfo
            ) {
                Text(
                    "External OAuth providers remain clearly marked Disconnected until authorized with your app's OAuth 2.0 PKCE Client ID (redirect: razaberry://oauth/callback). WhatsApp encryption is never bypassed — share message text or screenshots directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(state.integrations, key = { it.providerKey }) { item ->
            IntegrationProviderCard(
                integration = item,
                onConnectLive = { onStartOAuthConnect(item.providerKey) },
                onSyncNow = { onSyncConnectedProvider(item.providerKey, selectedDate) },
                onUseAlternative = { onUseAlternative(item.providerKey) },
                onDisconnect = { onDisconnectIntegration(item.providerKey) }
            )
        }

        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
private fun DraftVerificationCard(
    draft: ExtractedTaskDraft,
    index: Int,
    isDuplicate: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val borderColor = when {
        isDuplicate -> RedStatus
        draft.uncertain -> AmberStatus
        else -> MintSuccess
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("extracted_draft_card_$index"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    draft.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = if (draft.isFixed) "FIXED" else draft.category,
                    color = if (draft.isFixed) RedStatus else SkyInfo
                )
            }
            Text(
                buildString {
                    if (draft.subject.isNotBlank()) append("${draft.subject} • ")
                    append("Due: ${draft.deadlineDate.ifBlank { "Needs date" }} ${draft.deadlineTime}")
                    append(" • ~${draft.estimatedMinutes}m")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isDuplicate || draft.uncertain || draft.confidenceNote.isNotBlank()) {
                Surface(
                    color = borderColor.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = borderColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                isDuplicate -> "Possible duplicate already in your schedule."
                                draft.confidenceNote.isNotBlank() -> draft.confidenceNote
                                else -> "Uncertain date/time — verify before confirming."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dismiss_draft_$index")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Dismiss")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onConfirm,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_draft_$index")
                ) {
                    Text(if (isDuplicate) "Add Anyway" else "Confirm")
                }
            }
        }
    }
}

@Composable
private fun IntegrationProviderCard(
    integration: IntegrationState,
    onConnectLive: () -> Unit,
    onSyncNow: () -> Unit,
    onUseAlternative: () -> Unit,
    onDisconnect: () -> Unit
) {
    val catalogEntry = remember(integration.providerKey) {
        IntegrationCatalog.providers.firstOrNull { it.providerKey == integration.providerKey }
    }
    val statusEnum = remember(integration.status) {
        runCatching { IntegrationStatus.valueOf(integration.status) }.getOrDefault(IntegrationStatus.DISCONNECTED)
    }
    val badgeColor = when (statusEnum) {
        IntegrationStatus.CONNECTED -> MintSuccess
        IntegrationStatus.UNAVAILABLE_ALTERNATIVE -> SkyInfo
        IntegrationStatus.CONNECTING -> AmberStatus
        IntegrationStatus.PERMISSION_DENIED, IntegrationStatus.ERROR -> RedStatus
        IntegrationStatus.DISCONNECTED -> AmberStatus
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("integration_card_${integration.providerKey}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (statusEnum == IntegrationStatus.CONNECTED) Icons.Default.CheckCircle else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        integration.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                StatusPill(statusEnum.label, badgeColor)
            }
            if (catalogEntry != null) {
                Text(
                    catalogEntry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                integration.statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (integration.lastSyncedIso.isNotBlank()) {
                Text(
                    "Last synced: ${integration.lastSyncedIso.take(19).replace('T', ' ')} UTC • ${integration.itemsImported} item(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (statusEnum == IntegrationStatus.CONNECTED) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sync_${integration.providerKey}")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync Now")
                    }
                    TextButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("disconnect_${integration.providerKey}")
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Disconnect")
                    }
                } else {
                    if (integration.authMethod == "OAUTH_2") {
                        Button(
                            onClick = onConnectLive,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("connect_${integration.providerKey}")
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Connect Live")
                        }
                    }
                    OutlinedButton(
                        onClick = onUseAlternative,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("setup_provider_${integration.providerKey}")
                    ) {
                        Text(
                            when (integration.authMethod) {
                                "ANDROID_SHARE" -> "How to Share"
                                "DOC_IMPORT", "ICS_FEED" -> "Use .ics / File"
                                else -> "Import Alternative"
                            }
                        )
                    }
                }
            }
        }
    }
}
