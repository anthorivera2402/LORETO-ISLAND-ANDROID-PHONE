package com.anthony.auraisland.island

import android.app.PendingIntent
import android.graphics.Bitmap
import com.anthony.auraisland.data.model.TaskPriority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface IslandEvent {
    data object None : IslandEvent

    data class IncomingNotification(
        val key: String,
        val packageName: String,
        val appName: String,
        val sender: String,
        val message: String,
        val appIcon: Bitmap? = null,
        val contentIntent: PendingIntent? = null,
        val timestamp: Long = System.currentTimeMillis()
    ) : IslandEvent

    data class TaskReminderAlert(
        val taskId: Long,
        val title: String,
        val category: String,
        val priority: TaskPriority = TaskPriority.HIGH,
        val dueDateTime: Long? = null,
        val isPreview: Boolean = false,
        val timestamp: Long = System.currentTimeMillis()
    ) : IslandEvent

    data class QuickFeedback(
        val title: String,
        val subtitle: String,
        val isSuccess: Boolean = true,
        val timestamp: Long = System.currentTimeMillis()
    ) : IslandEvent

    data class LoretoListening(
        val statusText: String = "Loreto te escucha...",
        val partialTranscript: String = "",
        val isProcessing: Boolean = false,
        val timestamp: Long = System.currentTimeMillis()
    ) : IslandEvent
}

object IslandStateBus {
    private val _activeEvent = MutableStateFlow<IslandEvent>(IslandEvent.None)
    val activeEvent: StateFlow<IslandEvent> = _activeEvent.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isNotificationListenerConnected = MutableStateFlow(false)
    val isNotificationListenerConnected: StateFlow<Boolean> = _isNotificationListenerConnected.asStateFlow()

    private val _forceExpandedForCalibration = MutableStateFlow(false)
    val forceExpandedForCalibration: StateFlow<Boolean> = _forceExpandedForCalibration.asStateFlow()

    private val _isWakeWordListening = MutableStateFlow(false)
    val isWakeWordListening: StateFlow<Boolean> = _isWakeWordListening.asStateFlow()

    private val _pendingLoretoCommand = MutableStateFlow<String?>(null)
    val pendingLoretoCommand: StateFlow<String?> = _pendingLoretoCommand.asStateFlow()

    fun postNotification(event: IslandEvent.IncomingNotification) {
        // No sobreescribir una alerta activa de recordatorio propio ni a Loreto escuchando
        if (_activeEvent.value is IslandEvent.TaskReminderAlert ||
            _activeEvent.value is IslandEvent.LoretoListening
        ) return
        _activeEvent.value = event
    }

    fun postTaskReminder(event: IslandEvent.TaskReminderAlert) {
        _activeEvent.value = event
    }

    fun postQuickFeedback(title: String, subtitle: String, isSuccess: Boolean = true) {
        _activeEvent.value = IslandEvent.QuickFeedback(
            title = title,
            subtitle = subtitle,
            isSuccess = isSuccess
        )
    }

    fun postLoretoListening(
        statusText: String = "Loreto te escucha...",
        partialTranscript: String = "",
        isProcessing: Boolean = false
    ) {
        _activeEvent.value = IslandEvent.LoretoListening(
            statusText = statusText,
            partialTranscript = partialTranscript,
            isProcessing = isProcessing
        )
    }

    fun dispatchLoretoVoiceCommand(command: String) {
        _pendingLoretoCommand.value = command.trim()
    }

    fun consumePendingLoretoCommand(): String? {
        val current = _pendingLoretoCommand.value
        _pendingLoretoCommand.value = null
        return current
    }

    fun setWakeWordListening(active: Boolean) {
        _isWakeWordListening.value = active
    }

    fun clearEvent() {
        _activeEvent.value = IslandEvent.None
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    fun setNotificationListenerConnected(connected: Boolean) {
        _isNotificationListenerConnected.value = connected
    }

    fun setForceExpandedForCalibration(expanded: Boolean) {
        _forceExpandedForCalibration.value = expanded
    }
}
