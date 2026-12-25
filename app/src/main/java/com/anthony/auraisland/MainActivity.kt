package com.anthony.auraisland

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anthony.auraisland.data.local.TaskEntity
import com.anthony.auraisland.data.preferences.AppThemeMode
import com.anthony.auraisland.ui.components.LoretoAssistantSheet
import com.anthony.auraisland.ui.components.TaskEditorSheet
import com.anthony.auraisland.ui.screens.AiSettingsScreen
import com.anthony.auraisland.ui.screens.CalibrationScreen
import com.anthony.auraisland.ui.screens.TasksScreen
import com.anthony.auraisland.ui.theme.AuraColors
import com.anthony.auraisland.ui.theme.AuraIslandTheme
import com.anthony.auraisland.ui.theme.appBackgroundBrush
import com.anthony.auraisland.ui.viewmodel.MainViewModel
import com.anthony.auraisland.util.AttachmentHelper
import kotlinx.coroutines.flow.MutableStateFlow

private enum class MainNavDestination(val label: String, val icon: ImageVector) {
    TASKS("Tareas", Icons.Rounded.CheckCircleOutline),
    ISLAND("Isla", Icons.Rounded.Tune),
    AI("Gemini IA", Icons.Rounded.AutoAwesome)
}

private enum class AssistLaunchTrigger { NONE, OPEN_LORETO, OPEN_LORETO_AND_LISTEN }

class MainActivity : ComponentActivity() {

