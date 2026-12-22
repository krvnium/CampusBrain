package tech.krvnium.campusbrain.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.koin.core.component.KoinComponent
import org.koin.core.context.GlobalContext
import tech.krvnium.campusbrain.MainActivity
import tech.krvnium.campusbrain.data.local.TaskDao
import tech.krvnium.campusbrain.R

const val CHANNEL_ID = "campusbrain_deadlines_v2"

class DeadlineReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    companion object {
        const val OLD_CHANNEL_ID = "campusbrain_deadlines"
        const val KEY_TASK_ID = "task_id"
        const val KEY_TITLE = "title"
        const val KEY_DUE_TEXT = "due_text"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java)
                if (OLD_CHANNEL_ID != CHANNEL_ID) {
                    manager?.deleteNotificationChannel(OLD_CHANNEL_ID)
                }

                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Deadline Reminders",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    setSound(soundUri, audioAttributes)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 200, 250)
                }
                manager?.createNotificationChannel(channel)
            }
        }
    }

    override suspend fun doWork(): Result {
        Log.d("DeadlineReminder", "doWork entered")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.d("DeadlineReminder", "Skipping notification: POST_NOTIFICATIONS permission is not granted")
            return Result.success()
        }

        val taskId = inputData.getLong(KEY_TASK_ID, 0L)
        Log.d("DeadlineReminder", "Loading task taskId=$taskId")
        val task = GlobalContext.get().get<TaskDao>().findById(taskId)
        if (task == null) {
            Log.d("DeadlineReminder", "Skipping notification: no task found for taskId=$taskId")
            return Result.success()
        }
        Log.d("DeadlineReminder", "Loaded task taskId=$taskId status=${task.status}")
        if (task.status == "COMPLETED" || task.status == "DISMISSED") {
            Log.d("DeadlineReminder", "Skipping notification: taskId=$taskId has terminal status=${task.status}")
            return Result.success()
        }

        val formatted = DeadlineNotificationTextFormatter.format(
            title = task.title,
            description = task.description,
            dueDateEpoch = task.dueDateEpoch,
            sourceReference = task.sourceReference,
            taskId = task.id,
        )

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notificationBuilder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(task.title)
            .setContentText(formatted.contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(formatted.bigText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        formatted.subText?.let(notificationBuilder::setSubText)
        val notification = notificationBuilder.build()

        ensureNotificationChannel(applicationContext)
        Log.d("DeadlineReminder", "Calling notify() for taskId=$taskId channelId=$CHANNEL_ID")
        NotificationManagerCompat.from(applicationContext).notify(taskId.toInt(), notification)
        return Result.success()
    }
}
