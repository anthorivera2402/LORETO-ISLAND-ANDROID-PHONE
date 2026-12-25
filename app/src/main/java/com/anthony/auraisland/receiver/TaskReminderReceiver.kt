package com.anthony.auraisland.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.anthony.auraisland.AuraIslandApp
import com.anthony.auraisland.MainActivity
import com.anthony.auraisland.R
import com.anthony.auraisland.data.model.TaskPriority
import com.anthony.auraisland.island.IslandEvent
import com.anthony.auraisland.island.IslandStateBus
import com.anthony.auraisland.service.DynamicIslandService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? AuraIslandApp ?: return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_TASK_REMINDER -> handleReminderFired(context, app, taskId, intent)
                    ACTION_COMPLETE_TASK -> handleCompleteAction(context, app, taskId)
                    ACTION_SNOOZE_TASK -> handleSnoozeAction(context, app, taskId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleReminderFired(
        context: Context,
        app: AuraIslandApp,
        taskId: Long,
        intent: Intent
    ) {
        val task = app.taskRepository.getTaskById(taskId)
        if (task != null && task.isCompleted) return

        val title = task?.title ?: intent.getStringExtra(EXTRA_TASK_TITLE).orEmpty().ifBlank { "Recordatorio" }
        val category = task?.category ?: intent.getStringExtra(EXTRA_TASK_CATEGORY).orEmpty().ifBlank { "General" }
        val priority = task?.priority ?: TaskPriority.HIGH

        // 1. Expandir alerta en la Dynamic Island si está corriendo
        IslandStateBus.postTaskReminder(
            IslandEvent.TaskReminderAlert(
                taskId = taskId,
                title = title,
                category = category,
                priority = priority,
                dueDateTime = task?.dueDateTime
            )
        )

        // 2. Publicar notificación del sistema con acciones rápidas (respaldo si pantalla está bloqueada)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = ACTION_COMPLETE_TASK
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val completePending = PendingIntent.getBroadcast(
            context,
            10_000 + taskId.toInt(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_TASK
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            20_000 + taskId.toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, AuraIslandApp.CHANNEL_TASK_REMINDERS)
            .setSmallIcon(R.drawable.ic_island_notification)
            .setContentTitle(title)
            .setContentText("Recordatorio · $category")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Completar", completePending)
            .addAction(0, "Posponer 10 min", snoozePending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(DynamicIslandService.REMINDER_NOTIF_BASE_ID + taskId.toInt(), notification)
    }

    private suspend fun handleCompleteAction(context: Context, app: AuraIslandApp, taskId: Long) {
        app.taskRepository.setTaskCompleted(taskId, true)
        cancelNotification(context, taskId)
        IslandStateBus.postQuickFeedback(
            title = "Tarea completada",
            subtitle = "Marcada como finalizada desde el recordatorio."
        )
    }

    private suspend fun handleSnoozeAction(context: Context, app: AuraIslandApp, taskId: Long) {
        app.taskRepository.snoozeTask(taskId, 10)
        cancelNotification(context, taskId)
        IslandStateBus.postQuickFeedback(
            title = "Pospuesta 10 minutos",
            subtitle = "Alarma reprogramada automáticamente."
        )
    }

    private fun cancelNotification(context: Context, taskId: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(DynamicIslandService.REMINDER_NOTIF_BASE_ID + taskId.toInt())
    }

    companion object {
        const val ACTION_TASK_REMINDER = "com.anthony.auraisland.ACTION_TASK_REMINDER"
        const val ACTION_COMPLETE_TASK = "com.anthony.auraisland.ACTION_COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.anthony.auraisland.ACTION_SNOOZE_TASK"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_TASK_CATEGORY = "extra_task_category"
    }
}
