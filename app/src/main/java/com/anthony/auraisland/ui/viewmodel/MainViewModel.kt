package com.anthony.auraisland.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anthony.auraisland.AuraIslandApp
import com.anthony.auraisland.data.local.TaskEntity
import com.anthony.auraisland.data.model.TaskPriority
import com.anthony.auraisland.data.preferences.AppThemeMode
import com.anthony.auraisland.data.preferences.IslandSettings
import com.anthony.auraisland.data.remote.GeminiApiClient
import com.anthony.auraisland.data.remote.GeminiResult
import com.anthony.auraisland.data.remote.LoretoChatMessage
import com.anthony.auraisland.data.remote.ProposedTaskItem
import com.anthony.auraisland.data.update.UpdateCheckResult
import com.anthony.auraisland.data.update.UpdateDownloadResult
import com.anthony.auraisland.data.update.UpdateManifest
import androidx.compose.ui.graphics.Color
import com.anthony.auraisland.island.ActivityKind
import com.anthony.auraisland.island.IslandEvent
import com.anthony.auraisland.island.IslandStateBus
import com.anthony.auraisland.island.LiveActivityItem
import com.anthony.auraisland.service.DynamicIslandService
import com.anthony.auraisland.util.AttachmentHelper
import com.anthony.auraisland.util.AttachmentLoadResult
import com.anthony.auraisland.util.DateTimeUtils
import com.anthony.auraisland.util.PendingAttachment
import com.anthony.auraisland.util.PermissionHelper
import com.anthony.auraisland.util.PermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class TaskTab(val label: String) {
    PENDING("Pendientes"),
    COMPLETED("Completadas")
}

data class TasksUiState(
    val selectedTab: TaskTab = TaskTab.PENDING,
    val selectedPriority: TaskPriority? = null,
    val selectedCategory: String? = null,
    val aiInput: String = "",
    val isParsingAi: Boolean = false,
    val aiErrorMessage: String? = null,
    val showMissingKeyBanner: Boolean = false,
    val snackbarMessage: String? = null
)

