package tech.krvnium.campusbrain.ui.chat

import android.app.DatePickerDialog
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Calendar
import org.koin.androidx.compose.koinViewModel
import tech.krvnium.campusbrain.domain.ai.AiError
import tech.krvnium.campusbrain.domain.ai.CandidateDeadline
import tech.krvnium.campusbrain.domain.ai.ChatCitation
import tech.krvnium.campusbrain.domain.planner.ReminderPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    contentPadding: PaddingValues,
    onOpenSettings: () -> Unit,
    onOpenInbox: () -> Unit,
    viewModel: ChatViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .imePadding(),
    ) {
        TopAppBar(
            title = { Column { Text("Campus AI"); Text(state.selectedModelId, style = MaterialTheme.typography.labelSmall) } },
            actions = {
                IconButton(onClick = viewModel::clearChat) {
                    Icon(Icons.Default.ClearAll, contentDescription = "Clear chat")
                }
            },
        )

        if (!state.isKeyConfigured) {
            StatusBanner(
                text = "No API key is configured.",
                actionLabel = "Open Settings",
                onAction = onOpenSettings,
            )
        }

        if (state.dailyLimitReached) {
            val resetText = state.dailyLimitResetEpoch?.let { epoch ->
                val time = Instant.ofEpochMilli(epoch).atZone(ZoneOffset.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
                "Reset: $time"
            }
            StatusBanner(
                text = "Daily limit reached. ${resetText?.plus(". ") ?: ""}Failed attempts also count toward OpenRouter's free daily cap.",
                actionLabel = "Open Settings",
                onAction = onOpenSettings,
                emphasized = true,
            )
        }

        state.error?.let { error ->
            if (error !is AiError.DailyLimitReached) {
                AiErrorCard(error = error, state = state, viewModel = viewModel, onOpenSettings = onOpenSettings, onOpenInbox = onOpenInbox)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.messages.isEmpty()) {
                item { EmptyChat(onPrompt = { prompt -> draft = prompt }) }
            }
            items(state.messages, key = { it.id }) { message ->
                when (message) {
                    is UserMessage -> UserMessageCard(message.text)
                    is AssistantMessage -> AssistantMessageCard(
                        message = message,
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
            if (state.isLoading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Thinking…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    placeholder = { Text("Ask about your documents") },
                    maxLines = 4,
                )
                IconButton(
                    onClick = {
                        viewModel.sendQuestion(draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank() && !state.isLoading && !state.dailyLimitReached,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }

    state.selectedCitationPreview?.let { preview ->
        CitationBottomSheet(preview = preview, onDismiss = viewModel::closeCitation)
    }
}

@Composable
private fun StatusBanner(text: String, actionLabel: String, onAction: () -> Unit, emphasized: Boolean = false) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        color = if (emphasized) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun AiErrorCard(error: AiError, state: ChatUiState, viewModel: ChatViewModel, onOpenSettings: () -> Unit, onOpenInbox: () -> Unit) {
    val (message, actionLabel, onAction) = when (error) {
        is AiError.NoDocumentsIndexed -> Triple("Import a PDF in Inbox first", "Go to Inbox", onOpenInbox)
        is AiError.InvalidApiKey -> Triple("The API key is invalid. Update your OpenRouter key.", "Open Settings", onOpenSettings)
        is AiError.CreditsExhausted -> Triple("OpenRouter credits are exhausted. Add credits or switch the model/key.", "Open Settings", onOpenSettings)
        is AiError.MinuteRateLimited -> Triple(error.message, "Retry", viewModel::retryLastFailedQuestion)
        is AiError.UpstreamBusy -> Triple(error.message, "Retry", viewModel::retryLastFailedQuestion)
        is AiError.NetworkError -> Triple(error.message, "Retry", viewModel::retryLastFailedQuestion)
        is AiError.UnknownError -> Triple(error.message, "Retry", viewModel::retryLastFailedQuestion)
        is AiError.DailyLimitReached -> return
    }
    StatusBanner(text = message, actionLabel = actionLabel, onAction = onAction)
}

@Composable
private fun EmptyChat(onPrompt: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 24.dp)) {
        Text("What can I help with?", style = MaterialTheme.typography.titleMedium)
        listOf(
            "When is my next exam?",
            "Summarize important dates from my notices",
            "Explain the syllabus topics",
        ).forEach { prompt ->
            AssistChip(onClick = { onPrompt(prompt) }, label = { Text(prompt) })
        }
    }
}

@Composable
private fun UserMessageCard(text: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(0.82f),
        ) {
            Text(text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AssistantMessageCard(message: AssistantMessage, state: ChatUiState, viewModel: ChatViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.large,
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Markdown(
                    content = message.answerText,
                    colors = markdownColor(text = MaterialTheme.colorScheme.onSurfaceVariant),
                )
                if (message.isLocalGuardrailMessage && !message.askAnywayUsed) {
                    OutlinedButton(
                        onClick = { viewModel.askAnyway(message.id.toString()) },
                        enabled = !state.isLoading && !state.dailyLimitReached,
                    ) {
                        Text("Ask anyway (uses 1 AI request)")
                    }
                }
                if (!message.isLocalGuardrailMessage) {
                    Text(
                        "AI-generated · retrieved context: ${message.citations.size} chunks · ${message.modelId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                message.citations.forEach { citation ->
                    AssistChip(
                        onClick = { viewModel.openCitation(citation) },
                        label = { Text("[${citation.documentTitle}, p. ${citation.pageNumber}]") },
                    )
                }
            }
        }

        message.candidateDeadlines.forEach { card ->
            CandidateDeadlineCard(card = card, state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun CandidateDeadlineCard(card: CandidateDeadlineCardState, state: ChatUiState, viewModel: ChatViewModel) {
    var showConfirmDialog by remember(card.candidate) { mutableStateOf(false) }
    val candidate = card.candidate
    val ambiguous = candidate.isAmbiguous || candidate.isoDateOrNull == null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Candidate Deadline", style = MaterialTheme.typography.labelLarge)
            Text(candidate.title, style = MaterialTheme.typography.titleMedium)
            Text("Exact date wording: ${candidate.rawDateText}", style = MaterialTheme.typography.bodySmall)
            Text(
                "Source: ${candidate.sourceDocument}${candidate.pageNumber?.let { " · p. $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (ambiguous) {
                FilterChip(selected = false, onClick = {}, enabled = false, label = { Text("Ambiguous date — verify") })
            }

            if (card.saveStatus == CandidateSaveStatus.NOT_SAVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showConfirmDialog = true }) { Text("Review & Confirm") }
                    OutlinedButton(onClick = { viewModel.saveCandidateToReviewQueue(candidate) }) { Text("Send to Needs Review") }
                }
            } else {
                AssistChip(onClick = {}, enabled = false, label = { Text("Saved to Planner") })
            }

            state.candidateActionError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (state.potentialDuplicateTaskIds.isNotEmpty()) {
                Text("Potential duplicate deadline(s) found in Planner.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (showConfirmDialog) {
        CandidateConfirmDialog(
            candidate = candidate,
            hasPotentialDuplicate = state.potentialDuplicateTaskIds.isNotEmpty(),
            onDismiss = { showConfirmDialog = false },
            onConfirm = { title, epoch, reminder ->
                viewModel.confirmCandidateDeadline(candidate, title, epoch, reminder)
                showConfirmDialog = false
            },
        )
    }
}

@Composable
private fun CandidateConfirmDialog(
    candidate: CandidateDeadline,
    hasPotentialDuplicate: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Long?, ReminderPreference) -> Unit,
) {
    val context = LocalContext.current
    var title by remember(candidate) { mutableStateOf(candidate.title) }
    var dueEpoch by remember(candidate) {
        mutableStateOf(candidate.isoDateOrNull?.let { runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull() })
    }
    var reminder by remember(candidate) { mutableStateOf(ReminderPreference.NONE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review deadline") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                Text("Original wording: ${candidate.rawDateText}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    val initial = Calendar.getInstance().apply { dueEpoch?.let { timeInMillis = it } }
                    DatePickerDialog(context, { _, year, month, day ->
                        dueEpoch = LocalDate.of(year, month + 1, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).show()
                }) {
                    Text(dueEpoch?.let { formatEpochDate(it) } ?: "Choose date")
                }
                Text("Reminder", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderPreference.entries.forEach { preference ->
                        FilterChip(
                            selected = reminder == preference,
                            onClick = { reminder = preference },
                            label = { Text(preference.label) },
                        )
                    }
                }
                if (hasPotentialDuplicate) {
                    Text("Potential duplicate found in Planner.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(title, dueEpoch, reminder) }) { Text("Confirm") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CitationBottomSheet(preview: CitationPreview, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("${preview.citation.documentTitle} · p. ${preview.citation.pageNumber}", style = MaterialTheme.typography.titleMedium)
            when {
                preview.isLoading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Loading extracted text…")
                }
                preview.errorMessage != null -> Text(preview.errorMessage, color = MaterialTheme.colorScheme.error)
                preview.pageText != null -> Text(preview.pageText)
            }
        }
    }
}

private fun formatEpochDate(epoch: Long): String =
    Instant.ofEpochMilli(epoch).atZone(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
