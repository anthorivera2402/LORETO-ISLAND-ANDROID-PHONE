package com.anthony.auraisland.island

import android.app.PendingIntent
import android.graphics.Bitmap
import android.media.session.MediaSession
import androidx.compose.ui.graphics.Color
import com.anthony.auraisland.data.model.TaskPriority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class IslandMode { IDLE, COMPACT, EXPANDED }

enum class ActivityKind {
    DELIVERY,
    TIMER,
    MUSIC,
    MESSAGE,
    CALL,
    TASK_REMINDER,
    LORETO_VOICE,
    FEEDBACK
}

data class LiveActivityItem(
    val id: String,
    val kind: ActivityKind,
    val title: String,
    val status: String,
    val subtitle: String = "",
    val badgeText: String = "",
    val shortBadge: String = "",
    val progress: Float? = null,
    val accentColor: Color = Color(0xFF38BDF8),
    val actionLabel: String = "Abrir",
    val packageName: String? = null,
    val appIcon: Bitmap? = null,
    val contentIntent: PendingIntent? = null,
    val primaryActionIntent: PendingIntent? = null,
    val mediaToken: MediaSession.Token? = null,
    val isPlaying: Boolean = true,
    val isOngoing: Boolean = false,
    val taskId: Long? = null,
    val taskPriority: TaskPriority = TaskPriority.MEDIUM,
    val timestamp: Long = System.currentTimeMillis()
)

