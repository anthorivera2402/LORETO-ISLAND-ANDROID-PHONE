package com.anthony.auraisland

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.anthony.auraisland.alarm.TaskAlarmScheduler
import com.anthony.auraisland.data.local.AuraDatabase
import com.anthony.auraisland.data.preferences.SecureKeyStore
import com.anthony.auraisland.data.preferences.SettingsDataStore
import com.anthony.auraisland.data.remote.GeminiApiClient
import com.anthony.auraisland.data.repository.TaskRepository
import com.anthony.auraisland.data.update.AppUpdateManager

class AuraIslandApp : Application() {

    lateinit var database: AuraDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var secureKeyStore: SecureKeyStore
        private set
    lateinit var alarmScheduler: TaskAlarmScheduler
        private set
    lateinit var geminiApiClient: GeminiApiClient
        private set
    lateinit var taskRepository: TaskRepository
        private set
    lateinit var appUpdateManager: AppUpdateManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AuraDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        secureKeyStore = SecureKeyStore(this)
        alarmScheduler = TaskAlarmScheduler(this)
        geminiApiClient = GeminiApiClient()
        taskRepository = TaskRepository(
            taskDao = database.taskDao(),
            alarmScheduler = alarmScheduler,
            geminiApiClient = geminiApiClient,
            secureKeyStore = secureKeyStore,
            settingsDataStore = settingsDataStore
        )
        appUpdateManager = AppUpdateManager(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val serviceChannel = NotificationChannel(
                CHANNEL_ISLAND_SERVICE,
                "Servicio Dynamic Island",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Mantiene activa la Isla Dinámica flotante en segundo plano."
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_TASK_REMINDERS,
                "Recordatorios de Tareas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas exactas para tus tareas y recordatorios."
                enableLights(true)
                enableVibration(true)
            }

            manager.createNotificationChannel(serviceChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }

    companion object {
        const val CHANNEL_ISLAND_SERVICE = "aura_island_overlay_service"
        const val CHANNEL_TASK_REMINDERS = "aura_island_task_reminders"
    }
}
