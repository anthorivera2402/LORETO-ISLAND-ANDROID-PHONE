package com.anthony.auraisland.data.repository

import com.anthony.auraisland.alarm.TaskAlarmScheduler
import com.anthony.auraisland.data.local.TaskDao
import com.anthony.auraisland.data.local.TaskEntity
import com.anthony.auraisland.data.model.TaskPriority
import com.anthony.auraisland.data.preferences.SecureKeyStore
import com.anthony.auraisland.data.preferences.SettingsDataStore
import com.anthony.auraisland.data.remote.GeminiApiClient
import com.anthony.auraisland.data.remote.GeminiResult
import com.anthony.auraisland.data.remote.LoretoResponseDto
import com.anthony.auraisland.data.remote.ProposedTaskItem
import com.anthony.auraisland.util.PendingAttachment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class TaskRepository(
    private val taskDao: TaskDao,
    private val alarmScheduler: TaskAlarmScheduler,
    private val geminiApiClient: GeminiApiClient,
    private val secureKeyStore: SecureKeyStore,
    private val settingsDataStore: SettingsDataStore
) {
    val allTasks: Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    val pendingTasks: Flow<List<TaskEntity>> = taskDao.observePendingTasks()

    suspend fun getTaskById(taskId: Long): TaskEntity? = taskDao.getTaskById(taskId)

    suspend fun saveTask(task: TaskEntity): TaskEntity {
        val savedId = if (task.id == 0L) {
            taskDao.insertTask(task)
        } else {
            taskDao.updateTask(task)
            task.id
        }
        val persisted = task.copy(id = savedId)
        if (!persisted.isCompleted && persisted.dueDateTime != null) {
            alarmScheduler.scheduleTaskReminder(persisted)
        } else {
            alarmScheduler.cancelTaskReminder(persisted.id)
        }
        return persisted
    }

    suspend fun deleteTask(task: TaskEntity) {
        alarmScheduler.cancelTaskReminder(task.id)
        taskDao.deleteTask(task)
    }

    suspend fun setTaskCompleted(taskId: Long, completed: Boolean) {
        taskDao.setCompleted(taskId, completed)
        if (completed) {
            alarmScheduler.cancelTaskReminder(taskId)
        } else {
            taskDao.getTaskById(taskId)?.let { alarmScheduler.scheduleTaskReminder(it) }
        }
    }

    suspend fun snoozeTask(taskId: Long, minutes: Int = 10): TaskEntity? {
        val newDue = System.currentTimeMillis() + minutes * 60_000L
        taskDao.updateDueDateTime(taskId, newDue)
        val updated = taskDao.getTaskById(taskId)
        if (updated != null) {
            alarmScheduler.scheduleTaskReminder(updated)
        }
        return updated
    }

    suspend fun createTaskFromNaturalLanguage(prompt: String): GeminiResult<TaskEntity> {
        val apiKey = secureKeyStore.getGeminiApiKey()
        if (apiKey.isBlank()) return GeminiResult.MissingApiKey

        val model = settingsDataStore.settingsFlow.first().geminiModel
        return when (val result = geminiApiClient.parseNaturalLanguageTask(prompt, apiKey, model)) {
            is GeminiResult.MissingApiKey -> GeminiResult.MissingApiKey
            is GeminiResult.Error -> result
            is GeminiResult.Success -> {
                val dto = result.data
                val dueMillis = GeminiApiClient.parseIsoToEpochMillis(dto.dueDateTimeIso)
                val entity = TaskEntity(
                    title = dto.title.trim(),
                    description = dto.description.trim(),
                    isCompleted = false,
                    priority = TaskPriority.fromString(dto.priority),
                    dueDateTime = dueMillis,
                    category = dto.category.trim().ifBlank { "General" }
                )
                val persisted = saveTask(entity)
                GeminiResult.Success(persisted)
            }
        }
    }

    suspend fun testGeminiConnection(apiKey: String, model: String): GeminiResult<String> {
        return geminiApiClient.testConnection(apiKey, model)
    }

    suspend fun collaborateWithLoreto(
        history: List<Pair<Boolean, String>>,
        userMessage: String,
        attachment: PendingAttachment?
    ): GeminiResult<LoretoResponseDto> {
        val apiKey = secureKeyStore.getGeminiApiKey()
        if (apiKey.isBlank()) return GeminiResult.MissingApiKey
        val model = settingsDataStore.settingsFlow.first().geminiModel
        return geminiApiClient.collaborateWithLoreto(
            history = history,
            userMessage = userMessage,
            attachment = attachment,
            apiKey = apiKey,
            model = model
        )
    }

    suspend fun saveProposedTasks(items: List<ProposedTaskItem>): List<TaskEntity> {
        return items.filter { it.selected && !it.saved }.map { item ->
            saveTask(
                TaskEntity(
                    title = item.title,
                    description = item.description,
                    isCompleted = false,
                    priority = item.priority,
                    dueDateTime = item.dueDateTime,
                    category = item.category
                )
            )
        }
    }

    suspend fun rescheduleAllPendingAlarms() {
        val tasks = taskDao.getPendingTasksWithAlarm()
        val now = System.currentTimeMillis()
        tasks.filter { (it.dueDateTime ?: 0L) > now }
            .forEach { alarmScheduler.scheduleTaskReminder(it) }
    }
}