data class DynamicIslandLiveState(
    val activities: List<LiveActivityItem> = emptyList(),
    val primaryActivityId: String? = null,
    val mode: IslandMode = IslandMode.IDLE
) {
    val primaryActivity: LiveActivityItem?
        get() = activities.firstOrNull { it.id == primaryActivityId } ?: activities.firstOrNull()

    // Hasta 2 actividades satélite simultáneas (3 en total estilo iPhone 18 Pro Max)
    val secondaryActivities: List<LiveActivityItem>
        get() = activities.filter { it.id != primaryActivity?.id }.take(2)
}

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
    private const val MAX_CONCURRENT_ACTIVITIES = 3
    const val LORETO_ACTIVITY_ID = "loreto_voice_active"
    const val FEEDBACK_ACTIVITY_ID = "loreto_quick_feedback"

    private val _liveState = MutableStateFlow(DynamicIslandLiveState())
    val liveState: StateFlow<DynamicIslandLiveState> = _liveState.asStateFlow()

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

    fun startOrUpdateActivity(item: LiveActivityItem, expandAlert: Boolean = false) {
        _liveState.update { current ->
            // No desplazar el foco si Loreto está escuchando activamente (salvo si el nuevo es Loreto o Alarma)
            val loretoActive = current.primaryActivity?.kind == ActivityKind.LORETO_VOICE &&
                item.kind != ActivityKind.LORETO_VOICE &&
                item.kind != ActivityKind.TASK_REMINDER

            val exists = current.activities.any { it.id == item.id }
            val updatedList = if (exists) {
                current.activities.map { if (it.id == item.id) item else it }
            } else {
                (listOf(item) + current.activities).take(MAX_CONCURRENT_ACTIVITIES)
            }

            val nextPrimary = when {
                loretoActive -> current.primaryActivityId
                expandAlert || current.primaryActivityId == null -> item.id
                else -> current.primaryActivityId
            }

            val nextMode = when {
                loretoActive -> current.mode
                expandAlert -> IslandMode.EXPANDED
                current.mode == IslandMode.IDLE -> IslandMode.COMPACT
                else -> current.mode
            }

            current.copy(
                activities = updatedList,
                primaryActivityId = nextPrimary,
                mode = nextMode
            )
        }
    }

    fun selectPrimary(activityId: String) {
        _liveState.update { current ->
            if (current.activities.any { it.id == activityId }) {
                current.copy(
                    primaryActivityId = activityId,
                    mode = if (current.mode == IslandMode.IDLE) IslandMode.COMPACT else current.mode
                )
            } else {
                current
            }
        }
    }

    fun setMode(mode: IslandMode) {
        _liveState.update { current ->
            val safeMode = when {
                mode == IslandMode.EXPANDED -> IslandMode.EXPANDED
                current.activities.isEmpty() -> IslandMode.IDLE
                else -> mode
            }
            current.copy(mode = safeMode)
        }
    }

    fun endActivity(activityId: String) {
        _liveState.update { current ->
            val remaining = current.activities.filterNot { it.id == activityId }
            val nextPrimary = if (current.primaryActivityId == activityId) {
                remaining.firstOrNull()?.id
            } else {
                current.primaryActivityId
            }
            current.copy(
                activities = remaining,
                primaryActivityId = nextPrimary,
                mode = if (remaining.isEmpty()) IslandMode.IDLE else IslandMode.COMPACT
            )
        }
    }

    fun clearAllTransientEvents() {
        _liveState.update { current ->
            val persistent = current.activities.filter { it.isOngoing }
            current.copy(
                activities = persistent,
                primaryActivityId = persistent.firstOrNull()?.id,
                mode = if (persistent.isEmpty()) IslandMode.IDLE else IslandMode.COMPACT
            )
        }
    }

    // --- Puentes compatibles con emisores existentes ---

    fun postNotification(event: IslandEvent.IncomingNotification) {
        startOrUpdateActivity(
            item = LiveActivityItem(
                id = event.key,
                kind = ActivityKind.MESSAGE,
                title = event.sender.ifBlank { event.appName },
                status = event.message.ifBlank { event.appName },
                subtitle = event.appName,
                badgeText = "NUEVO",
                shortBadge = "•",
                accentColor = Color(0xFF64D2FF),
                actionLabel = "Abrir",
                packageName = event.packageName,
                appIcon = event.appIcon,
                contentIntent = event.contentIntent,
                primaryActionIntent = event.contentIntent,
                isOngoing = false,
                timestamp = event.timestamp
            ),
            expandAlert = true
        )
    }

    fun postTaskReminder(event: IslandEvent.TaskReminderAlert) {
        startOrUpdateActivity(
            item = LiveActivityItem(
                id = "task_reminder_${event.taskId}",
                kind = ActivityKind.TASK_REMINDER,
                title = event.title,
                status = "Recordatorio · ${event.category}",
                subtitle = event.category,
                badgeText = "ALARMA",
                shortBadge = "!",
                accentColor = Color(0xFFFB7185),
                actionLabel = "Completar",
                isOngoing = false,
                taskId = event.taskId,
                taskPriority = event.priority,
                timestamp = event.timestamp
            ),
            expandAlert = true
        )
    }

    fun postQuickFeedback(title: String, subtitle: String, isSuccess: Boolean = true) {
        startOrUpdateActivity(
            item = LiveActivityItem(
                id = FEEDBACK_ACTIVITY_ID,
                kind = ActivityKind.FEEDBACK,
                title = title,
                status = subtitle,
                subtitle = "Loreto Island",
                badgeText = if (isSuccess) "OK" else "AVISO",
                shortBadge = if (isSuccess) "✓" else "!",
                accentColor = if (isSuccess) Color(0xFF34D399) else Color(0xFFFB7185),
                isOngoing = false
            ),
            expandAlert = true
        )
    }

    fun postLoretoListening(
        statusText: String = "Loreto te escucha...",
        partialTranscript: String = "",
        isProcessing: Boolean = false
    ) {
        startOrUpdateActivity(
            item = LiveActivityItem(
                id = LORETO_ACTIVITY_ID,
                kind = ActivityKind.LORETO_VOICE,
                title = statusText,
                status = partialTranscript.ifBlank { "Di tu instrucción o pregunta..." },
                subtitle = "Voz activa",
                badgeText = "VOZ",
                shortBadge = "🎙",
                accentColor = Color(0xFFA78BFA),
                isOngoing = false
            ),
            expandAlert = true
        )
    }

    fun clearEvent() {
        endActivity(LORETO_ACTIVITY_ID)
        endActivity(FEEDBACK_ACTIVITY_ID)
    }

    fun dispatchLoretoVoiceCommand(command: String) {
        _pendingLoretoCommand.value = command.trim()
    }

    fun consumePendingLoretoCommand(): String? {
        val current = _pendingLoretoCommand.value
        _pendingLoretoCommand.value = null
        return current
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

    fun setWakeWordListening(active: Boolean) {
        _isWakeWordListening.value = active
    }
}
