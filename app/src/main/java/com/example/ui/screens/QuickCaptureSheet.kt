package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.model.QuickCaptureType
import com.example.data.offline.LocalCaptureEntity
import com.example.data.offline.SyncStatusKind
import com.example.data.offline.SyncStatusSnapshot
import com.example.ui.QuickCaptureUiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus

@Composable
fun SyncStatusBanner(
    status: SyncStatusSnapshot,
    onRetrySync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = status.kind != SyncStatusKind.SYNCED || status.pendingCount > 0 || status.conflictCount > 0
    AnimatedVisibility(visible = visible, modifier = modifier) {
        val (accent, icon, message) = when (status.kind) {
            SyncStatusKind.OFFLINE -> Triple(
                AmberStatus,
                Icons.Default.CloudOff,
                if (status.pendingCount > 0) "Offline — ${status.pendingCount} edit(s) queued safely"
                else "Offline — showing cached local data"
            )
            SyncStatusKind.SYNCING -> Triple(
                BrightAmber,
                Icons.Default.CloudSync,
                "Syncing ${status.pendingCount} pending change(s)..."
            )
            SyncStatusKind.CONFLICT -> Triple(
                RedStatus,
                Icons.Default.SyncProblem,
                "${status.conflictCount} multi-device conflict(s) preserved for review"
            )
            SyncStatusKind.FAILED -> Triple(
                RedStatus,
                Icons.Default.ErrorOutline,
                status.lastError?.take(60) ?: "Sync paused after temporary error"
            )
            SyncStatusKind.SYNCED -> Triple(
                MintSuccess,
                Icons.Default.CloudDone,
                "All changes synced"
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("sync_status_banner"),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            shape = MaterialTheme.shapes.small
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = message,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (status.kind == SyncStatusKind.FAILED || status.pendingCount > 0) {
                    TextButton(
                        onClick = onRetrySync,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sync_retry_button")
                    ) {
                        Text("Retry", color = accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickCaptureBottomSheet(
    state: QuickCaptureUiState,
    defaultDate: String,
    onDismiss: () -> Unit,
    onTextChangedForRoute: (String, String) -> Unit,
    onRequestAiRoute: (String, String) -> Unit,
    onConfirmSave: (
        type: QuickCaptureType,
        rawText: String,
        targetModule: String,
        category: String,
        suggestedDate: String,
        amountInr: Double?,
        attachmentUri: String
    ) -> Unit,
    onVoiceUnavailable: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        QuickCaptureFormContent(
            state = state,
            defaultDate = defaultDate,
            onDismiss = onDismiss,
            onTextChangedForRoute = onTextChangedForRoute,
            onRequestAiRoute = onRequestAiRoute,
            onConfirmSave = onConfirmSave,
            onVoiceUnavailable = onVoiceUnavailable
        )
    }
}

@Composable
fun QuickCaptureFormContent(
    state: QuickCaptureUiState,
    defaultDate: String,
    onDismiss: () -> Unit,
    onTextChangedForRoute: (String, String) -> Unit,
    onRequestAiRoute: (String, String) -> Unit,
    onConfirmSave: (
        type: QuickCaptureType,
        rawText: String,
        targetModule: String,
        category: String,
        suggestedDate: String,
        amountInr: Double?,
        attachmentUri: String
    ) -> Unit,
    onVoiceUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var rawText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(state.suggestion.captureType) }
    var targetModule by remember { mutableStateOf(state.suggestion.targetModule) }
    var category by remember { mutableStateOf(state.suggestion.category) }
    var suggestedDate by remember { mutableStateOf(defaultDate) }
    var amountText by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf("") }
    var userOverrodeType by remember { mutableStateOf(false) }

    LaunchedEffect(state.suggestion) {
        if (!userOverrodeType) {
            selectedType = state.suggestion.captureType
            targetModule = state.suggestion.targetModule
            category = state.suggestion.category
            suggestedDate = state.suggestion.suggestedDate.ifBlank { defaultDate }
            state.suggestion.amountInr?.let { amt ->
                amountText = if (amt % 1.0 == 0.0) amt.toInt().toString() else amt.toString()
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                rawText = if (rawText.isBlank()) spoken else "$rawText $spoken"
                userOverrodeType = false
                onTextChangedForRoute(rawText, defaultDate)
            }
        }
    }

    // Zero-permission SAF document picker (Play Policy compliant)
    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachmentUri = uri.toString()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Quick Capture",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Under 15s capture — confirm destination before saving",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                text = if (state.syncStatus.isOnline) "Online" else "Offline Queue",
                color = if (state.syncStatus.isOnline) MintSuccess else AmberStatus
            )
        }

        // 8 capture types row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickCaptureType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = {
                        userOverrodeType = true
                        selectedType = type
                        targetModule = type.defaultModule
                        category = type.defaultCategory
                    },
                    label = { Text(type.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("capture_type_${type.name.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = rawText,
            onValueChange = {
                rawText = it
                userOverrodeType = false
                onTextChangedForRoute(it, defaultDate)
            },
            label = { Text("Capture task, note, idea, expense...") },
            placeholder = { Text("e.g. Paid ₹180 lunch at canteen or Revise OS paging") },
            minLines = 2,
            maxLines = 4,
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your quick capture")
                                }
                                voiceLauncher.launch(intent)
                            }.onFailure {
                                onVoiceUnavailable("Voice input is not available on this device.")
                            }
                        },
                        modifier = Modifier.testTag("capture_voice_button")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice to text capture")
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                attachmentLauncher.launch(arrayOf("application/pdf", "image/*", "text/plain", "text/csv"))
                            }.onFailure {
                                onVoiceUnavailable("Document picker is unavailable on this device.")
                            }
                        },
                        modifier = Modifier.testTag("capture_attach_button")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach file")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_capture_input")
        )

        if (attachmentUri.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Attached: ${attachmentUri.substringAfterLast('/')}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { attachmentUri = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Interpreted destination preview & manual override
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Preview Destination: $targetModule",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusPill(state.suggestion.source, BrightAmber)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = suggestedDate,
                        onValueChange = { suggestedDate = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (selectedType == QuickCaptureType.EXPENSE) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (₹ INR)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capture_amount_input")
                    )
                }

                OutlinedButton(
                    onClick = {
                        userOverrodeType = false
                        onRequestAiRoute(rawText, defaultDate)
                    },
                    enabled = rawText.isNotBlank() && !state.isClassifying,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("capture_ai_route_button")
                ) {
                    if (state.isClassifying) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isClassifying) "Classifying..." else "AI Suggest Route")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val amt = amountText.trim().toDoubleOrNull()
                    onConfirmSave(selectedType, rawText, targetModule, category, suggestedDate, amt, attachmentUri)
                },
                enabled = rawText.isNotBlank() && !state.isSaving,
                modifier = Modifier
                    .weight(2f)
                    .heightIn(min = 48.dp)
                    .testTag("quick_capture_save_button")
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Confirm & Save")
            }
        }

        if (state.recentCaptures.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Recent Captures",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.recentCaptures.take(3).forEach { cap: LocalCaptureEntity ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${cap.captureType}: ${cap.rawText}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (cap.syncState == "SYNCED") "Synced" else "Queued",
                        color = if (cap.syncState == "SYNCED") MintSuccess else AmberStatus
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