data class GeminiSettingsUiState(
    val hasApiKey: Boolean = false,
    val maskedKey: String = "",
    val isTestingConnection: Boolean = false,
    val testResultMessage: String? = null,
    val testResultSuccess: Boolean? = null
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: UpdateManifest? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedApk: File? = null,
    val needsUnknownSourcesPermission: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

data class LoretoUiState(
    val isSheetOpen: Boolean = false,
    val messages: List<LoretoChatMessage> = emptyList(),
    val draftInput: String = "",
    val pendingAttachment: PendingAttachment? = null,
    val isLoadingAttachment: Boolean = false,
    val isThinking: Boolean = false,
    val errorMessage: String? = null,
    val missingApiKey: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AuraIslandApp
    private val repository = app.taskRepository
    private val settingsDataStore = app.settingsDataStore
    private val secureKeyStore = app.secureKeyStore
    private val updateManager = app.appUpdateManager

    val allTasks: StateFlow<List<TaskEntity>> = repository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val islandSettings: StateFlow<IslandSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IslandSettings.XIAOMI_DEFAULT)

    val isServiceRunning: StateFlow<Boolean> = IslandStateBus.isServiceRunning
    val isListenerConnected: StateFlow<Boolean> = IslandStateBus.isNotificationListenerConnected
    val forceExpandedPreview: StateFlow<Boolean> = IslandStateBus.forceExpandedForCalibration
    val isWakeWordListening: StateFlow<Boolean> = IslandStateBus.isWakeWordListening

    private val _permissionStatus = MutableStateFlow(PermissionHelper.checkAll(app))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _tasksUiState = MutableStateFlow(TasksUiState())
    val tasksUiState: StateFlow<TasksUiState> = _tasksUiState.asStateFlow()

    private val _geminiUiState = MutableStateFlow(
        GeminiSettingsUiState(
            hasApiKey = secureKeyStore.hasApiKey.value,
            maskedKey = secureKeyStore.getMaskedApiKey()
        )
    )
    val geminiUiState: StateFlow<GeminiSettingsUiState> = _geminiUiState.asStateFlow()

    private val _updateUiState = MutableStateFlow(UpdateUiState())
    val updateUiState: StateFlow<UpdateUiState> = _updateUiState.asStateFlow()

    private val _loretoUiState = MutableStateFlow(LoretoUiState())
    val loretoUiState: StateFlow<LoretoUiState> = _loretoUiState.asStateFlow()

    val availableCategories: StateFlow<List<String>> = allTasks
        .combine(_tasksUiState) { tasks, _ ->
            tasks.map { it.category.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredTasks: StateFlow<List<TaskEntity>> = combine(
        allTasks,
        _tasksUiState
    ) { tasks, ui ->
        tasks.filter { task ->
            val tabMatches = when (ui.selectedTab) {
                TaskTab.PENDING -> !task.isCompleted
                TaskTab.COMPLETED -> task.isCompleted
            }
            val priorityMatches = ui.selectedPriority == null || task.priority == ui.selectedPriority
            val categoryMatches = ui.selectedCategory == null ||
                task.category.equals(ui.selectedCategory, ignoreCase = true)
            tabMatches && priorityMatches && categoryMatches
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            secureKeyStore.hasApiKey.collect { hasKey ->
                _geminiUiState.update {
                    it.copy(
                        hasApiKey = hasKey,
                        maskedKey = secureKeyStore.getMaskedApiKey()
                    )
                }
                if (hasKey) {
                    _tasksUiState.update { it.copy(showMissingKeyBanner = false) }
                }
            }
        }
        viewModelScope.launch {
            val initialUrl = settingsDataStore.settingsFlow.first().updateManifestUrl
            if (initialUrl.isNotBlank()) {
                checkForUpdates(silent = true, overrideUrl = initialUrl)
            }
        }
        viewModelScope.launch {
            IslandStateBus.pendingLoretoCommand.collect { cmd ->
                if (!cmd.isNullOrBlank()) {
                    val consumed = IslandStateBus.consumePendingLoretoCommand()
                    if (!consumed.isNullOrBlank()) {
                        openLoretoSheet(initialPrompt = consumed, autoSend = true)
                    }
                }
            }
        }
    }

    fun refreshPermissions() {
        _permissionStatus.value = PermissionHelper.checkAll(app)
    }

    // --- Tareas & Filtros ---

    fun selectTab(tab: TaskTab) {
        _tasksUiState.update { it.copy(selectedTab = tab) }
    }

    fun selectPriorityFilter(priority: TaskPriority?) {
        _tasksUiState.update {
            it.copy(selectedPriority = if (it.selectedPriority == priority) null else priority)
        }
    }

    fun selectCategoryFilter(category: String?) {
        _tasksUiState.update {
            it.copy(selectedCategory = if (it.selectedCategory == category) null else category)
        }
    }

    fun clearFilters() {
        _tasksUiState.update { it.copy(selectedPriority = null, selectedCategory = null) }
    }

    fun onAiInputChange(value: String) {
        _tasksUiState.update { it.copy(aiInput = value, aiErrorMessage = null) }
    }

    fun submitNaturalLanguageTask() {
        val prompt = _tasksUiState.value.aiInput.trim()
        if (prompt.isBlank() || _tasksUiState.value.isParsingAi) return

        viewModelScope.launch {
            _tasksUiState.update {
                it.copy(isParsingAi = true, aiErrorMessage = null, showMissingKeyBanner = false)
            }

            when (val result = repository.createTaskFromNaturalLanguage(prompt)) {
                is GeminiResult.MissingApiKey -> {
                    _tasksUiState.update {
                        it.copy(
                            isParsingAi = false,
                            showMissingKeyBanner = true,
                            aiErrorMessage = "Configura tu API Key de Gemini en la pestaña 'Gemini IA' para crear tareas con lenguaje natural."
                        )
                    }
                }
                is GeminiResult.Error -> {
                    _tasksUiState.update {
                        it.copy(
                            isParsingAi = false,
                            aiErrorMessage = result.message,
                            showMissingKeyBanner = result.isAuthError
                        )
                    }
                }
                is GeminiResult.Success -> {
                    val created = result.data
                    val dueInfo = DateTimeUtils.formatFriendlyDateTime(created.dueDateTime)
                    _tasksUiState.update {
                        it.copy(
                            aiInput = "",
                            isParsingAi = false,
                            aiErrorMessage = null,
                            selectedTab = TaskTab.PENDING,
                            snackbarMessage = "Tarea creada: \"${created.title}\" ($dueInfo)"
                        )
                    }
                    if (IslandStateBus.isServiceRunning.value) {
                        IslandStateBus.postQuickFeedback(
                            title = "Tarea creada con Gemini",
                            subtitle = "${created.title} · $dueInfo"
                        )
                    }
                }
            }
        }
    }

    fun saveManualTask(
        existingId: Long = 0L,
        title: String,
        description: String,
        priority: TaskPriority,
        category: String,
        dueDateTime: Long?,
        isCompleted: Boolean = false
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        viewModelScope.launch {
            val task = TaskEntity(
                id = existingId,
                title = cleanTitle,
                description = description.trim(),
                priority = priority,
                category = category.trim().ifBlank { "General" },
                dueDateTime = dueDateTime,
                isCompleted = isCompleted
            )
            repository.saveTask(task)
            _tasksUiState.update {
                it.copy(
                    snackbarMessage = if (existingId == 0L) "Tarea guardada" else "Tarea actualizada"
                )
            }
        }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repository.setTaskCompleted(task.id, !task.isCompleted)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            _tasksUiState.update { it.copy(snackbarMessage = "Tarea eliminada") }
        }
    }

    fun consumeSnackbar() {
        _tasksUiState.update { it.copy(snackbarMessage = null) }
    }

    // --- Dynamic Island & Calibración ---

    fun toggleIslandService(enable: Boolean): Boolean {
        refreshPermissions()
        if (enable && !Settings.canDrawOverlays(app)) {
            _tasksUiState.update {
                it.copy(snackbarMessage = "Falta el permiso 'Mostrar sobre otras aplicaciones' para activar la Isla.")
            }
            return false
        }

        viewModelScope.launch {
            settingsDataStore.setIslandEnabled(enable)
            if (enable) {
                DynamicIslandService.start(app)
            } else {
                IslandStateBus.setForceExpandedForCalibration(false)
                DynamicIslandService.stop(app)
            }
        }
        return true
    }

    fun updateCalibration(
        offsetXDp: Float? = null,
        offsetYDp: Float? = null,
        collapsedWidthDp: Float? = null,
        collapsedHeightDp: Float? = null,
        expandedWidthDp: Float? = null,
        expandedHeightDp: Float? = null,
        cameraGapDp: Float? = null
    ) {
        viewModelScope.launch {
            settingsDataStore.updateCalibration(
                offsetXDp = offsetXDp,
                offsetYDp = offsetYDp,
                collapsedWidthDp = collapsedWidthDp,
                collapsedHeightDp = collapsedHeightDp,
                expandedWidthDp = expandedWidthDp,
                expandedHeightDp = expandedHeightDp,
                cameraGapDp = cameraGapDp
            )
        }
    }

    fun setShowKeylineTint(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setShowKeylineTint(enabled)
        }
    }

    fun resetCalibration() {
        viewModelScope.launch {
            settingsDataStore.resetCalibration()
            _tasksUiState.update { it.copy(snackbarMessage = "Calibración restablecida para Xiaomi / Redmi") }
        }
    }

    fun setAutoCollapseSeconds(seconds: Int) {
        viewModelScope.launch {
            settingsDataStore.setAutoCollapseSeconds(seconds)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean): Boolean {
        refreshPermissions()
        if (enabled && !PermissionHelper.hasRecordAudioPermission(app)) {
            _tasksUiState.update {
                it.copy(snackbarMessage = "Otorga primero el permiso de Micrófono para activar la escucha de Loreto.")
            }
            return false
        }
        viewModelScope.launch {
            settingsDataStore.setWakeWordEnabled(enabled)
        }
        return true
    }

    fun setWakeWord(word: String) {
        viewModelScope.launch {
            settingsDataStore.setWakeWord(word)
            _tasksUiState.update {
                it.copy(snackbarMessage = "Palabra de activación guardada: \"${word.trim().ifBlank { IslandSettings.DEFAULT_WAKE_WORD }}\"")
            }
        }
    }

    // --- Asistente Multimodal Loreto ("Decidamos juntos") ---

    fun openLoretoSheet(initialPrompt: String? = null, autoSend: Boolean = false) {
        _loretoUiState.update {
            it.copy(
                isSheetOpen = true,
                draftInput = initialPrompt ?: it.draftInput,
                errorMessage = null
            )
        }
        if (autoSend && !initialPrompt.isNullOrBlank()) {
            sendToLoreto(overrideText = initialPrompt)
        }
    }

    fun closeLoretoSheet() {
        _loretoUiState.update { it.copy(isSheetOpen = false) }
    }

    fun clearLoretoConversation() {
        _loretoUiState.update {
            LoretoUiState(isSheetOpen = it.isSheetOpen)
        }
    }

    fun onLoretoInputChange(value: String) {
        _loretoUiState.update { it.copy(draftInput = value, errorMessage = null) }
    }

    fun attachFileFromUri(uri: Uri, openSheetIfClosed: Boolean = true) {
        viewModelScope.launch {
            _loretoUiState.update {
                it.copy(
                    isSheetOpen = if (openSheetIfClosed) true else it.isSheetOpen,
                    isLoadingAttachment = true,
                    errorMessage = null
                )
            }
            when (val res = AttachmentHelper.loadFromUri(app, uri)) {
                is AttachmentLoadResult.Success -> {
                    _loretoUiState.update {
                        it.copy(
                            isLoadingAttachment = false,
                            pendingAttachment = res.attachment
                        )
                    }
                }
                is AttachmentLoadResult.Error -> {
                    _loretoUiState.update {
                        it.copy(
                            isLoadingAttachment = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun removePendingAttachment() {
        _loretoUiState.update { it.copy(pendingAttachment = null) }
    }

    fun sendToLoreto(overrideText: String? = null) {
        val current = _loretoUiState.value
        if (current.isThinking) return

        val textToSend = (overrideText ?: current.draftInput).trim()
        val attachment = current.pendingAttachment
        if (textToSend.isBlank() && attachment == null) return

        val userMsg = LoretoChatMessage(
            id = System.currentTimeMillis(),
            isFromUser = true,
            text = textToSend,
            attachmentName = attachment?.fileName
        )

        val historyPairs = current.messages.map { it.isFromUser to it.text }

        _loretoUiState.update {
            it.copy(
                messages = it.messages + userMsg,
                draftInput = "",
                pendingAttachment = null,
                isThinking = true,
                errorMessage = null,
                missingApiKey = false
            )
        }

        viewModelScope.launch {
            when (val res = repository.collaborateWithLoreto(historyPairs, textToSend, attachment)) {
                is GeminiResult.MissingApiKey -> {
                    _loretoUiState.update {
                        it.copy(
                            isThinking = false,
                            missingApiKey = true,
                            errorMessage = "Configura tu API Key de Gemini en la pestaña 'Gemini IA' para usar a Loreto."
                        )
                    }
                }
                is GeminiResult.Error -> {
                    _loretoUiState.update {
                        it.copy(
                            isThinking = false,
                            missingApiKey = res.isAuthError,
                            errorMessage = res.message
                        )
                    }
                }
                is GeminiResult.Success -> {
                    val dto = res.data
                    val baseId = System.currentTimeMillis()
                    val proposals = dto.proposedTasks.mapIndexed { idx, taskDto ->
                        ProposedTaskItem(
                            id = baseId + idx + 1,
                            title = taskDto.title,
                            description = taskDto.description,
                            category = taskDto.category.ifBlank { "General" },
                            priority = TaskPriority.fromString(taskDto.priority),
                            dueDateTime = GeminiApiClient.parseIsoToEpochMillis(taskDto.dueDateTimeIso),
                            selected = true,
                            saved = false
                        )
                    }
                    val assistantMsg = LoretoChatMessage(
                        id = baseId + 100,
                        isFromUser = false,
                        text = dto.reply,
                        followUpQuestion = dto.followUpQuestion,
                        proposedTasks = proposals
                    )
                    _loretoUiState.update {
                        it.copy(
                            messages = it.messages + assistantMsg,
                            isThinking = false,
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    fun toggleProposedTask(messageId: Long, proposalId: Long) {
        _loretoUiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id != messageId) msg
                    else msg.copy(
                        proposedTasks = msg.proposedTasks.map { prop ->
                            if (prop.id == proposalId && !prop.saved) prop.copy(selected = !prop.selected)
                            else prop
                        }
                    )
                }
            )
        }
    }

    fun saveSelectedProposedTasks(messageId: Long) {
        val targetMsg = _loretoUiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val toSave = targetMsg.proposedTasks.filter { it.selected && !it.saved }
        if (toSave.isEmpty()) return

        viewModelScope.launch {
            val saved = repository.saveProposedTasks(toSave)
            _loretoUiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.id != messageId) msg
                        else msg.copy(
                            proposedTasks = msg.proposedTasks.map { prop ->
                                if (prop.selected) prop.copy(saved = true) else prop
                            }
                        )
                    }
                )
            }
            _tasksUiState.update {
                it.copy(
                    selectedTab = TaskTab.PENDING,
                    snackbarMessage = "${saved.size} tarea(s) guardadas con sus recordatorios."
                )
            }
            if (IslandStateBus.isServiceRunning.value) {
                IslandStateBus.postQuickFeedback(
                    title = "${islandSettings.value.wakeWord} guardó ${saved.size} tarea(s)",
                    subtitle = saved.firstOrNull()?.title.orEmpty()
                )
            }
        }
    }

    fun setForceExpandedPreview(expanded: Boolean) {
        IslandStateBus.setForceExpandedForCalibration(expanded)
    }

    fun triggerTestNotification() {
        if (!IslandStateBus.isServiceRunning.value) {
            _tasksUiState.update { it.copy(snackbarMessage = "Activa primero la Dynamic Island arriba.") }
            return
        }
        IslandStateBus.setForceExpandedForCalibration(false)
        IslandStateBus.postNotification(
            IslandEvent.IncomingNotification(
                key = "test_${System.currentTimeMillis()}",
                packageName = app.packageName,
                appName = "WhatsApp (Prueba)",
                sender = "Proveedor Caracas",
                message = "Listo el pedido de insumos, puedes pasar hoy a las 3:00 pm."
            )
        )
    }

    fun triggerTestReminder() {
        if (!IslandStateBus.isServiceRunning.value) {
            _tasksUiState.update { it.copy(snackbarMessage = "Activa primero la Dynamic Island arriba.") }
            return
        }
        IslandStateBus.setForceExpandedForCalibration(false)
        IslandStateBus.postTaskReminder(
            IslandEvent.TaskReminderAlert(
                taskId = -1L,
                title = "Llamar al proveedor y confirmar envío",
                category = "Negocio",
                priority = TaskPriority.URGENT,
                isPreview = true
            )
        )
    }

    fun triggerDemoDelivery() {
        if (!IslandStateBus.isServiceRunning.value) {
            _tasksUiState.update { it.copy(snackbarMessage = "Activa primero la Dynamic Island arriba.") }
            return
        }
        IslandStateBus.setForceExpandedForCalibration(false)
        IslandStateBus.startOrUpdateActivity(
            item = LiveActivityItem(
                id = "demo-delivery",
                kind = ActivityKind.DELIVERY,
                title = "Pedido #1042",
                status = "En camino",
                subtitle = "Repartidor: Carlos M.",
                badgeText = "12 min",
                shortBadge = "12m",
                progress = 0.65f,
                accentColor = Color(0xFF30D158),
                actionLabel = "Recibido",
                isOngoing = true
            ),
            expandAlert = true
        )
    }

    fun triggerDemoTimer() {
        if (!IslandStateBus.isServiceRunning.value) {
            _tasksUiState.update { it.copy(snackbarMessage = "Activa primero la Dynamic Island arriba.") }
            return
        }
        IslandStateBus.setForceExpandedForCalibration(false)
        IslandStateBus.startOrUpdateActivity(
            item = LiveActivityItem(
                id = "demo-timer",
                kind = ActivityKind.TIMER,
                title = "Temporizador",
                status = "Entrenamiento HIIT",
                subtitle = "Reloj",
                badgeText = "04:30",
                shortBadge = "4:30",
                progress = 0.40f,
                accentColor = Color(0xFFFF9F0A),
                actionLabel = "Pausar",
                isOngoing = true
            ),
            expandAlert = false
        )
    }

    fun triggerDemoMusic() {
        if (!IslandStateBus.isServiceRunning.value) {
            _tasksUiState.update { it.copy(snackbarMessage = "Activa primero la Dynamic Island arriba.") }
            return
        }
        IslandStateBus.setForceExpandedForCalibration(false)
        IslandStateBus.startOrUpdateActivity(
            item = LiveActivityItem(
                id = "demo-music",
                kind = ActivityKind.MUSIC,
                title = "Modo Focus • Audio Espacial",
                status = "Spotify",
                subtitle = "Reproduciendo ahora",
                badgeText = "LIVE",
                shortBadge = "♪",
                progress = 0.78f,
                accentColor = Color(0xFF0A84FF),
                actionLabel = "Abrir",
                isPlaying = true,
                isOngoing = true
            ),
            expandAlert = false
        )
    }

    // --- Gemini & Apariencia ---

    fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isBlank()) {
            _geminiUiState.update {
                it.copy(
                    testResultSuccess = false,
                    testResultMessage = "Pega una API Key válida antes de guardar."
                )
            }
            return
        }
        val saved = secureKeyStore.saveGeminiApiKey(cleaned)
        if (!saved) {
            _geminiUiState.update {
                it.copy(
                    testResultSuccess = false,
                    testResultMessage = "Error de seguridad: Android Keystore no está disponible. Por seguridad la clave no se guardó en texto plano."
                )
            }
            return
        }
        _geminiUiState.update {
            it.copy(
                hasApiKey = true,
                maskedKey = secureKeyStore.getMaskedApiKey(),
                testResultSuccess = true,
                testResultMessage = "API Key guardada de forma cifrada con Android Keystore (AES-256)."
            )
        }
    }

    fun clearApiKey() {
        secureKeyStore.clearGeminiApiKey()
        _geminiUiState.update {
            it.copy(
                hasApiKey = false,
                maskedKey = "",
                testResultSuccess = null,
                testResultMessage = "API Key eliminada del dispositivo."
            )
        }
    }

    fun setGeminiModel(model: String) {
        viewModelScope.launch {
            settingsDataStore.setGeminiModel(model)
        }
    }

    fun testGeminiConnection(overrideKey: String? = null) {
        val keyToTest = overrideKey?.trim()?.takeIf { it.isNotBlank() }
            ?: secureKeyStore.getGeminiApiKey()
        val model = islandSettings.value.geminiModel

        viewModelScope.launch {
            _geminiUiState.update {
                it.copy(isTestingConnection = true, testResultMessage = null, testResultSuccess = null)
            }
            when (val res = repository.testGeminiConnection(keyToTest, model)) {
                is GeminiResult.MissingApiKey -> {
                    _geminiUiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testResultSuccess = false,
                            testResultMessage = "No hay API Key guardada. Pégala arriba primero."
                        )
                    }
                }
                is GeminiResult.Error -> {
                    _geminiUiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testResultSuccess = false,
                            testResultMessage = res.message
                        )
                    }
                }
                is GeminiResult.Success -> {
                    _geminiUiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testResultSuccess = true,
                            testResultMessage = res.data
                        )
                    }
                }
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsDataStore.setThemeMode(mode)
        }
    }

    // --- Actualizaciones In-App desde la nube ---

    fun saveUpdateManifestUrl(url: String) {
        val cleaned = url.trim()
        if (cleaned.isNotBlank() && !cleaned.startsWith("https://", ignoreCase = true)) {
            _updateUiState.update {
                it.copy(
                    isError = true,
                    statusMessage = "Por seguridad, la URL de actualización debe comenzar con https://"
                )
            }
            return
        }
        viewModelScope.launch {
            settingsDataStore.setUpdateManifestUrl(cleaned)
            _updateUiState.update {
                it.copy(
                    isError = false,
                    statusMessage = if (cleaned.isBlank()) "URL de actualizaciones limpiada." else "URL de actualizaciones guardada."
                )
            }
        }
    }

    fun checkForUpdates(silent: Boolean = false, overrideUrl: String? = null) {
        if (_updateUiState.value.isChecking || _updateUiState.value.isDownloading) return

        viewModelScope.launch {
            val url = overrideUrl?.trim()?.takeIf { it.isNotBlank() }
                ?: settingsDataStore.settingsFlow.first().updateManifestUrl

            if (!silent) {
                _updateUiState.update {
                    it.copy(isChecking = true, statusMessage = null, isError = false)
                }
            } else {
                _updateUiState.update { it.copy(isChecking = true) }
            }

            when (val res = updateManager.checkForUpdate(url)) {
                is UpdateCheckResult.NotConfigured -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = null,
                            isError = !silent,
                            statusMessage = if (silent) null else "Configura primero la URL HTTPS de tu version.json en GitHub Releases."
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = null,
                            isError = false,
                            statusMessage = if (silent) null else "Ya tienes la última versión instalada."
                        )
                    }
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = res.manifest,
                            isError = false,
                            statusMessage = "Nueva versión v${res.manifest.versionName} disponible."
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            isError = !silent,
                            statusMessage = if (silent) null else res.message
                        )
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: android.content.Context) {
        val manifest = _updateUiState.value.availableUpdate ?: return
        if (_updateUiState.value.isDownloading) return

        if (!updateManager.canRequestPackageInstalls()) {
            _updateUiState.update {
                it.copy(
                    needsUnknownSourcesPermission = true,
                    isError = false,
                    statusMessage = "Habilita 'Instalar aplicaciones desconocidas' para Loreto Island y vuelve a tocar Actualizar."
                )
            }
            updateManager.openInstallUnknownAppsSettings(context)
            return
        }

        // Si ya descargamos y verificamos este APK, abrir instalador directo
        val existing = _updateUiState.value.downloadedApk
        if (existing != null && existing.exists()) {
            updateManager.launchApkInstaller(context, existing)
            return
        }

        viewModelScope.launch {
            _updateUiState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    needsUnknownSourcesPermission = false,
                    isError = false,
                    statusMessage = "Descargando y verificando SHA-256..."
                )
            }

            when (val res = updateManager.downloadAndVerifyApk(manifest) { progress ->
                _updateUiState.update { it.copy(downloadProgress = progress) }
            }) {
                is UpdateDownloadResult.ReadyToInstall -> {
                    _updateUiState.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            downloadedApk = res.apkFile,
                            isError = false,
                            statusMessage = "SHA-256 verificado ✓ Abriendo instalador..."
                        )
                    }
                    val launched = updateManager.launchApkInstaller(context, res.apkFile)
                    if (!launched) {
                        _updateUiState.update {
                            it.copy(
                                isError = true,
                                statusMessage = "No se pudo abrir el instalador del sistema. Revisa permisos."
                            )
                        }
                    }
                }
                is UpdateDownloadResult.SecurityError -> {
                    _updateUiState.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 0f,
                            downloadedApk = null,
                            isError = true,
                            statusMessage = res.message
                        )
                    }
                }
                is UpdateDownloadResult.Error -> {
                    _updateUiState.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 0f,
                            isError = true,
                            statusMessage = res.message
                        )
                    }
                }
            }
        }
    }
}
