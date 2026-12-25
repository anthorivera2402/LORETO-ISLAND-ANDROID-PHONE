package com.anthony.auraisland.service

import android.app.KeyguardManager
import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.Color
import com.anthony.auraisland.island.ActivityKind
import com.anthony.auraisland.island.IslandStateBus
import com.anthony.auraisland.island.LiveActivityItem

class IslandNotificationListener : NotificationListenerService() {

    private val ignoredPackages = setOf(
        "android",
        "com.android.systemui",
        "com.miui.securitycenter",
        "com.xiaomi.misettings"
    )

    private val sensitivePackageHints = listOf(
        "authenticator",
        "authy",
        "bitwarden",
        "onepassword",
        "1password",
        "keepass",
        "dashlane",
        "lastpass",
        "banco",
        "bank",
        "banesco",
        "mercantil",
        "provincial",
        "bdv",
        "bnc",
        "bbva",
        "binance",
        "paypal",
        "zelle",
        "wallet"
    )

    private val deliveryPackageHints = listOf(
        "uber",
        "rappi",
        "pedidos",
        "yummy",
        "ridery",
        "didi",
        "indriver",
        "glovo",
        "doordash",
        "mercado"
    )

    private val otpKeywordRegex = Regex(
        pattern = """\b(otp|2fa|pin|token|clave\s+din[aá]mica|c[oó]digo\s+(de\s+)?(verificaci[oó]n|seguridad|acceso|confirmaci[oó]n)|verification\s+code|security\s+code|one[- ]time\s+password)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val digitCodeRegex = Regex("""\b\d{4,8}\b""")

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandStateBus.setNotificationListenerConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        IslandStateBus.setNotificationListenerConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return

        // 1. Nunca exponer notificaciones cuando el teléfono está bloqueado
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isKeyguardLocked == true) return

        if (pkg == packageName || pkg in ignoredPackages) return

        val notification = sbn.notification ?: return
        if (notification.visibility == Notification.VISIBILITY_SECRET) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val rawTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: ""
        val rawMessage = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: ""

        if (rawTitle.isBlank() && rawMessage.isBlank()) return

        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val normalizedProgress = if (progress >= 0 && progressMax > 0) {
            (progress.toFloat() / progressMax.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }

        val mediaToken = extractMediaSessionToken(notification)
        val kind = classifyNotification(pkg, notification, mediaToken != null, normalizedProgress != null)

        // Filtrar notificaciones ongoing genéricas del sistema que no sean Live Activities útiles
        val isOngoing = sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (isOngoing && kind == ActivityKind.MESSAGE) return

        val appName = resolveAppName(pkg)
        val appIcon = resolveAppIconBitmap(pkg)
        val isSensitive = kind == ActivityKind.MESSAGE &&
            isSensitiveNotification(pkg, notification.visibility, rawTitle, rawMessage)

        val safeTitle = if (isSensitive) appName else rawTitle.trim().ifBlank { appName }.take(64)
        val safeStatus = if (isSensitive) {
            "Contenido sensible protegido (Privado / 2FA)"
        } else {
            rawMessage.trim().ifBlank { appName }.take(180)
        }

        val isPlaying = resolveMediaIsPlaying(mediaToken)
        val firstAction = notification.actions?.firstOrNull()

        val badgeText = when {
            normalizedProgress != null -> "${(normalizedProgress * 100).toInt()}%"
            kind == ActivityKind.MUSIC -> if (isPlaying) "LIVE" else "PAUSA"
            kind == ActivityKind.CALL -> "LLAMADA"
            kind == ActivityKind.TIMER -> "ACTIVO"
            kind == ActivityKind.DELIVERY -> "EN CAMINO"
            else -> "NUEVO"
        }

        val shortBadge = when {
            normalizedProgress != null -> "${(normalizedProgress * 100).toInt()}%"
            kind == ActivityKind.MUSIC -> if (isPlaying) "♪" else "❚❚"
            kind == ActivityKind.CALL -> "TEL"
            kind == ActivityKind.TIMER -> "⏱"
            kind == ActivityKind.DELIVERY -> "GO"
            else -> "•"
        }

        val item = LiveActivityItem(
            id = sbn.key,
            kind = kind,
            title = safeTitle,
            status = safeStatus,
            subtitle = appName,
            badgeText = badgeText,
            shortBadge = shortBadge,
            progress = normalizedProgress,
            accentColor = kind.defaultAccent(),
            actionLabel = firstAction?.title?.toString()?.trim()?.take(14)?.ifBlank { "Abrir" } ?: "Abrir",
            packageName = pkg,
            appIcon = appIcon,
            contentIntent = notification.contentIntent,
            primaryActionIntent = firstAction?.actionIntent ?: notification.contentIntent,
            mediaToken = mediaToken,
            isPlaying = isPlaying,
            isOngoing = isOngoing,
            timestamp = sbn.postTime
        )

        // Expandir automáticamente solo en llamadas o mensajes nuevos (música/delivery entran en COMPACT sin estorbar)
        val shouldExpand = kind == ActivityKind.CALL || kind == ActivityKind.MESSAGE
        IslandStateBus.startOrUpdateActivity(item, expandAlert = shouldExpand)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { IslandStateBus.endActivity(it) }
    }

    private fun extractMediaSessionToken(notification: Notification): MediaSession.Token? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notification.extras.getParcelable(
                    Notification.EXTRA_MEDIA_SESSION,
                    MediaSession.Token::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                notification.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveMediaIsPlaying(token: MediaSession.Token?): Boolean {
        if (token == null) return false
        return try {
            val controller = MediaController(this, token)
            controller.playbackState?.state == PlaybackState.STATE_PLAYING
        } catch (_: Exception) {
            true
        }
    }

    private fun classifyNotification(
        pkg: String,
        notification: Notification,
        hasMediaSession: Boolean,
        hasProgress: Boolean
    ): ActivityKind {
        val lowerPkg = pkg.lowercase()
        return when {
            notification.category == Notification.CATEGORY_CALL -> ActivityKind.CALL
            notification.category == Notification.CATEGORY_TRANSPORT || hasMediaSession -> ActivityKind.MUSIC
            notification.category == Notification.CATEGORY_ALARM ||
                lowerPkg.contains("clock") || lowerPkg.contains("deskclock") -> ActivityKind.TIMER
            hasProgress || deliveryPackageHints.any { lowerPkg.contains(it) } -> ActivityKind.DELIVERY
            else -> ActivityKind.MESSAGE
        }
    }

    private fun ActivityKind.defaultAccent(): Color = when (this) {
        ActivityKind.DELIVERY -> Color(0xFF30D158)
        ActivityKind.TIMER -> Color(0xFFFF9F0A)
        ActivityKind.MUSIC -> Color(0xFF0A84FF)
        ActivityKind.MESSAGE -> Color(0xFF64D2FF)
        ActivityKind.CALL -> Color(0xFF32D74B)
        ActivityKind.TASK_REMINDER -> Color(0xFFFB7185)
        ActivityKind.LORETO_VOICE -> Color(0xFFA78BFA)
        ActivityKind.FEEDBACK -> Color(0xFF34D399)
    }

    private fun isSensitiveNotification(
        pkg: String,
        visibility: Int,
        title: String,
        message: String
    ): Boolean {
        if (visibility == Notification.VISIBILITY_PRIVATE) return true
        val lowerPkg = pkg.lowercase()
        if (sensitivePackageHints.any { lowerPkg.contains(it) }) return true

        val combined = "$title $message"
        if (otpKeywordRegex.containsMatchIn(combined) && digitCodeRegex.containsMatchIn(combined)) {
            return true
        }
        return false
    }

    private fun resolveAppName(pkg: String): String {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    private fun resolveAppIconBitmap(pkg: String): Bitmap? {
        return try {
            val drawable = packageManager.getApplicationIcon(pkg)
            drawableToBitmap(drawable, 96)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetSizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, targetSizePx, targetSizePx, true)
        }
        val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
