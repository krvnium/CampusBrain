package tech.krvnium.campusbrain.ui.planner

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import tech.krvnium.campusbrain.domain.planner.PlannerTask
import tech.krvnium.campusbrain.domain.planner.ReminderPreference
import tech.krvnium.campusbrain.domain.planner.ReminderUnit
import tech.krvnium.campusbrain.domain.planner.TaskReminder
import tech.krvnium.campusbrain.domain.planner.TaskConfirmationStatus
import tech.krvnium.campusbrain.domain.planner.TaskStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun PlannerScreen(contentPadding: PaddingValues) {
    val viewModel: PlannerViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsState()
    var editingTask by remember { mutableStateOf<PlannerTask?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showPermissionDeniedBanner by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) showPermissionDeniedBanner = true
    }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        floatingActionButton = {
            FloatingActionButton(onClick = {
                viewModel.clearDuplicateWarning()
                editingTask = null
                showTaskDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add task")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showPermissionDeniedBanner) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Reminders remain visible in-app; notification permission was denied.",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            TextButton(onClick = { showPermissionDeniedBanner = false }) { Text("Dismiss") }
                        }
                    }
                }
            }

            if (state.isLoading) {
                item { Text("Loading tasks…", style = MaterialTheme.typography.bodyLarge) }
            }

            if (state.needsReview.isNotEmpty()) {
                item {
                    Text(
                        text = "Needs Review",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(state.needsReview, key = { it.id }) { task ->
                    NeedsReviewCard(
                        task = task,
                        onConfirm = { viewModel.confirmTask(task) },
                        onEdit = {
                            editingTask = task
                            showTaskDialog = true
                        },
                        onDismiss = { viewModel.dismissTask(task) },
                    )
                }
            }

            item {
                Text(
                    text = "Upcoming Tasks",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (state.confirmedUpcomingTasks.isEmpty()) {
                item { EmptyPlannerState("No upcoming tasks") }
            } else {
                items(state.confirmedUpcomingTasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onToggleCompleted = { viewModel.toggleTaskCompletion(task) },
                        onEdit = {
                            editingTask = task
                            showTaskDialog = true
                        },
                        onDelete = { viewModel.deleteTask(task) },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Completed",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { viewModel.setShowCompletedTasks(!state.showCompletedTasks) }) {
                        Text(if (state.showCompletedTasks) "Hide" else "Show")
                    }
                }
            }

            if (state.showCompletedTasks) {
                if (state.completedTasks.isEmpty()) {
                    item { EmptyPlannerState("No completed tasks") }
                } else {
                    items(state.completedTasks, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            onToggleCompleted = { viewModel.toggleTaskCompletion(task) },
                            onEdit = {
                                editingTask = task
                                showTaskDialog = true
                            },
                            onDelete = { viewModel.deleteTask(task) },
                        )
                    }
                }
            }

            state.errorMessage?.let { message ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            task = editingTask,
            duplicateWarning = state.duplicateWarning,
            onDismiss = {
                showTaskDialog = false
                viewModel.clearDuplicateWarning()
            },
            onSave = { task, allowDuplicate ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    task.taskReminder !is TaskReminder.None &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (editingTask == null) {
                    viewModel.createTask(task, allowDuplicate)
                } else {
                    viewModel.editTask(task)
                }
                if (allowDuplicate || state.duplicateWarning == null) {
                    editingTask = null
                    showTaskDialog = false
                    viewModel.clearDuplicateWarning()
                }
            },
            onConfirmEdit = { task ->
                viewModel.editAndConfirmTask(task)
                showTaskDialog = false
            },
        )
    }
}

