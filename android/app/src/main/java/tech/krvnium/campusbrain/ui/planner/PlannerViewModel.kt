package tech.krvnium.campusbrain.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import tech.krvnium.campusbrain.domain.planner.PlannerSorting
import tech.krvnium.campusbrain.domain.planner.PlannerTask
import tech.krvnium.campusbrain.domain.planner.ReminderPreference
import tech.krvnium.campusbrain.domain.planner.TaskConfirmationStatus
import tech.krvnium.campusbrain.domain.planner.TaskDeduplicator
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.domain.planner.TaskStatus

class PlannerViewModel(
    private val repository: TaskRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PlannerUiState(isLoading = true))
    val uiState: StateFlow<PlannerUiState> = _uiState

    private var allTasks: List<PlannerTask> = emptyList()

    init {
        viewModelScope.launch {
            combine(
                repository.observeConfirmed(),
                repository.observePendingConfirmation(),
            ) { confirmed, pending -> confirmed + pending }
                .collect { tasks ->
                    allTasks = tasks
                    val nowMillis = System.currentTimeMillis()
                    _uiState.value = _uiState.value.copy(
                        needsReview = PlannerSorting.needsReview(tasks),
                        confirmedUpcomingTasks = PlannerSorting.confirmedUpcoming(tasks, nowMillis)
                            .filter { it.status != TaskStatus.COMPLETED },
                        completedTasks = PlannerSorting.confirmedUpcoming(tasks, nowMillis)
                            .filter { it.status == TaskStatus.COMPLETED },
                        isLoading = false,
                        errorMessage = null,
                    )
                }
        }
    }

    fun createTask(task: PlannerTask, allowDuplicate: Boolean = false) {
        val duplicateIds = findDuplicateIds(task)
        if (duplicateIds.isNotEmpty() && !allowDuplicate) {
            _uiState.value = _uiState.value.copy(
                duplicateWarning = DuplicateTaskWarning(task = task, existingTaskIds = duplicateIds),
            )
            return
        }
        clearDuplicateWarning()
        viewModelScope.launch {
            runCatching { repository.saveTask(task) }
                .onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun saveTaskOverride(task: PlannerTask) = createTask(task, allowDuplicate = true)

    fun editTask(task: PlannerTask) {
        clearDuplicateWarning()
        viewModelScope.launch {
            runCatching { repository.updateTask(task) }
                .onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun toggleTaskCompletion(task: PlannerTask) {
        val updated = task.copy(
            status = if (task.status == TaskStatus.COMPLETED) TaskStatus.PENDING else TaskStatus.COMPLETED,
        )
        viewModelScope.launch {
            runCatching { repository.updateTask(updated) }
                .onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun deleteTask(task: PlannerTask) {
        viewModelScope.launch {
            runCatching { repository.deleteTask(task.id) }
                .onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun confirmTask(task: PlannerTask) {
        viewModelScope.launch {
            runCatching {
                repository.updateTask(
                    task.copy(
                        confirmationStatus = TaskConfirmationStatus.CONFIRMED,
                        status = TaskStatus.PENDING,
                    ),
                )
            }.onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun editAndConfirmTask(task: PlannerTask) {
        viewModelScope.launch {
            runCatching {
                repository.updateTask(
                    task.copy(
                        confirmationStatus = TaskConfirmationStatus.CONFIRMED,
                        status = TaskStatus.PENDING,
                    ),
                )
            }.onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun dismissTask(task: PlannerTask) = deleteTask(task)

    fun setReminderPreference(task: PlannerTask, reminder: ReminderPreference) {
        viewModelScope.launch {
            runCatching {
                repository.updateTask(task.copy(reminderPreference = reminder))
            }.onFailure { _uiState.value = _uiState.value.copy(errorMessage = it.message) }
        }
    }

    fun setShowCompletedTasks(show: Boolean) {
        _uiState.value = _uiState.value.copy(showCompletedTasks = show)
    }

    fun clearDuplicateWarning() {
        _uiState.value = _uiState.value.copy(duplicateWarning = null)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    private fun findDuplicateIds(task: PlannerTask): Set<Long> {
        val existingIds = allTasks.map { it.id }.toSet()
        val candidateId = if (task.id == 0L) {
            (existingIds.maxOrNull() ?: 0L) + 1L
        } else {
            task.id
        }
        val candidate = task.copy(id = candidateId)
        val tasksToCheck = if (task.id == 0L) allTasks + candidate else {
            allTasks.map { if (it.id == task.id) candidate else it }
        }
        val pairs = TaskDeduplicator.findDuplicates(tasksToCheck)
        return pairs
            .filter { (first, second) -> first == candidateId || second == candidateId }
            .flatMap { (first, second) -> listOf(first, second) }
            .filter { it != candidateId }
            .toSet()
    }
}
