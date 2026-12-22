package tech.krvnium.campusbrain.ui.attendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import tech.krvnium.campusbrain.domain.attendance.AttendanceRecordItem
import tech.krvnium.campusbrain.domain.attendance.AttendanceRecordStatus
import tech.krvnium.campusbrain.domain.attendance.AttendanceStatus
import tech.krvnium.campusbrain.domain.attendance.SubjectSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(contentPadding: PaddingValues) {
    val viewModel: AttendanceViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsState()
    var subjectDialog by remember { mutableStateOf<SubjectSummary?>(null) }
    var showAddSubject by remember { mutableStateOf(false) }
    var detailSubjectId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        floatingActionButton = {
            if (state.subjects.isNotEmpty()) {
                FloatingActionButton(onClick = { showAddSubject = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add subject")
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Text("Attendance", style = MaterialTheme.typography.headlineMedium)

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading attendance…")
                }
            } else if (state.subjects.isEmpty()) {
                EmptyAttendanceState(onAddSubject = { showAddSubject = true })
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 0.dp, top = 12.dp, end = 0.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.subjects, key = { it.id }) { subject ->
                        SubjectCard(
                            subject = subject,
                            onOpen = {
                                viewModel.selectSubject(subject.id)
                                detailSubjectId = subject.id
                            },
                            onEdit = { subjectDialog = subject },
                            onDelete = { viewModel.deleteSubject(subject.id) },
                            onAttended = {
                                viewModel.quickAddAttended(subject.id, System.currentTimeMillis())
                            },
                            onMissed = {
                                viewModel.quickAddMissed(subject.id, System.currentTimeMillis())
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddSubject) {
        SubjectDialog(
            subject = null,
            onDismiss = { showAddSubject = false },
            onConfirm = { name, target ->
                viewModel.addSubject(name, target)
                showAddSubject = false
            },
        )
    }

    if (subjectDialog != null) {
        SubjectDialog(
            subject = subjectDialog,
            onDismiss = { subjectDialog = null },
            onConfirm = { name, target ->
                subjectDialog?.let { viewModel.updateSubject(it.id, name, target) }
                subjectDialog = null
            },
        )
    }

    detailSubjectId?.let { id ->
        val subject = state.subjects.firstOrNull { it.id == id } ?: return
        AttendanceDetailSheet(
            subject = subject,
            state = state,
            onDismiss = { detailSubjectId = null },
            onWhatIfChange = viewModel::setWhatIf,
            onUpdateRecord = viewModel::updateRecord,
            onDeleteRecord = viewModel::deleteRecord,
        )
    }
}

@Composable
private fun EmptyAttendanceState(onAddSubject: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.Assessment, contentDescription = null)
            Text("No subjects added yet", style = MaterialTheme.typography.titleMedium)
            Text("Add subjects and class records to track attendance.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onAddSubject) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Add Subject")
            }
        }
    }
}

@Composable
private fun SubjectCard(
    subject: SubjectSummary,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAttended: () -> Unit,
    onMissed: () -> Unit,
) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(subject.name, style = MaterialTheme.typography.titleMedium)
                    Text("${subject.summary.attended}/${subject.summary.totalHeld} held classes")
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit subject") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete subject") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(String.format(Locale.US, "%.1f%%", subject.summary.percentage), style = MaterialTheme.typography.titleLarge)
                StatusBadge(subject.summary.status)
            }
            LinearProgressIndicator(
                progress = { (subject.summary.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )

            val recoveryText = if (subject.summary.classesNeeded > 0) {
                "Need ${subject.summary.classesNeeded} consecutive attended to recover"
            } else {
                "Safe to miss ${subject.summary.safeToMiss}"
            }
            Text(recoveryText, style = MaterialTheme.typography.bodyMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAttended, modifier = Modifier.weight(1f)) { Text("+ Attended") }
                OutlinedButton(onClick = onMissed, modifier = Modifier.weight(1f)) { Text("+ Missed") }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: AttendanceStatus) {
    AssistChip(onClick = {}, label = { Text(status.name) })
}

@Composable
private fun SubjectDialog(
    subject: SubjectSummary?,
    onDismiss: () -> Unit,
    onConfirm: (String, Double) -> Unit,
) {
    var name by remember(subject) { mutableStateOf(subject?.name.orEmpty()) }
    var targetText by remember(subject) { mutableStateOf(subject?.target?.let { "%.1f".format(Locale.US, it) } ?: "75") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (subject == null) "Add Subject" else "Edit Subject") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject name") }, singleLine = true)
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Attendance target (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && targetText.toDoubleOrNull() != null,
                onClick = {
                    val target = targetText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 75.0
                    onConfirm(name.trim(), target)
                },
            ) { Text(if (subject == null) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceDetailSheet(
    subject: SubjectSummary,
    state: AttendanceUiState,
    onDismiss: () -> Unit,
    onWhatIfChange: (Int, Int) -> Unit,
    onUpdateRecord: (Long, Long, AttendanceRecordStatus, Long) -> Unit,
    onDeleteRecord: (Long) -> Unit,
) {
    var editingRecord by remember { mutableStateOf<AttendanceRecordItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(subject.name, style = MaterialTheme.typography.headlineSmall)
            Text("What-if projection", style = MaterialTheme.typography.titleMedium)

            Text("Attend next ${state.whatIfAttending}")
            Slider(
                value = state.whatIfAttending.toFloat(),
                onValueChange = { onWhatIfChange(it.toInt(), state.whatIfMissing) },
                valueRange = 0f..20f,
                steps = 19,
            )
            Text("Miss next ${state.whatIfMissing}")
            Slider(
                value = state.whatIfMissing.toFloat(),
                onValueChange = { onWhatIfChange(state.whatIfAttending, it.toInt()) },
                valueRange = 0f..20f,
                steps = 19,
            )

            state.projectedPercentage?.let {
                Text(String.format(Locale.US, "Projected attendance: %.1f%%", it), style = MaterialTheme.typography.titleMedium)
            }

            Text("Class history", style = MaterialTheme.typography.titleMedium)
            if (state.records.isEmpty()) {
                Text("No class records yet.")
            } else {
                state.records.sortedByDescending { it.classDateEpoch }.forEach { record ->
                    RecordRow(record = record, onEdit = { editingRecord = record }, onDelete = { onDeleteRecord(record.id) })
                }
            }

            Text(
                "Attendance records are stored locally and are not synced from official college portals.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (editingRecord != null) {
        RecordEditDialog(
            record = editingRecord!!,
            onDismiss = { editingRecord = null },
            onConfirm = { status, dateEpoch ->
                onUpdateRecord(editingRecord!!.id, editingRecord!!.subjectId, status, dateEpoch)
                editingRecord = null
            },
        )
    }
}

@Composable
private fun RecordRow(record: AttendanceRecordItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(record.status.name)
            Text(formatDate(record.classDateEpoch), style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit record") }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete record") }
    }
}

@Composable
private fun RecordEditDialog(
    record: AttendanceRecordItem,
    onDismiss: () -> Unit,
    onConfirm: (AttendanceRecordStatus, Long) -> Unit,
) {
    var status by remember(record) { mutableStateOf(record.status) }
    var dateText by remember(record) { mutableStateOf(formatDate(record.classDateEpoch)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit class record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AttendanceRecordStatus.entries.forEach { option ->
                    OutlinedButton(
                        onClick = { status = option },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(option.name + if (status == option) " ✓" else "") }
                }
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date (display only)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(status, record.classDateEpoch) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatDate(epochMillis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
    return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(formatter)
}
