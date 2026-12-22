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
    val taskReminder: TaskReminder = when (reminderPreference) {
        ReminderPreference.NONE -> TaskReminder.None
        ReminderPreference.ONE_HOUR -> TaskReminder.BeforeDue(1, ReminderUnit.HOURS)
        ReminderPreference.ONE_DAY -> TaskReminder.BeforeDue(1, ReminderUnit.DAYS)
        ReminderPreference.THREE_DAYS -> TaskReminder.BeforeDue(3, ReminderUnit.DAYS)
    },
)

enum class TaskStatus { PENDING, COMPLETED, DISMISSED }
enum class TaskConfirmationStatus { CONFIRMED, PENDING_CONFIRMATION }

enum class ReminderPreference(val label: String) {
    NONE("None"),
    ONE_HOUR("1 hour before"),
    ONE_DAY("1 day before"),
    THREE_DAYS("3 days before"),
}

enum class ReminderUnit(val millis: Long, val singularLabel: String, val pluralLabel: String) {
    MINUTES(60L * 1000L, "min", "min"),
    HOURS(60L * 60L * 1000L, "hour", "hours"),
    DAYS(24L * 60L * 60L * 1000L, "day", "days"),
}

sealed interface TaskReminder {
    data object None : TaskReminder
    data class BeforeDue(val amount: Int, val unit: ReminderUnit) : TaskReminder
    data class ExactTime(val epochMillis: Long) : TaskReminder

    fun serialize(): String = when (this) {
        None -> "NONE"
        is BeforeDue -> "BEFORE:${amount.coerceAtLeast(1)}:${unit.name}"
        is ExactTime -> "EXACT:${epochMillis}"
    }

    fun label(): String = when (this) {
        None -> "None"
        is BeforeDue -> {
            val safeAmount = amount.coerceAtLeast(1)
            val unitLabel = when (unit) {
                ReminderUnit.MINUTES -> if (safeAmount == 1) "min" else "min"
                ReminderUnit.HOURS -> if (safeAmount == 1) "hour" else "hours"
                ReminderUnit.DAYS -> if (safeAmount == 1) "day" else "days"
            }
            "$safeAmount $unitLabel before"
        }
        is ExactTime -> "Exact: ${java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.getDefault()).format(epochMillis)}"
    }

    fun computeTriggerAtMillis(dueDateEpoch: Long?): Long? = when (this) {
        None -> null
        is ExactTime -> epochMillis
        is BeforeDue -> {
            if (dueDateEpoch == null) null
            else dueDateEpoch - amount.coerceAtLeast(1).toLong() * unit.millis
        }
    }

    companion object {
        fun parse(value: String?): TaskReminder {
            val normalized = value?.trim().orEmpty()
            if (normalized.isBlank() || normalized.equals("NONE", ignoreCase = true)) return None

            normalized.uppercase().let { legacy ->
                return when (legacy) {
                    "ONE_HOUR", "1H" -> BeforeDue(1, ReminderUnit.HOURS)
                    "ONE_DAY", "1D" -> BeforeDue(1, ReminderUnit.DAYS)
                    "THREE_DAYS", "3D" -> BeforeDue(3, ReminderUnit.DAYS)
                    "15M" -> BeforeDue(15, ReminderUnit.MINUTES)
                    else -> parseModern(normalized)
                }
            }
        }

        private fun parseModern(value: String): TaskReminder {
            val parts = value.split(':')
            return when {
                parts.size == 3 && parts[0].equals("BEFORE", ignoreCase = true) -> {
                    val amount = parts[1].toIntOrNull()?.coerceAtLeast(1)
                    val unit = runCatching { ReminderUnit.valueOf(parts[2].uppercase()) }.getOrNull()
                    if (amount != null && unit != null) BeforeDue(amount, unit) else None
                }
                parts.size == 2 && parts[0].equals("EXACT", ignoreCase = true) -> {
                    parts[1].toLongOrNull()?.let(::ExactTime) ?: None
                }
                else -> None
            }
        }
    }
}

interface TaskRepository {
    fun observeConfirmed(): kotlinx.coroutines.flow.Flow<List<PlannerTask>>
    fun observePendingConfirmation(): kotlinx.coroutines.flow.Flow<List<PlannerTask>>
    suspend fun saveTask(task: PlannerTask): Long
    suspend fun updateTask(task: PlannerTask)
    suspend fun deleteTask(id: Long)
}