    private val assistTriggerFlow = MutableStateFlow(AssistLaunchTrigger.NONE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            AuraIslandRootApp(
                assistTriggerFlow = assistTriggerFlow,
                onConsumeAssistTrigger = { assistTriggerFlow.value = AssistLaunchTrigger.NONE }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.action == Intent.ACTION_ASSIST -> {
                assistTriggerFlow.value = AssistLaunchTrigger.OPEN_LORETO_AND_LISTEN
            }
            intent.getBooleanExtra(EXTRA_OPEN_LORETO, false) -> {
                assistTriggerFlow.value = AssistLaunchTrigger.OPEN_LORETO
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_LORETO = "extra_open_loreto"
    }
}

@Composable
private fun AuraIslandRootApp(
    assistTriggerFlow: MutableStateFlow<AssistLaunchTrigger>,
    onConsumeAssistTrigger: () -> Unit,
    viewModel: MainViewModel = viewModel()
) {
    val settings by viewModel.islandSettings.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val filteredTasks by viewModel.filteredTasks.collectAsState()
    val categories by viewModel.availableCategories.collectAsState()
    val tasksUiState by viewModel.tasksUiState.collectAsState()
    val geminiUiState by viewModel.geminiUiState.collectAsState()
    val updateUiState by viewModel.updateUiState.collectAsState()
    val loretoUiState by viewModel.loretoUiState.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val isListenerConnected by viewModel.isListenerConnected.collectAsState()
    val isWakeWordListening by viewModel.isWakeWordListening.collectAsState()
    val forceExpandedPreview by viewModel.forceExpandedPreview.collectAsState()
    val assistTrigger by assistTriggerFlow.collectAsState()
    val context = LocalContext.current

    var currentTab by remember { mutableStateOf(MainNavDestination.TASKS) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Permiso runtime POST_NOTIFICATIONS en Android 13+
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    // Permiso runtime RECORD_AUDIO para Loreto
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted && !settings.wakeWordEnabled) {
            viewModel.setWakeWordEnabled(true)
        }
    }

    // Selector de archivos seguro (Storage Access Framework: imágenes, PDF, TXT, CSV)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachFileFromUri(uri, openSheetIfClosed = true)
        }
    }

    // Dictado por voz nativo para hablar con Loreto
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.openLoretoSheet(initialPrompt = spoken, autoSend = true)
            }
        }
    }

    fun launchVoiceDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-VE")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "${settings.wakeWord} te escucha...")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            viewModel.openLoretoSheet()
        }
    }

    // Manejar invocación como Asistente Digital (ACTION_ASSIST) o desde Dynamic Island
    LaunchedEffect(assistTrigger) {
        when (assistTrigger) {
            AssistLaunchTrigger.OPEN_LORETO -> {
                currentTab = MainNavDestination.TASKS
                viewModel.openLoretoSheet()
                onConsumeAssistTrigger()
            }
            AssistLaunchTrigger.OPEN_LORETO_AND_LISTEN -> {
                currentTab = MainNavDestination.TASKS
                viewModel.openLoretoSheet()
                launchVoiceDictation()
                onConsumeAssistTrigger()
            }
            AssistLaunchTrigger.NONE -> Unit
        }
    }

    // Revalidar permisos al volver desde los ajustes de MIUI / Android
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(tasksUiState.snackbarMessage) {
        val msg = tasksUiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val isDark = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    AuraIslandTheme(themeMode = settings.themeMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(appBackgroundBrush(isDark))
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (currentTab == MainNavDestination.TASKS) {
                        FloatingActionButton(
                            onClick = {
                                editingTask = null
                                showTaskSheet = true
                            },
                            containerColor = AuraColors.Cyan,
                            contentColor = Color(0xFF04131E)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Nueva tarea")
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                    ) {
                        MainNavDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = {
                                    currentTab = dest
                                    if (dest != MainNavDestination.ISLAND && forceExpandedPreview) {
                                        viewModel.setForceExpandedPreview(false)
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        MainNavDestination.TASKS -> {
                            TasksScreen(
                                uiState = tasksUiState,
                                allTasks = allTasks,
                                filteredTasks = filteredTasks,
                                categories = categories,
                                hasApiKey = geminiUiState.hasApiKey,
                                isIslandRunning = isServiceRunning,
                                permissionStatus = permissionStatus,
                                updateState = updateUiState,
                                wakeWord = settings.wakeWord,
                                onAiInputChange = viewModel::onAiInputChange,
                                onSubmitAiTask = viewModel::submitNaturalLanguageTask,
                                onOpenLoretoChat = { viewModel.openLoretoSheet() },
                                onQuickVoiceClick = { launchVoiceDictation() },
                                onQuickAttachClick = {
                                    filePickerLauncher.launch(AttachmentHelper.ALLOWED_MIME_TYPES)
                                },
                                onSelectTab = viewModel::selectTab,
                                onSelectPriority = viewModel::selectPriorityFilter,
                                onSelectCategory = viewModel::selectCategoryFilter,
                                onClearFilters = viewModel::clearFilters,
                                onToggleComplete = viewModel::toggleTaskCompleted,
                                onEditTask = { task ->
                                    editingTask = task
                                    showTaskSheet = true
                                },
                                onDeleteTask = viewModel::deleteTask,
                                onNavigateToCalibration = { currentTab = MainNavDestination.ISLAND },
                                onNavigateToAiSettings = { currentTab = MainNavDestination.AI }
                            )
                        }
                        MainNavDestination.ISLAND -> {
                            CalibrationScreen(
                                settings = settings,
                                permissionStatus = permissionStatus,
                                isServiceRunning = isServiceRunning,
                                isListenerConnected = isListenerConnected,
                                isWakeWordListening = isWakeWordListening,
                                forceExpandedPreview = forceExpandedPreview,
                                onRequestPostNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onRequestRecordAudio = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onToggleIslandService = { enable ->
                                    viewModel.toggleIslandService(enable)
                                },
                                onToggleWakeWord = { enable ->
                                    viewModel.setWakeWordEnabled(enable)
                                },
                                onSaveWakeWord = viewModel::setWakeWord,
                                onToggleForceExpanded = viewModel::setForceExpandedPreview,
                                onTestNotification = viewModel::triggerTestNotification,
                                onTestReminder = viewModel::triggerTestReminder,
                                onDemoDelivery = viewModel::triggerDemoDelivery,
                                onDemoTimer = viewModel::triggerDemoTimer,
                                onDemoMusic = viewModel::triggerDemoMusic,
                                onUpdateCalibration = { x, y, cw, ch, ew, eh, gap ->
                                    viewModel.updateCalibration(x, y, cw, ch, ew, eh, gap)
                                },
                                onToggleKeylineTint = viewModel::setShowKeylineTint,
                                onSetAutoCollapse = viewModel::setAutoCollapseSeconds,
                                onResetCalibration = viewModel::resetCalibration
                            )
                        }
                        MainNavDestination.AI -> {
                            AiSettingsScreen(
                                settings = settings,
                                geminiState = geminiUiState,
                                updateState = updateUiState,
                                onSaveApiKey = viewModel::saveApiKey,
                                onClearApiKey = viewModel::clearApiKey,
                                onSelectModel = viewModel::setGeminiModel,
                                onTestConnection = viewModel::testGeminiConnection,
                                onSelectTheme = viewModel::setThemeMode,
                                onSaveUpdateUrl = viewModel::saveUpdateManifestUrl,
                                onCheckUpdates = { overrideUrl ->
                                    viewModel.checkForUpdates(silent = false, overrideUrl = overrideUrl)
                                },
                                onDownloadAndInstallUpdate = {
                                    viewModel.downloadAndInstallUpdate(context)
                                }
                            )
                        }
                    }
                }
            }

            if (showTaskSheet) {
                TaskEditorSheet(
                    editingTask = editingTask,
                    onDismiss = {
                        showTaskSheet = false
                        editingTask = null
                    },
                    onSave = { title, description, priority, category, dueDateTime ->
                        viewModel.saveManualTask(
                            existingId = editingTask?.id ?: 0L,
                            title = title,
                            description = description,
                            priority = priority,
                            category = category,
                            dueDateTime = dueDateTime,
                            isCompleted = editingTask?.isCompleted ?: false
                        )
                        showTaskSheet = false
                        editingTask = null
                    },
                    onDelete = { task ->
                        viewModel.deleteTask(task)
                        showTaskSheet = false
                        editingTask = null
                    }
                )
            }

            if (loretoUiState.isSheetOpen) {
                LoretoAssistantSheet(
                    wakeWord = settings.wakeWord,
                    uiState = loretoUiState,
                    onDismiss = viewModel::closeLoretoSheet,
                    onClearChat = viewModel::clearLoretoConversation,
                    onInputChange = viewModel::onLoretoInputChange,
                    onAttachClick = {
                        filePickerLauncher.launch(AttachmentHelper.ALLOWED_MIME_TYPES)
                    },
                    onRemoveAttachment = viewModel::removePendingAttachment,
                    onMicClick = { launchVoiceDictation() },
                    onSend = { viewModel.sendToLoreto() },
                    onToggleProposedTask = viewModel::toggleProposedTask,
                    onSaveSelectedTasks = viewModel::saveSelectedProposedTasks,
                    onGoToAiSettings = { currentTab = MainNavDestination.AI }
                )
            }
        }
    }
}
