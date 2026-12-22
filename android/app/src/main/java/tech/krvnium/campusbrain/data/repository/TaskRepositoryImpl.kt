package tech.krvnium.campusbrain.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tech.krvnium.campusbrain.data.local.TaskDao
import tech.krvnium.campusbrain.data.local.TaskEntity
import tech.krvnium.campusbrain.domain.planner.PlannerTask
import tech.krvnium.campusbrain.domain.planner.ReminderPreference
import tech.krvnium.campusbrain.domain.planner.TaskConfirmationStatus
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.domain.planner.TaskStatus

class TaskRepositoryImpl(private val taskDao: TaskDao) : TaskRepository {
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

    override suspend fun saveTask(task: PlannerTask): Long = taskDao.insert(task.toEntity())

    override suspend fun updateTask(task: PlannerTask) {
        taskDao.update(task.toEntity())
    }

    override suspend fun deleteTask(id: Long) {
        val task = taskDao.findById(id) ?: return
        taskDao.delete(task)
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
    reminderPreference = ReminderPreference.valueOf(reminderPreference),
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
    reminderPreference = reminderPreference.name,
)
