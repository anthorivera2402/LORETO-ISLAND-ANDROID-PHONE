package com.anthony.auraisland.service

import android.app.KeyguardManager
import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.anthony.auraisland.island.IslandEvent
import com.anthony.auraisland.island.IslandStateBus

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

        // 1. Nunca exponer notificaciones de otras apps cuando el teléfono está bloqueado
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isKeyguardLocked == true) return

        // 2. Evitar bucle propio, ruido del sistema y notificaciones persistentes / resúmenes
        if (pkg == packageName || pkg in ignoredPackages) return

        val notification = sbn.notification ?: return
        if (notification.visibility == Notification.VISIBILITY_SECRET) return

        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (isOngoing || isGroupSummary) return

        val extras = notification.extras ?: return
        val rawTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: ""
        val rawMessage = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: ""

        if (rawTitle.isBlank() && rawMessage.isBlank()) return

        val appName = resolveAppName(pkg)
        val appIcon = resolveAppIconBitmap(pkg)

        // 3. Redactar automáticamente apps bancarias/2FA, notificaciones privadas o códigos OTP
        val isSensitive = isSensitiveNotification(pkg, notification.visibility, rawTitle, rawMessage)
        val safeSender = if (isSensitive) appName else rawTitle.trim().take(60)
        val safeMessage = if (isSensitive) {
            "Contenido sensible protegido (Privado / 2FA)"
        } else {
            rawMessage.trim().take(180)
        }

        IslandStateBus.postNotification(
            IslandEvent.IncomingNotification(
                key = sbn.key,
                packageName = pkg,
                appName = appName,
                sender = safeSender,
                message = safeMessage,
                appIcon = appIcon,
                contentIntent = notification.contentIntent,
                timestamp = sbn.postTime
            )
        )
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
