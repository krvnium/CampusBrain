package tech.krvnium.campusbrain.ui.planner

import tech.krvnium.campusbrain.domain.planner.PlannerTask

data class PlannerUiState(
    val needsReview: List<PlannerTask> = emptyList(),
    val confirmedUpcomingTasks: List<PlannerTask> = emptyList(),
    val completedTasks: List<PlannerTask> = emptyList(),
    val showCompletedTasks: Boolean = false,
    val duplicateWarning: DuplicateTaskWarning? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class DuplicateTaskWarning(
    val task: PlannerTask,
    val existingTaskIds: Set<Long>,
)
