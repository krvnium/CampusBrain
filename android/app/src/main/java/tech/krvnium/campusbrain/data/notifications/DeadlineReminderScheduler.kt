package tech.krvnium.campusbrain.data.notifications

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

interface DeadlineReminderScheduler {
    fun schedule(taskId: Long, title: String, dueText: String, triggerDelayMillis: Long)
    fun cancel(taskId: Long)
}

class WorkManagerDeadlineReminderScheduler(
    private val context: Context,
) : DeadlineReminderScheduler {
    override fun schedule(taskId: Long, title: String, dueText: String, triggerDelayMillis: Long) {
        val delayMillis = if (triggerDelayMillis in -60_000L..-1L) 0L else triggerDelayMillis
        Log.d(
            "DeadlineReminder",
            "Scheduling taskId=$taskId with delay=${delayMillis}ms (requested=${triggerDelayMillis}ms)",
        )
        val input = Data.Builder()
            .putLong(DeadlineReminderWorker.KEY_TASK_ID, taskId)
            .putString(DeadlineReminderWorker.KEY_TITLE, title)
            .putString(DeadlineReminderWorker.KEY_DUE_TEXT, dueText)
            .build()
        val request = OneTimeWorkRequestBuilder<DeadlineReminderWorker>()
            .setInputData(input)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "task_reminder_$taskId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun cancel(taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("task_reminder_$taskId")
    }
}
