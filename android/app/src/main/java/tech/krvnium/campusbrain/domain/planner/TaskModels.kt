package tech.krvnium.campusbrain.domain.planner

data class PlannerTask(
    val id: Long,
    val title: String,
    val description: String?,
    val dueDateEpoch: Long?,
    val rawDateText: String?,
    val sourceReference: String?,
    val status: TaskStatus,
    val confirmationStatus: TaskConfirmationStatus,
    val reminderPreference: ReminderPreference,
)

enum class TaskStatus { PENDING, COMPLETED, DISMISSED }
enum class TaskConfirmationStatus { CONFIRMED, PENDING_CONFIRMATION }
enum class ReminderPreference(val label: String) {
    NONE("None"),
    ONE_HOUR("1 hour before"),
    ONE_DAY("1 day before"),
    THREE_DAYS("3 days before"),
}

interface TaskRepository {
    fun observeConfirmed(): kotlinx.coroutines.flow.Flow<List<PlannerTask>>
    fun observePendingConfirmation(): kotlinx.coroutines.flow.Flow<List<PlannerTask>>
    suspend fun saveTask(task: PlannerTask): Long
    suspend fun updateTask(task: PlannerTask)
    suspend fun deleteTask(id: Long)
}
