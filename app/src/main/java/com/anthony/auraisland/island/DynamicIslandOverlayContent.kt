package com.anthony.auraisland.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anthony.auraisland.data.local.TaskEntity
import com.anthony.auraisland.data.model.TaskPriority
import com.anthony.auraisland.data.preferences.IslandSettings
import com.anthony.auraisland.util.DateTimeUtils

private val PillBlack = Color(0xFF04060A)
private val AccentCyan = Color(0xFF38BDF8)
private val AccentViolet = Color(0xFFA78BFA)
private val AccentEmerald = Color(0xFF34D399)
private val AccentAmber = Color(0xFFFBBF24)
private val AccentCoral = Color(0xFFFB7185)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandOverlayContent(
    settings: IslandSettings,
    isExpanded: Boolean,
    activeEvent: IslandEvent,
    pendingTodayCount: Int,
    nextPendingTask: TaskEntity?,
    isWakeWordActive: Boolean = false,
    onToggleExpand: () -> Unit,
    onLongPressLoreto: () -> Unit = {},
    onCollapse: () -> Unit,
    onCompleteTask: (Long) -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onOpenNotification: (IslandEvent.IncomingNotification) -> Unit,
    onOpenApp: () -> Unit
) {
    // Física elástica característica de la Dynamic Island
    val islandSpring = remember {
        spring<Dp>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val islandContentSpring = remember {
        spring<IntSize>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    val targetWidth = if (isExpanded) settings.expandedWidthDp.dp else settings.collapsedWidthDp.dp
    val targetHeight = if (isExpanded) settings.expandedHeightDp.dp else settings.collapsedHeightDp.dp
    val targetCorner = if (isExpanded) 36.dp else 50.dp

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = islandSpring,
        label = "islandWidth"
    )
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = islandSpring,
        label = "islandHeight"
    )
    val animatedCorner by animateDpAsState(
        targetValue = targetCorner,
        animationSpec = islandSpring,
        label = "islandCorner"
    )

    val borderColor = when (activeEvent) {
        is IslandEvent.TaskReminderAlert -> AccentCoral.copy(alpha = 0.45f)
        is IslandEvent.IncomingNotification -> AccentCyan.copy(alpha = 0.35f)
        is IslandEvent.QuickFeedback -> AccentEmerald.copy(alpha = 0.35f)
        is IslandEvent.LoretoListening -> AccentViolet.copy(alpha = 0.72f)
        IslandEvent.None -> Color.White.copy(alpha = 0.1f)
    }

    val shape = RoundedCornerShape(animatedCorner)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .animateContentSize(animationSpec = islandContentSpring)
            .size(width = animatedWidth, height = animatedHeight)
            .clip(shape)
            .background(Color.Black)
            .border(width = 0.8.dp, color = borderColor, shape = shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggleExpand,
                onLongClick = onLongPressLoreto
            )
            .padding(horizontal = if (isExpanded) 16.dp else 10.dp, vertical = if (isExpanded) 14.dp else 4.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
            },
            label = "islandContentState"
        ) { expanded ->
            if (!expanded) {
                CollapsedPillContent(
                    activeEvent = activeEvent,
                    pendingTodayCount = pendingTodayCount,
                    nextPendingTask = nextPendingTask,
                    isWakeWordActive = isWakeWordActive
                )
            } else {
                ExpandedIslandContent(
                    activeEvent = activeEvent,
                    pendingTodayCount = pendingTodayCount,
                    nextPendingTask = nextPendingTask,
                    onCollapse = onCollapse,
                    onCompleteTask = onCompleteTask,
                    onSnoozeTask = onSnoozeTask,
                    onOpenNotification = onOpenNotification,
                    onOpenApp = onOpenApp
                )
            }
        }
    }
}

