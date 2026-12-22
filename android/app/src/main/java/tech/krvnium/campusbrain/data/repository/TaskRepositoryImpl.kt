package tech.krvnium.campusbrain.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tech.krvnium.campusbrain.data.local.TaskDao
import tech.krvnium.campusbrain.data.local.TaskEntity
import tech.krvnium.campusbrain.data.notifications.DeadlineReminderScheduler
import tech.krvnium.campusbrain.domain.planner.PlannerTask
import tech.krvnium.campusbrain.domain.planner.ReminderPreference
import tech.krvnium.campusbrain.domain.planner.TaskConfirmationStatus
import tech.krvnium.campusbrain.domain.planner.TaskReminder
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.domain.planner.TaskStatus
import tech.krvnium.campusbrain.domain.planner.ReminderTriggerCalculator

class TaskRepositoryImpl(
    private val taskDao: TaskDao,
    private val reminderScheduler: DeadlineReminderScheduler,
) : TaskRepository {
    override fun observeConfirmed(): Flow<List<PlannerTask>> =
        taskDao.observeConfirmed().map { tasks ->
            tasks.map(TaskEntity::toPlannerTask)
                .filter { it.status != TaskStatus.DISMISSED }
                .sortedWith(compareBy<PlannerTask> { it.status == TaskStatus.COMPLETED }
                    .thenBy { it.dueDateEpoch == null }
                    .thenBy { it.dueDateEpoch ?: Long.MAX_VALUE }
                    .thenBy { it.id })
        }

    override fun observePendingConfirmation(): Flow<List<PlannerTask>> =
        taskDao.observePendingConfirmation().map { tasks -> tasks.map(TaskEntity::toPlannerTask) }

    override suspend fun saveTask(task: PlannerTask): Long {
        val id = taskDao.insert(task.toEntity())
        syncReminder(task.copy(id = id))
        return id
    }

    override suspend fun updateTask(task: PlannerTask) {
        taskDao.update(task.toEntity())
        syncReminder(task)
    }

    override suspend fun deleteTask(id: Long) {
        val task = taskDao.findById(id)
        if (task != null) taskDao.delete(task)
        reminderScheduler.cancel(id)
    }

    private fun syncReminder(task: PlannerTask) {
        val delay = ReminderTriggerCalculator.computeTriggerDelayMillis(
            dueDateEpoch = task.dueDateEpoch,
            reminderPreference = task.reminderPreference,
            confirmationStatus = task.confirmationStatus,
            taskStatus = task.status,
            nowEpochMillis = System.currentTimeMillis(),
        )
        if (delay == null) {
            reminderScheduler.cancel(task.id)
        } else {
            reminderScheduler.schedule(
                taskId = task.id,
                title = task.title,
                dueText = task.rawDateText ?: task.dueDateEpoch?.toString().orEmpty(),
                triggerDelayMillis = delay,
            )
        }
    }
}

private fun TaskEntity.toPlannerTask(): PlannerTask = PlannerTask(
    id = id,
    title = title,
    description = description,
    dueDateEpoch = dueDateEpoch,
    rawDateText = rawDateText,
    sourceReference = sourceReference,
    status = TaskStatus.valueOf(status),
    confirmationStatus = TaskConfirmationStatus.valueOf(confirmationStatus),
    reminderPreference = reminderPreference.toReminderPreference(),
    taskReminder = TaskReminder.parse(reminderPreference),
)

private fun PlannerTask.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    dueDateEpoch = dueDateEpoch,
    rawDateText = rawDateText,
    sourceReference = sourceReference,
    status = status.name,
    confirmationStatus = confirmationStatus.name,
    reminderPreference = taskReminder.serialize(),
)

private fun String.toReminderPreference(): ReminderPreference {
    val reminder = TaskReminder.parse(this)
    return when (reminder) {
        TaskReminder.None -> ReminderPreference.NONE
        is TaskReminder.BeforeDue -> when {
            reminder.amount == 1 && reminder.unit.name == "HOURS" -> ReminderPreference.ONE_HOUR
            reminder.amount == 1 && reminder.unit.name == "DAYS" -> ReminderPreference.ONE_DAY
            reminder.amount == 3 && reminder.unit.name == "DAYS" -> ReminderPreference.THREE_DAYS
            else -> ReminderPreference.NONE
        }
        is TaskReminder.ExactTime -> ReminderPreference.NONE
    }
}

private fun ReminderPreference.toTaskReminderString(): String = when (this) {
    ReminderPreference.NONE -> TaskReminder.None.serialize()
    ReminderPreference.ONE_HOUR -> TaskReminder.BeforeDue(1, tech.krvnium.campusbrain.domain.planner.ReminderUnit.HOURS).serialize()
    ReminderPreference.ONE_DAY -> TaskReminder.BeforeDue(1, tech.krvnium.campusbrain.domain.planner.ReminderUnit.DAYS).serialize()
    ReminderPreference.THREE_DAYS -> TaskReminder.BeforeDue(3, tech.krvnium.campusbrain.domain.planner.ReminderUnit.DAYS).serialize()
}
