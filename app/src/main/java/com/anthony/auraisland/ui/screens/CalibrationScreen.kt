package com.anthony.auraisland.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anthony.auraisland.data.preferences.IslandSettings
import com.anthony.auraisland.ui.theme.AuraColors
import com.anthony.auraisland.ui.theme.GlassCard
import com.anthony.auraisland.util.PermissionHelper
import com.anthony.auraisland.util.PermissionStatus
import kotlin.math.roundToInt

@Composable
fun CalibrationScreen(
    settings: IslandSettings,
    permissionStatus: PermissionStatus,
    isServiceRunning: Boolean,
    isListenerConnected: Boolean,
    isWakeWordListening: Boolean,
    forceExpandedPreview: Boolean,
    onRequestPostNotifications: () -> Unit,
    onRequestRecordAudio: () -> Unit,
    onToggleIslandService: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSaveWakeWord: (String) -> Unit,
    onToggleForceExpanded: (Boolean) -> Unit,
    onTestNotification: () -> Unit,
    onTestReminder: () -> Unit,
    onDemoDelivery: () -> Unit,
    onDemoTimer: () -> Unit,
    onDemoMusic: () -> Unit,
    onUpdateCalibration: (
        offsetX: Float?,
        offsetY: Float?,
        collapsedW: Float?,
        collapsedH: Float?,
        expandedW: Float?,
        expandedH: Float?,
        cameraGap: Float?
    ) -> Unit,
    onToggleKeylineTint: (Boolean) -> Unit,
    onSetAutoCollapse: (Int) -> Unit,
    onResetCalibration: () -> Unit
) {
    val context = LocalContext.current
    var wakeWordDraft by remember(settings.wakeWord) { mutableStateOf(settings.wakeWord) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Dynamic Island y Permisos",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Calibra la píldora sobre la cámara frontal y asegura su estabilidad en MIUI / HyperOS.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Control Maestro del Overlay + Pruebas en vivo
        item {
            GlassCard(accentBorder = isServiceRunning) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Servicio Dynamic Island",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isServiceRunning) {
                                    "Activo · Listener notificaciones: ${if (isListenerConnected) "conectado" else "en espera"}"
                                } else {
                                    "Desactivado · Actívalo tras otorgar permiso de overlay"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isServiceRunning) AuraColors.Emerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isServiceRunning,
                            onCheckedChange = { wantEnable ->
                                onToggleIslandService(wantEnable)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Mantener expandida para calibrar tamaño",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = forceExpandedPreview,
                            enabled = isServiceRunning,
                            onCheckedChange = onToggleForceExpanded
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestNotification,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Probar Notif.", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = onTestReminder,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Probar Alarma", fontSize = 12.sp)
                        }
                    }

                    Text(
                        text = "Simulador 3 Live Activities simultáneas (iPhone 18 Pro)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.Cyan
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDemoDelivery,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text("1. Delivery", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = onDemoTimer,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text("2. Timer", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = onDemoMusic,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text("3. Música", fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }

        // Asistente de Voz Loreto (Tipo Siri: palabra clave + toque largo + Asistente MIUI)
        item {
            GlassCard(accentBorder = settings.wakeWordEnabled) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = AuraColors.Violet,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Asistente de voz «${settings.wakeWord}»",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = when {
                                        isWakeWordListening -> "Escuchando «${settings.wakeWord}» (se pausa al apagar pantalla)"
                                        settings.wakeWordEnabled -> "Activado · Activa la Isla para iniciar escucha"
                                        else -> "Mantén presionada la Isla o usa el botón asistente"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isWakeWordListening) AuraColors.Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Switch(
                            checked = settings.wakeWordEnabled,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable && !permissionStatus.recordAudioGranted) {
                                    onRequestRecordAudio()
                                } else {
                                    onToggleWakeWord(wantEnable)
                                }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = wakeWordDraft,
                            onValueChange = { wakeWordDraft = it },
                            label = { Text("Palabra de activación") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSaveWakeWord(wakeWordDraft) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Guardar", fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = { PermissionHelper.openDefaultAssistantSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Assistant, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Elegir Loreto Island como Asistente de MIUI", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Text(
                        text = "Tip tipo Siri: al elegir Loreto Island como Asistente Digital, mantener presionado el botón de encendido 0.5 s (o mantener presionada la Dynamic Island en cualquier app) invoca a ${settings.wakeWord} al instante sin gastar batería extra.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Checklist de permisos Xiaomi / Redmi / HyperOS
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Checklist de Permisos (${permissionStatus.completedCount}/4)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (permissionStatus.isXiaomiDevice) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AuraColors.Amber.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Xiaomi / MIUI",
                                    color = AuraColors.Amber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    PermissionRow(
                        icon = Icons.Rounded.Layers,
                        title = "1. Mostrar sobre otras aplicaciones",
                        subtitle = "Necesario para dibujar la Dynamic Island flotante.",
                        granted = permissionStatus.overlayGranted,
                        actionLabel = "Abrir ajuste",
                        onAction = { PermissionHelper.openOverlaySettings(context) }
                    )

                    PermissionRow(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "2. Acceso a notificaciones",
                        subtitle = "Permite capturar alertas de WhatsApp y otras apps en la Isla.",
                        granted = permissionStatus.notificationListenerGranted,
                        actionLabel = "Habilitar",
                        onAction = { PermissionHelper.openNotificationListenerSettings(context) }
                    )

                    PermissionRow(
                        icon = Icons.Rounded.Alarm,
                        title = "3. Notificaciones y Alarmas exactas",
                        subtitle = buildString {
                            append("Notificaciones Android 13+: ${if (permissionStatus.postNotificationsGranted) "OK" else "Pendiente"}")
                            append(" · Alarmas exactas: ${if (permissionStatus.exactAlarmsGranted) "OK" else "Pendiente"}")
                        },
                        granted = permissionStatus.postNotificationsGranted && permissionStatus.exactAlarmsGranted,
                        actionLabel = if (!permissionStatus.postNotificationsGranted) "Permitir" else "Alarmas",
                        onAction = {
                            if (!permissionStatus.postNotificationsGranted) {
                                onRequestPostNotifications()
                            } else {
                                PermissionHelper.openExactAlarmSettings(context)
                            }
                        }
                    )

                    PermissionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "4. Sin optimización de batería",
                        subtitle = "Evita que Android o MIUI detengan el servicio en segundo plano.",
                        granted = permissionStatus.batteryOptimizationIgnored,
                        actionLabel = "Desactivar",
                        onAction = { PermissionHelper.openBatteryOptimizationSettings(context) }
                    )

                    PermissionRow(
                        icon = Icons.Rounded.Mic,
                        title = "5. Micrófono para «${settings.wakeWord}»",
                        subtitle = "Necesario para toque largo en la Isla y escucha por palabra clave.",
                        granted = permissionStatus.recordAudioGranted,
                        actionLabel = "Permitir",
                        onAction = onRequestRecordAudio
                    )

                    // Sección dedicada para Xiaomi / MIUI 14 / HyperOS
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AuraColors.Amber.copy(alpha = 0.10f))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = AuraColors.Amber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ajustes clave para Xiaomi / POCO / Redmi (MIUI & HyperOS)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AuraColors.Amber
                                )
                            }
                            Text(
                                text = "En MIUI 14 / HyperOS activa también Inicio Automático y en 'Otros permisos' habilita \"Mostrar ventanas emergentes mientras se ejecuta en segundo plano\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { PermissionHelper.openXiaomiAutostartSettings(context) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AuraColors.Amber.copy(alpha = 0.22f),
                                        contentColor = AuraColors.Amber
                                    )
                                ) {
                                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Inicio Automático", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Button(
                                    onClick = { PermissionHelper.openXiaomiOtherPermissions(context) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AuraColors.Cyan.copy(alpha = 0.20f),
                                        contentColor = AuraColors.Cyan
                                    )
                                ) {
                                    Text("Otros permisos MIUI", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sliders de calibración en tiempo real
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Calibración en tiempo real",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = onResetCalibration) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Preset Redmi", fontSize = 12.sp)
                        }
                    }

                    CalibrationSlider(
                        label = "Posición X (Horizontal)",
                        value = settings.offsetXDp,
                        valueRange = -100f..100f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(it, null, null, null, null, null, null) }
                    )

                    CalibrationSlider(
                        label = "Posición Y (Vertical sobre cámara)",
                        value = settings.offsetYDp,
                        valueRange = -20f..80f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(null, it, null, null, null, null, null) }
                    )

                    CalibrationSlider(
                        label = "Ancho central de cámara (Punch-hole)",
                        value = settings.cameraGapDp,
                        valueRange = 24f..72f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(null, null, null, null, null, null, it) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Borde iluminado dinámico (keylineTint)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = settings.showKeylineTint,
                            onCheckedChange = onToggleKeylineTint
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Estado Colapsado (Píldora)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.Cyan
                    )

                    CalibrationSlider(
                        label = "Ancho colapsado",
                        value = settings.collapsedWidthDp,
                        valueRange = 80f..220f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(null, null, it, null, null, null, null) }
                    )

                    CalibrationSlider(
                        label = "Alto colapsado",
                        value = settings.collapsedHeightDp,
                        valueRange = 24f..56f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(null, null, null, it, null, null, null) }
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Estado Expandido (Alertas y Live Activities)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.Violet
                    )

                    CalibrationSlider(
                        label = "Ancho expandido",
                        value = settings.expandedWidthDp,
                        valueRange = 260f..390f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(null, null, null, null, it, null, null) }
                    )

                    CalibrationSlider(
                        label = "Alto expandido",
                        value = settings.expandedHeightDp,
                        valueRange = 110f..230f,
                        unit = "dp",
                        onValueChange = { onUpdateCalibration(null, null, null, null, null, it, null) }
                    )

                    CalibrationSlider(
                        label = "Auto-colapsar notificaciones",
                        value = settings.autoCollapseSeconds.toFloat(),
                        valueRange = 3f..15f,
                        unit = "s",
                        onValueChange = { onSetAutoCollapse(it.roundToInt()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val statusColor = if (granted) AuraColors.Emerald else AuraColors.Amber

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(statusColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 13.sp
                )
                if (!granted) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = AuraColors.Amber,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.5.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (granted) "Revisar" else actionLabel,
                color = if (granted) MaterialTheme.colorScheme.onSurfaceVariant else AuraColors.Cyan,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "${value.roundToInt()} $unit",
                style = MaterialTheme.typography.labelMedium,
                color = AuraColors.Cyan
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}