@Composable
private fun CollapsedPillContent(
    activeEvent: IslandEvent,
    pendingTodayCount: Int,
    nextPendingTask: TaskEntity?,
    isWakeWordActive: Boolean
) {
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val hasSoonReminder = nextPendingTask != null &&
        (DateTimeUtils.isOverdue(nextPendingTask.dueDateTime) || DateTimeUtils.isDueWithinMinutes(nextPendingTask.dueDateTime, 60))

    // Deja el centro libre para el recorte (punch-hole) de la cámara frontal
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Indicador izquierdo
        when (activeEvent) {
            is IslandEvent.TaskReminderAlert -> {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = AccentCoral,
                    modifier = Modifier
                        .size(16.dp)
                        .alpha(pulseAlpha)
                )
            }
            is IslandEvent.IncomingNotification -> {
                if (activeEvent.appIcon != null) {
                    Image(
                        bitmap = activeEvent.appIcon.asImageBitmap(),
                        contentDescription = activeEvent.appName,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            is IslandEvent.QuickFeedback -> {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(15.dp)
                )
            }
            is IslandEvent.LoretoListening -> {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = AccentViolet,
                    modifier = Modifier
                        .size(16.dp)
                        .alpha(pulseAlpha)
                )
            }
            IslandEvent.None -> {
                if (isWakeWordActive) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = AccentViolet.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp)
                    )
                } else {
                    val dotColor = when {
                        hasSoonReminder -> AccentAmber
                        pendingTodayCount > 0 -> AccentCyan
                        else -> AccentEmerald.copy(alpha = 0.7f)
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(if (hasSoonReminder) pulseAlpha else 0.9f)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }

        // Espacio central para cámara frontal
        Spacer(modifier = Modifier.width(26.dp))

        // Indicador derecho
        when {
            activeEvent is IslandEvent.TaskReminderAlert -> {
                Text(
                    text = "!",
                    color = AccentAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            pendingTodayCount > 0 -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (hasSoonReminder) AccentAmber.copy(alpha = 0.22f)
                            else AccentCyan.copy(alpha = 0.18f)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (pendingTodayCount > 9) "9+" else "$pendingTodayCount",
                        color = if (hasSoonReminder) AccentAmber else AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = AccentEmerald.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpandedIslandContent(
    activeEvent: IslandEvent,
    pendingTodayCount: Int,
    nextPendingTask: TaskEntity?,
    onCollapse: () -> Unit,
    onCompleteTask: (Long) -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onOpenNotification: (IslandEvent.IncomingNotification) -> Unit,
    onOpenApp: () -> Unit
) {
    when (activeEvent) {
        is IslandEvent.TaskReminderAlert -> {
            ExpandedReminderAlert(
                alert = activeEvent,
                onComplete = { onCompleteTask(activeEvent.taskId) },
                onSnooze = { onSnoozeTask(activeEvent.taskId) },
                onDismiss = onCollapse
            )
        }
        is IslandEvent.IncomingNotification -> {
            ExpandedIncomingNotification(
                notification = activeEvent,
                onOpen = { onOpenNotification(activeEvent) },
                onDismiss = onCollapse
            )
        }
        is IslandEvent.QuickFeedback -> {
            ExpandedQuickFeedback(
                feedback = activeEvent,
                onDismiss = onCollapse
            )
        }
        is IslandEvent.LoretoListening -> {
            ExpandedLoretoListening(
                listening = activeEvent,
                onCancel = onCollapse
            )
        }
        IslandEvent.None -> {
            ExpandedTaskSummary(
                pendingTodayCount = pendingTodayCount,
                nextPendingTask = nextPendingTask,
                onCompleteNext = { id -> onCompleteTask(id) },
                onOpenApp = onOpenApp,
                onCollapse = onCollapse
            )
        }
    }
}

@Composable
private fun ExpandedReminderAlert(
    alert: IslandEvent.TaskReminderAlert,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(AccentCoral.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = AccentCoral,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RECORDATORIO · ${alert.category.uppercase()}",
                    color = AccentAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = alert.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onComplete,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentEmerald.copy(alpha = 0.22f),
                    contentColor = AccentEmerald
                )
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Completar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onSnooze,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentAmber.copy(alpha = 0.20f),
                    contentColor = AccentAmber
                )
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Posponer 10m", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ExpandedIncomingNotification(
    notification: IslandEvent.IncomingNotification,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (notification.appIcon != null) {
                Image(
                    bitmap = notification.appIcon.asImageBitmap(),
                    contentDescription = notification.appName,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentCyan.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.appName,
                    color = AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = notification.sender.ifBlank { notification.appName },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (notification.message.isNotBlank()) {
                    Text(
                        text = notification.message,
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = onOpen,
                modifier = Modifier.height(30.dp),
                shape = RoundedCornerShape(15.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Abrir", fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ExpandedQuickFeedback(
    feedback: IslandEvent.QuickFeedback,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background((if (feedback.isSuccess) AccentEmerald else AccentCoral).copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (feedback.isSuccess) AccentEmerald else AccentCoral,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = feedback.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = feedback.subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar",
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ExpandedLoretoListening(
    listening: IslandEvent.LoretoListening,
    onCancel: () -> Unit
) {
    val waveTransition = rememberInfiniteTransition(label = "loretoWave")
    val bars = listOf(0, 140, 280, 180, 70).mapIndexed { index, delayMs ->
        waveTransition.animateFloat(
            initialValue = 8f,
            targetValue = if (index == 2) 28f else if (index == 1 || index == 3) 22f else 15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480 + delayMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar$index"
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(AccentCyan.copy(alpha = 0.30f), AccentViolet.copy(alpha = 0.35f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = listening.statusText,
                    color = AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = listening.partialTranscript.ifBlank { "Di tu instrucción o pregunta..." },
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancelar",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Ondas elásticas estilo Siri
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val colors = listOf(AccentCyan, AccentViolet, AccentEmerald, AccentViolet, AccentCyan)
            bars.forEachIndexed { idx, heightState ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(4.dp)
                        .height(heightState.value.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors[idx])
                )
            }
        }
    }
}

@Composable
private fun ExpandedTaskSummary(
    pendingTodayCount: Int,
    nextPendingTask: TaskEntity?,
    onCompleteNext: (Long) -> Unit,
    onOpenApp: () -> Unit,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeColor = when (nextPendingTask?.priority) {
                TaskPriority.URGENT -> AccentCoral
                TaskPriority.HIGH -> AccentAmber
                TaskPriority.MEDIUM -> AccentCyan
                TaskPriority.LOW -> AccentEmerald
                null -> AccentEmerald
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (nextPendingTask != null) {
                        "PRÓXIMA TAREA · $pendingTodayCount HOY"
                    } else {
                        "LORETO ISLAND · AL DÍA"
                    },
                    color = badgeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = nextPendingTask?.title ?: "No tienes tareas pendientes",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (nextPendingTask != null) {
                    Text(
                        text = "${nextPendingTask.category} · ${DateTimeUtils.formatFriendlyDateTime(nextPendingTask.dueDateTime)}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCollapse, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Colapsar",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (nextPendingTask != null) {
                Button(
                    onClick = { onCompleteNext(nextPendingTask.id) },
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    shape = RoundedCornerShape(17.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentEmerald.copy(alpha = 0.22f),
                        contentColor = AccentEmerald
                    )
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Completar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Button(
                onClick = onOpenApp,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
                shape = RoundedCornerShape(17.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Abrir App", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