@Composable
private fun NeedsReviewCard(
    task: PlannerTask,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            task.rawDateText?.takeIf { it.isNotBlank() }?.let {
                Text("Original date: $it", style = MaterialTheme.typography.bodyMedium)
            }
            task.sourceReference?.takeIf { it.isNotBlank() }?.let {
                AssistChip(onClick = {}, label = { Text(it) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onConfirm) { Text("Confirm") }
                OutlinedButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: PlannerTask,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = task.status == TaskStatus.COMPLETED,
                    onCheckedChange = { onToggleCompleted() },
                )
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
            }
            task.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                task.dueDateEpoch?.let { dueDate ->
                    AssistChip(onClick = {}, label = { Text(formatDueDate(dueDate)) })
                }
                task.sourceReference?.takeIf { it.isNotBlank() }?.let {
                    AssistChip(onClick = {}, label = { Text(it) })
                }
                if (task.taskReminder !is TaskReminder.None) {
                    AssistChip(
                        onClick = {},
                        label = { Text(task.taskReminder.label()) },
                        leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPlannerState(message: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            modifier = Modifier.padding(24.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun TaskEditorDialog(
    task: PlannerTask?,
    duplicateWarning: DuplicateTaskWarning?,
    onDismiss: () -> Unit,
    onSave: (PlannerTask, Boolean) -> Unit,
    onConfirmEdit: (PlannerTask) -> Unit,
) {
    var title by remember(task) { mutableStateOf(task?.title.orEmpty()) }
    var description by remember(task) { mutableStateOf(task?.description.orEmpty()) }
    var dueDateEpoch by remember(task) { mutableStateOf(task?.dueDateEpoch) }
    var reminderSerialized by remember(task) {
        val reminder = task?.taskReminder ?: TaskReminder.None
        mutableStateOf(reminder.serialize())
    }
    var customAmount by remember(task) { mutableStateOf("1") }
    var customUnit by remember(task) { mutableStateOf(ReminderUnit.HOURS) }
    var exactReminderEpoch by remember(task) { mutableStateOf(dueDateEpoch) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (task == null) "Add Task" else "Edit Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = {
                    val initial = Calendar.getInstance().apply {
                        dueDateEpoch?.let { timeInMillis = it }
                    }
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            val date = Calendar.getInstance().apply {
                                timeInMillis = dueDateEpoch ?: System.currentTimeMillis()
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            }
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    date.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                    date.set(Calendar.MINUTE, minute)
                                    date.set(Calendar.SECOND, 0)
                                    dueDateEpoch = date.timeInMillis
                                },
                                date.get(Calendar.HOUR_OF_DAY),
                                date.get(Calendar.MINUTE),
                                false,
                            ).show()
                        },
                        initial.get(Calendar.YEAR),
                        initial.get(Calendar.MONTH),
                        initial.get(Calendar.DAY_OF_MONTH),
                    ).show()
                }) {
                    Text(dueDateEpoch?.let(::formatDueDate) ?: "Set due date and time")
                }

                Text("Reminder", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presetReminders = listOf(
                        "None" to TaskReminder.None.serialize(),
                        "15m" to TaskReminder.BeforeDue(15, ReminderUnit.MINUTES).serialize(),
                        "1h" to TaskReminder.BeforeDue(1, ReminderUnit.HOURS).serialize(),
                        "1d" to TaskReminder.BeforeDue(1, ReminderUnit.DAYS).serialize(),
                        "3d" to TaskReminder.BeforeDue(3, ReminderUnit.DAYS).serialize(),
                    )
                    presetReminders.forEach { (label, serialized) ->
                        FilterChip(
                            selected = reminderSerialized == serialized,
                            onClick = { reminderSerialized = serialized },
                            label = { Text(label) },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = reminderSerialized.startsWith("BEFORE:"),
                        onClick = { reminderSerialized = TaskReminder.BeforeDue(customAmount.toIntOrNull()?.coerceAtLeast(1) ?: 1, customUnit).serialize() },
                        label = { Text("Custom") },
                    )
                    OutlinedTextField(
                        value = customAmount,
                        onValueChange = { customAmount = it.filter(Char::isDigit).take(4) },
                        label = { Text("Amount") },
                        singleLine = true,
                        modifier = Modifier.width(96.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ReminderUnit.MINUTES, ReminderUnit.HOURS, ReminderUnit.DAYS).forEach { unit ->
                        FilterChip(
                            selected = customUnit == unit,
                            onClick = {
                                customUnit = unit
                                reminderSerialized = TaskReminder.BeforeDue(customAmount.toIntOrNull()?.coerceAtLeast(1) ?: 1, unit).serialize()
                            },
                            label = { Text(if (unit == ReminderUnit.MINUTES) "Min" else if (unit == ReminderUnit.HOURS) "Hr" else "Day") },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = reminderSerialized.startsWith("EXACT:"),
                        onClick = {
                            val initial = Calendar.getInstance().apply {
                                exactReminderEpoch?.let { timeInMillis = it }
                            }
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val date = Calendar.getInstance().apply {
                                        timeInMillis = exactReminderEpoch ?: System.currentTimeMillis()
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                    }
                                    TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            date.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                            date.set(Calendar.MINUTE, minute)
                                            date.set(Calendar.SECOND, 0)
                                            exactReminderEpoch = date.timeInMillis
                                            reminderSerialized = TaskReminder.ExactTime(date.timeInMillis).serialize()
                                        },
                                        date.get(Calendar.HOUR_OF_DAY),
                                        date.get(Calendar.MINUTE),
                                        false,
                                    ).show()
                                },
                                initial.get(Calendar.YEAR),
                                initial.get(Calendar.MONTH),
                                initial.get(Calendar.DAY_OF_MONTH),
                            ).show()
                        },
                        label = { Text("Exact time") },
                    )
                    exactReminderEpoch?.let {
                        Text(formatDueDate(it), style = MaterialTheme.typography.bodySmall)
                    }
                }

                duplicateWarning?.let { warning ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = "Possible duplicate task. This may match ${warning.existingTaskIds.size} existing task(s).",
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        },
        confirmButton = {
            val isPendingReview = task?.confirmationStatus == TaskConfirmationStatus.PENDING_CONFIRMATION
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    val updated = (task ?: PlannerTask(
                        id = 0,
                        title = "",
                        description = null,
                        dueDateEpoch = null,
                        rawDateText = null,
                        sourceReference = null,
                        status = TaskStatus.PENDING,
                        confirmationStatus = TaskConfirmationStatus.CONFIRMED,
                        reminderPreference = ReminderPreference.NONE,
                    )).copy(
                        title = title.trim(),
                        description = description.trim().ifBlank { null },
                        dueDateEpoch = dueDateEpoch,
                        reminderPreference = reminderPreferenceFromSerialized(reminderSerialized),
                        taskReminder = TaskReminder.parse(reminderSerialized),
                    )
                    if (isPendingReview) {
                        onConfirmEdit(updated)
                    } else {
                        onSave(updated, duplicateWarning != null)
                    }
                },
            ) { Text(if (isPendingReview) "Confirm" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatDueDate(epochMillis: Long): String =
    SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(epochMillis)

private fun reminderLabel(preference: ReminderPreference): String = preference.label

private fun reminderPreferenceFromSerialized(serialized: String): ReminderPreference = when (TaskReminder.parse(serialized)) {
    TaskReminder.None -> ReminderPreference.NONE
    is TaskReminder.BeforeDue -> {
        val reminder = TaskReminder.parse(serialized) as TaskReminder.BeforeDue
        when {
            reminder.amount == 1 && reminder.unit == ReminderUnit.HOURS -> ReminderPreference.ONE_HOUR
            reminder.amount == 1 && reminder.unit == ReminderUnit.DAYS -> ReminderPreference.ONE_DAY
            reminder.amount == 3 && reminder.unit == ReminderUnit.DAYS -> ReminderPreference.THREE_DAYS
            else -> ReminderPreference.NONE
        }
    }
    is TaskReminder.ExactTime -> ReminderPreference.NONE
}

