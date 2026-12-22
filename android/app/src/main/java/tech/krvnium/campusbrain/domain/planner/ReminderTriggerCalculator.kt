package tech.krvnium.campusbrain.domain.planner

object ReminderTriggerCalculator {
    private const val HOUR_MILLIS = 60L * 60L * 1000L
    private const val DAY_MILLIS = 24L * HOUR_MILLIS

    fun computeTriggerDelayMillis(
        dueDateEpoch: Long?,
        reminderPreference: ReminderPreference,
        confirmationStatus: TaskConfirmationStatus,
        taskStatus: TaskStatus,
        nowEpochMillis: Long,
    ): Long? {
        if (confirmationStatus != TaskConfirmationStatus.CONFIRMED) return null
        if (taskStatus == TaskStatus.COMPLETED || taskStatus == TaskStatus.DISMISSED) return null
        if (dueDateEpoch == null || reminderPreference == ReminderPreference.NONE) return null

        val offsetMillis = when (reminderPreference) {
            ReminderPreference.NONE -> return null
            ReminderPreference.ONE_HOUR -> HOUR_MILLIS
            ReminderPreference.ONE_DAY -> DAY_MILLIS
            ReminderPreference.THREE_DAYS -> 3L * DAY_MILLIS
        }
        val triggerAtMillis = dueDateEpoch - offsetMillis
        if (triggerAtMillis <= nowEpochMillis) return null
        return triggerAtMillis - nowEpochMillis
    }
}
