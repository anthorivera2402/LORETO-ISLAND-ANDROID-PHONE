package com.anthony.auraisland.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.anthony.auraisland.AuraIslandApp
import com.anthony.auraisland.MainActivity
import com.anthony.auraisland.R
import com.anthony.auraisland.data.local.TaskEntity
import com.anthony.auraisland.data.preferences.IslandSettings
import com.anthony.auraisland.island.DynamicIslandOverlayContent
import com.anthony.auraisland.island.IslandEvent
import com.anthony.auraisland.island.IslandStateBus
import com.anthony.auraisland.island.OverlayLifecycleOwner
import com.anthony.auraisland.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class DynamicIslandService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private var overlayRoot: FrameLayout? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val isExpandedFlow = MutableStateFlow(false)
    private val settingsFlow = MutableStateFlow(IslandSettings.XIAOMI_DEFAULT)
    private val pendingTasksFlow = MutableStateFlow<List<TaskEntity>>(emptyList())

    private var autoCollapseJob: Job? = null
    private var voiceEngine: LoretoVoiceEngine? = null
    private var screenReceiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        if (!Settings.canDrawOverlays(this)) {
            IslandStateBus.setServiceRunning(false)
            stopSelf()
            return
        }

        startForegroundNotification()
        IslandStateBus.setServiceRunning(true)

        val app = application as AuraIslandApp

        initLoretoVoiceEngine()
        registerScreenStateReceiver()

        serviceScope.launch {
            app.settingsDataStore.settingsFlow.collectLatest { settings ->
                settingsFlow.value = settings
                updateWindowPosition(settings)
                voiceEngine?.configureWakeWord(settings.wakeWordEnabled, settings.wakeWord)
            }
        }

        serviceScope.launch {
            app.taskRepository.pendingTasks.collectLatest { tasks ->
                pendingTasksFlow.value = tasks
            }
        }

        serviceScope.launch {
            IslandStateBus.forceExpandedForCalibration.collectLatest { forceExpanded ->
                if (forceExpanded) {
                    autoCollapseJob?.cancel()
                    isExpandedFlow.value = true
                } else if (IslandStateBus.activeEvent.value is IslandEvent.None) {
                    isExpandedFlow.value = false
                }
            }
        }

        serviceScope.launch {
            IslandStateBus.activeEvent.collectLatest { event ->
                when (event) {
                    IslandEvent.None -> {
                        if (!IslandStateBus.forceExpandedForCalibration.value) {
                            isExpandedFlow.value = false
                        }
                    }
                    is IslandEvent.IncomingNotification -> {
                        if (!isDeviceLocked()) {
                            isExpandedFlow.value = true
                            scheduleAutoCollapse(settingsFlow.value.autoCollapseSeconds * 1000L, clearEvent = true)
                        } else {
                            IslandStateBus.clearEvent()
                        }
                    }
                    is IslandEvent.QuickFeedback -> {
                        isExpandedFlow.value = true
                        scheduleAutoCollapse(3500L, clearEvent = true)
                    }
                    is IslandEvent.TaskReminderAlert -> {
                        isExpandedFlow.value = true
                        scheduleAutoCollapse(25_000L, clearEvent = false)
                    }
                    is IslandEvent.LoretoListening -> {
                        autoCollapseJob?.cancel()
                        isExpandedFlow.value = true
                    }
                }
            }
        }

        attachOverlayView()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        autoCollapseJob?.cancel()
        unregisterScreenStateReceiver()
        voiceEngine?.destroy()
        voiceEngine = null
        detachOverlayView()
        IslandStateBus.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundNotification() {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DynamicIslandService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, AuraIslandApp.CHANNEL_ISLAND_SERVICE)
            .setSmallIcon(R.drawable.ic_island_notification)
            .setContentTitle("Aura Island activa")
            .setContentText("Mostrando recordatorios y notificaciones en la Isla Dinámica")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Detener", stopPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(FOREGROUND_NOTIFICATION_ID, notification)
        }
    }

    private fun attachOverlayView() {
        if (overlayRoot != null) return

        val lifecycleOwner = OverlayLifecycleOwner().also { it.onCreate() }
        overlayLifecycleOwner = lifecycleOwner

        val container = object : FrameLayout(this) {
            override fun onTouchEvent(event: MotionEvent?): Boolean {
                if (event?.action == MotionEvent.ACTION_OUTSIDE && isExpandedFlow.value) {
                    if (!IslandStateBus.forceExpandedForCalibration.value) {
                        collapseIsland(clearEvent = IslandStateBus.activeEvent.value !is IslandEvent.TaskReminderAlert)
                    }
                }
                return super.onTouchEvent(event)
            }
        }

        container.setViewTreeLifecycleOwner(lifecycleOwner)
        container.setViewTreeViewModelStoreOwner(lifecycleOwner)
        container.setViewTreeSavedStateRegistryOwner(lifecycleOwner)

        val app = application as AuraIslandApp

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val settings by settingsFlow.collectAsState()
                val expanded by isExpandedFlow.collectAsState()
                val activeEvent by IslandStateBus.activeEvent.collectAsState()
                val pendingTasks by pendingTasksFlow.collectAsState()
                val wakeWordActive by IslandStateBus.isWakeWordListening.collectAsState()

                val todayCount = pendingTasks.count { task ->
                    DateTimeUtils.isToday(task.dueDateTime) || DateTimeUtils.isOverdue(task.dueDateTime)
                }.let { count ->
                    if (count == 0) pendingTasks.size else count
                }
                val nextTask = pendingTasks.firstOrNull()

                DynamicIslandOverlayContent(
                    settings = settings,
                    isExpanded = expanded,
                    activeEvent = activeEvent,
                    pendingTodayCount = todayCount,
                    nextPendingTask = nextTask,
                    isWakeWordActive = wakeWordActive,
                    onToggleExpand = {
                        if (isDeviceLocked()) {
                            collapseIsland(clearEvent = false)
                        } else {
                            autoCollapseJob?.cancel()
                            val nextState = !isExpandedFlow.value
                            isExpandedFlow.value = nextState
                            if (nextState && activeEvent is IslandEvent.None && !IslandStateBus.forceExpandedForCalibration.value) {
                                scheduleAutoCollapse(8000L, clearEvent = false)
                            }
                        }
                    },
                    onLongPressLoreto = {
                        if (!isDeviceLocked()) {
                            vibrateSubtle()
                            voiceEngine?.startActiveCommandCapture()
                        }
                    },
                    onCollapse = {
                        voiceEngine?.cancelActiveCapture()
                        IslandStateBus.setForceExpandedForCalibration(false)
                        collapseIsland(clearEvent = true)
                    },
                    onCompleteTask = { taskId ->
                        serviceScope.launch {
                            if (taskId > 0L) {
                                app.taskRepository.setTaskCompleted(taskId, true)
                                dismissSystemReminderNotification(taskId)
                            }
                            IslandStateBus.postQuickFeedback(
                                title = "Tarea completada",
                                subtitle = "¡Excelente! Marcada como lista.",
                                isSuccess = true
                            )
                        }
                    },
                    onSnoozeTask = { taskId ->
                        serviceScope.launch {
                            if (taskId > 0L) {
                                app.taskRepository.snoozeTask(taskId, 10)
                                dismissSystemReminderNotification(taskId)
                            }
                            IslandStateBus.postQuickFeedback(
                                title = "Pospuesta 10 min",
                                subtitle = "Te avisaremos nuevamente en 10 minutos.",
                                isSuccess = true
                            )
                        }
                    },
                    onOpenNotification = { notif ->
                        try {
                            notif.contentIntent?.send()
                        } catch (_: Exception) {
                            packageManager.getLaunchIntentForPackage(notif.packageName)?.let { launch ->
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                startActivity(launch)
                            }
                        }
                        collapseIsland(clearEvent = true)
                    },
                    onOpenApp = {
                        val openIntent = Intent(this@DynamicIslandService, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        startActivity(openIntent)
                        collapseIsland(clearEvent = false)
                    }
                )
            }
        }

        container.addView(composeView)

        val initialSettings = settingsFlow.value
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dpToPx(initialSettings.offsetXDp)
            y = dpToPx(initialSettings.offsetYDp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        layoutParams = params
        overlayRoot = container

        try {
            windowManager.addView(container, params)
        } catch (_: Exception) {
            detachOverlayView()
            stopSelf()
        }
    }

    private fun updateWindowPosition(settings: IslandSettings) {
        val root = overlayRoot ?: return
        val params = layoutParams ?: return
        val newX = dpToPx(settings.offsetXDp)
        val newY = dpToPx(settings.offsetYDp)
        if (params.x != newX || params.y != newY) {
            params.x = newX
            params.y = newY
            try {
                windowManager.updateViewLayout(root, params)
            } catch (_: Exception) {
                // Ignorar si la vista ya fue removida
            }
        }
    }

    private fun detachOverlayView() {
        overlayRoot?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayRoot = null
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
    }

    private fun scheduleAutoCollapse(delayMillis: Long, clearEvent: Boolean) {
        autoCollapseJob?.cancel()
        autoCollapseJob = serviceScope.launch {
            delay(delayMillis)
            if (!IslandStateBus.forceExpandedForCalibration.value) {
                collapseIsland(clearEvent = clearEvent)
            }
        }
    }

    private fun collapseIsland(clearEvent: Boolean) {
        autoCollapseJob?.cancel()
        isExpandedFlow.value = false
        if (clearEvent) {
            IslandStateBus.clearEvent()
        }
    }

    private fun dismissSystemReminderNotification(taskId: Long) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(REMINDER_NOTIF_BASE_ID + taskId.toInt())
    }

    private fun initLoretoVoiceEngine() {
        voiceEngine = LoretoVoiceEngine(
            context = this,
            onWakeWordTriggered = { vibrateSubtle() },
            onPartialCommand = { partial ->
                IslandStateBus.postLoretoListening(
                    statusText = "${settingsFlow.value.wakeWord} te escucha...",
                    partialTranscript = partial
                )
            },
            onCommandCaptured = { command ->
                IslandStateBus.postQuickFeedback(
                    title = "${settingsFlow.value.wakeWord} analizando...",
                    subtitle = command,
                    isSuccess = true
                )
                IslandStateBus.dispatchLoretoVoiceCommand(command)
                val openIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_OPEN_LORETO, true)
                }
                try {
                    startActivity(openIntent)
                } catch (_: Exception) {
                }
            },
            onVoiceError = { err ->
                IslandStateBus.postQuickFeedback(
                    title = settingsFlow.value.wakeWord,
                    subtitle = err,
                    isSuccess = false
                )
            }
        )
    }

    private fun registerScreenStateReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> voiceEngine?.onScreenStateChanged(false)
                    Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                        voiceEngine?.onScreenStateChanged(!isDeviceLocked())
                    }
                }
            }
        }
        screenReceiver = receiver
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun unregisterScreenStateReceiver() {
        screenReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        screenReceiver = null
    }

    private fun vibrateSubtle() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(32, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.vibrate(VibrationEffect.createOneShot(32, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) {
        }
    }

    private fun isDeviceLocked(): Boolean {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardLocked == true
    }

    private fun dpToPx(dp: Float): Int {
        return (dp * resources.displayMetrics.density).roundToInt()
    }

    companion object {
        const val ACTION_START = "com.anthony.auraisland.ACTION_START_ISLAND"
        const val ACTION_STOP = "com.anthony.auraisland.ACTION_STOP_ISLAND"
        const val FOREGROUND_NOTIFICATION_ID = 4001
        const val REMINDER_NOTIF_BASE_ID = 5000

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, DynamicIslandService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DynamicIslandService::class.java)
            context.stopService(intent)
        }
    }
}
