package com.anthony.auraisland.island

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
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
import kotlin.math.abs

private val AccentCyan = Color(0xFF38BDF8)
private val AccentViolet = Color(0xFFA78BFA)
private val AccentEmerald = Color(0xFF34D399)
private val AccentAmber = Color(0xFFFBBF24)
private val AccentCoral = Color(0xFFFB7185)

enum class MediaControlAction { PREVIOUS, PLAY_PAUSE, NEXT }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandOverlayContent(
    settings: IslandSettings,
    liveState: DynamicIslandLiveState,
    pendingTodayCount: Int,
    nextPendingTask: TaskEntity?,
    isWakeWordActive: Boolean,
    onTapPrimary: (LiveActivityItem) -> Unit,
    onPrimaryAction: (LiveActivityItem) -> Unit,
    onSelectPrimary: (String) -> Unit,
    onSetMode: (IslandMode) -> Unit,
    onDismissActivity: (String) -> Unit,
    onLongPressLoreto: () -> Unit,
    onCompleteTask: (Long) -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onMediaControl: (LiveActivityItem, MediaControlAction) -> Unit,
    onOpenApp: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val haptic = LocalHapticFeedback.current

    // Equivalente a isDynamicIslandLimitedInWidth (Landscape o pantallas estrechas)
    val isLimitedInWidth = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp < 380

    val primary = liveState.primaryActivity
    val secondaries = liveState.secondaryActivities
    val mode = liveState.mode

    // Física elástica característica (LowBouncy + StiffnessMediumLow)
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

    // Dimensiones estilo iPhone 18 Pro Max (píldora compacta en reposo)
    val targetWidth = when (mode) {
        IslandMode.IDLE -> settings.collapsedWidthDp.dp
        IslandMode.COMPACT -> {
            if (isLimitedInWidth) 170.dp
            else maxOf(settings.collapsedWidthDp + 96f, 206f).coerceAtMost(246f).dp
        }
        IslandMode.EXPANDED -> {
            if (isLimitedInWidth) minOf(settings.expandedWidthDp, 316f).dp
            else settings.expandedWidthDp.dp
        }
    }
    val targetHeight = when (mode) {
        IslandMode.IDLE -> settings.collapsedHeightDp.dp
        IslandMode.COMPACT -> maxOf(settings.collapsedHeightDp, 34f).dp
        IslandMode.EXPANDED -> {
            val base = settings.expandedHeightDp
            if (primary?.progress != null || primary?.kind == ActivityKind.MUSIC) {
                maxOf(base, 170f).dp
            } else {
                base.dp
            }
        }
    }
    val targetCorner = if (mode == IslandMode.EXPANDED) 36.dp else 50.dp

    val animatedWidth by animateDpAsState(targetWidth, islandSpring, label = "islandWidth")
    val animatedHeight by animateDpAsState(targetHeight, islandSpring, label = "islandHeight")
    val animatedCorner by animateDpAsState(targetCorner, islandSpring, label = "islandCorner")

    val borderColor by animateColorAsState(
        targetValue = when {
            primary?.kind == ActivityKind.LORETO_VOICE -> AccentViolet.copy(alpha = 0.70f)
            settings.showKeylineTint && primary != null -> primary.accentColor.copy(alpha = 0.48f)
            else -> Color.White.copy(alpha = 0.10f)
        },
        label = "keylineTint"
    )

    val shape = RoundedCornerShape(animatedCorner)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier.wrapContentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // --- PÍLDORA PRINCIPAL ---
        Box(
            modifier = Modifier
                .animateContentSize(animationSpec = islandContentSpring)
                .size(width = animatedWidth, height = animatedHeight)
                .shadow(elevation = 14.dp, shape = shape)
                .clip(shape)
                .background(Color.Black)
                .border(width = 0.8.dp, color = borderColor, shape = shape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        when (mode) {
                            IslandMode.IDLE -> onSetMode(IslandMode.EXPANDED)
                            IslandMode.COMPACT -> {
                                if (primary != null && primary.contentIntent != null) {
                                    onTapPrimary(primary)
                                } else {
                                    onSetMode(IslandMode.EXPANDED)
                                }
                            }
                            IslandMode.EXPANDED -> {
                                onSetMode(if (primary != null) IslandMode.COMPACT else IslandMode.IDLE)
                            }
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (primary == null || mode == IslandMode.IDLE) {
                            // En reposo, pulsación larga invoca a Loreto por voz estilo Siri
                            onLongPressLoreto()
                        } else {
                            // Con actividad activa, pulsación larga expande o colapsa
                            val next = if (mode == IslandMode.EXPANDED) IslandMode.COMPACT else IslandMode.EXPANDED
                            onSetMode(next)
                        }
                    }
                )
                .pointerInput(mode, primary?.id) {
                    var totalX = 0f
                    var totalY = 0f
                    detectDragGestures(
                        onDragStart = {
                            totalX = 0f
                            totalY = 0f
                        },
                        onDrag = { _, dragAmount ->
                            totalX += dragAmount.x
                            totalY += dragAmount.y
                        },
                        onDragEnd = {
                            if (abs(totalY) > abs(totalX) && totalY < -40f && mode == IslandMode.EXPANDED) {
                                // Swipe arriba: colapsar
                                onSetMode(if (primary != null) IslandMode.COMPACT else IslandMode.IDLE)
                            } else if (abs(totalX) > abs(totalY) && abs(totalX) > 85f && primary != null) {
                                // Swipe lateral: descartar actividad activa
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismissActivity(primary.id)
                            }
                        }
                    )
                }
                .padding(
                    horizontal = if (mode == IslandMode.EXPANDED) 16.dp else 11.dp,
                    vertical = if (mode == IslandMode.EXPANDED) 14.dp else 4.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(animationSpec = tween(170)) togetherWith fadeOut(animationSpec = tween(110))
                },
                label = "islandModeContent"
            ) { currentMode ->
                when (currentMode) {
                    IslandMode.IDLE -> {
                        IdlePillContent(
                            pendingTodayCount = pendingTodayCount,
                            nextPendingTask = nextPendingTask,
                            isWakeWordActive = isWakeWordActive
                        )
                    }
                    IslandMode.COMPACT -> {
                        if (primary != null) {
                            CompactActivityContent(
                                item = primary,
                                cameraGapDp = settings.cameraGapDp,
                                isLimitedInWidth = isLimitedInWidth
                            )
                        } else {
                            IdlePillContent(
                                pendingTodayCount = pendingTodayCount,
                                nextPendingTask = nextPendingTask,
                                isWakeWordActive = isWakeWordActive
                            )
                        }
                    }
                    IslandMode.EXPANDED -> {
                        if (primary != null) {
                            ExpandedActivityContent(
                                item = primary,
                                onPrimaryAction = { onPrimaryAction(primary) },
                                onDismiss = { onDismissActivity(primary.id) },
                                onCollapse = { onSetMode(IslandMode.COMPACT) },
                                onCompleteTask = { id -> onCompleteTask(id) },
                                onSnoozeTask = { id -> onSnoozeTask(id) },
                                onMediaControl = { action -> onMediaControl(primary, action) }
                            )
                        } else {
                            ExpandedTaskSummary(
                                pendingTodayCount = pendingTodayCount,
                                nextPendingTask = nextPendingTask,
                                onCompleteNext = onCompleteTask,
                                onStartLoretoVoice = onLongPressLoreto,
                                onOpenApp = onOpenApp,
                                onCollapse = { onSetMode(IslandMode.IDLE) }
                            )
                        }
                    }
                }
            }
        }

        // --- BURBUJAS SATÉLITE (ACTIVIDADES 2 Y 3 SIMULTÁNEAS ESTILO iPHONE 18 PRO MAX) ---
        if (mode == IslandMode.COMPACT && secondaries.isNotEmpty()) {
            secondaries.forEach { secondary ->
                MinimalBubble(
                    item = secondary,
                    showKeylineTint = settings.showKeylineTint,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectPrimary(secondary.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun IdlePillContent(
    pendingTodayCount: Int,
    nextPendingTask: TaskEntity?,
    isWakeWordActive: Boolean
) {
    val pulseTransition = rememberInfiniteTransition(label = "idlePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val hasSoonReminder = nextPendingTask != null &&
        (DateTimeUtils.isOverdue(nextPendingTask.dueDateTime) ||
            DateTimeUtils.isDueWithinMinutes(nextPendingTask.dueDateTime, 60))

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (isWakeWordActive) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = AccentViolet.copy(alpha = 0.88f),
                modifier = Modifier.size(12.dp)
            )
        } else {
            val dotColor = when {
                hasSoonReminder -> AccentAmber
                pendingTodayCount > 0 -> AccentCyan
                else -> AccentEmerald.copy(alpha = 0.65f)
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(if (hasSoonReminder) pulseAlpha else 0.9f)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }

        // Espacio limpio sobre el punch-hole central
        Spacer(modifier = Modifier.width(24.dp))

        if (pendingTodayCount > 0) {
            Text(
                text = if (pendingTodayCount > 9) "9+" else "$pendingTodayCount",
                color = if (hasSoonReminder) AccentAmber else AccentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.TaskAlt,
                contentDescription = null,
                tint = AccentEmerald.copy(alpha = 0.72f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun CompactActivityContent(
    item: LiveActivityItem,
    cameraGapDp: Float,
    isLimitedInWidth: Boolean
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (item.appIcon != null && item.kind == ActivityKind.MESSAGE) {
            Image(
                bitmap = item.appIcon.asImageBitmap(),
                contentDescription = item.subtitle,
                modifier = Modifier
                    .size(17.dp)
                    .clip(CircleShape)
            )
        } else {
            Icon(
                imageVector = item.kind.toIcon(),
                contentDescription = item.title,
                tint = item.accentColor,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(if (isLimitedInWidth) (cameraGapDp * 0.75f).dp else cameraGapDp.dp))

        Text(
            text = if (isLimitedInWidth) item.shortBadge else item.badgeText,
            color = item.accentColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MinimalBubble(
    item: LiveActivityItem,
    showKeylineTint: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (showKeylineTint) {
        item.accentColor.copy(alpha = 0.58f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }

    Box(
        modifier = Modifier
            .size(34.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.Black)
            .border(width = 0.8.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (item.appIcon != null && item.kind == ActivityKind.MESSAGE) {
            Image(
                bitmap = item.appIcon.asImageBitmap(),
                contentDescription = item.title,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
            )
        } else {
            Icon(
                imageVector = item.kind.toIcon(),
                contentDescription = item.title,
                tint = item.accentColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ExpandedActivityContent(
    item: LiveActivityItem,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    onCollapse: () -> Unit,
    onCompleteTask: (Long) -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onMediaControl: (MediaControlAction) -> Unit
) {
    when (item.kind) {
        ActivityKind.LORETO_VOICE -> {
            ExpandedLoretoListening(
                statusText = item.title,
                partialTranscript = item.status,
                onCancel = onDismiss
            )
        }
        ActivityKind.TASK_REMINDER -> {
            ExpandedReminderAlert(
                item = item,
                onComplete = { onCompleteTask(item.taskId ?: -1L) },
                onSnooze = { onSnoozeTask(item.taskId ?: -1L) },
                onDismiss = onDismiss
            )
        }
        ActivityKind.FEEDBACK -> {
            ExpandedQuickFeedback(
                item = item,
                onDismiss = onDismiss
            )
        }
        ActivityKind.MUSIC -> {
            ExpandedMusicActivity(
                item = item,
                onMediaControl = onMediaControl,
                onOpen = onPrimaryAction,
                onDismiss = onDismiss
            )
        }
        else -> {
            ExpandedGenericLiveActivity(
                item = item,
                onPrimaryAction = onPrimaryAction,
                onDismiss = onDismiss,
                onCollapse = onCollapse
            )
        }
    }
}

@Composable
private fun ExpandedGenericLiveActivity(
    item: LiveActivityItem,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onPrimaryAction() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.appIcon != null) {
                Image(
                    bitmap = item.appIcon.asImageBitmap(),
                    contentDescription = item.subtitle,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(item.accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.kind.toIcon(),
                        contentDescription = null,
                        tint = item.accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.status,
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = item.badgeText,
                color = item.accentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (item.progress != null) {
            LinearProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = item.accentColor,
                trackColor = Color.White.copy(alpha = 0.16f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = item.subtitle,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = if (item.isOngoing) onCollapse else onDismiss,
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar",
                        modifier = Modifier.size(16.dp)
                    )
                }

                Button(
                    onClick = onPrimaryAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = item.accentColor)
                ) {
                    Text(
                        text = item.actionLabel,
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedMusicActivity(
    item: LiveActivityItem,
    onMediaControl: (MediaControlAction) -> Unit,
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
            if (item.appIcon != null) {
                Image(
                    bitmap = item.appIcon.asImageBitmap(),
                    contentDescription = item.subtitle,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(item.accentColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = item.accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.status,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (item.progress != null) {
            LinearProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = item.accentColor,
                trackColor = Color.White.copy(alpha = 0.16f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = item.subtitle,
                color = item.accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { onMediaControl(MediaControlAction.PREVIOUS) },
                    modifier = Modifier.size(34.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", modifier = Modifier.size(18.dp))
                }

                FilledTonalIconButton(
                    onClick = { onMediaControl(MediaControlAction.PLAY_PAUSE) },
                    modifier = Modifier.size(38.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = item.accentColor,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(
                        imageVector = if (item.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pausa",
                        modifier = Modifier.size(20.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = { onMediaControl(MediaControlAction.NEXT) },
                    modifier = Modifier.size(34.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ExpandedReminderAlert(
    item: LiveActivityItem,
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
                    .size(36.dp)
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
                    text = "RECORDATORIO · ${item.subtitle.uppercase()}",
                    color = AccentAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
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
private fun ExpandedQuickFeedback(
    item: LiveActivityItem,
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
                .background(item.accentColor.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = item.accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.status,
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
    statusText: String,
    partialTranscript: String,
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
                    text = statusText,
                    color = AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = partialTranscript,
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
    onStartLoretoVoice: () -> Unit,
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (nextPendingTask != null) {
                Button(
                    onClick = { onCompleteNext(nextPendingTask.id) },
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    shape = RoundedCornerShape(17.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentEmerald.copy(alpha = 0.22f),
                        contentColor = AccentEmerald
                    )
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Completar", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Button(
                onClick = onOpenApp,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
                shape = RoundedCornerShape(17.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Abrir App", fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }

            FilledTonalIconButton(
                onClick = onStartLoretoVoice,
                modifier = Modifier.size(34.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = AccentViolet.copy(alpha = 0.25f),
                    contentColor = AccentViolet
                )
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Hablar con Loreto", modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun ActivityKind.toIcon(): ImageVector = when (this) {
    ActivityKind.DELIVERY -> Icons.Rounded.LocalShipping
    ActivityKind.TIMER -> Icons.Rounded.Timer
    ActivityKind.MUSIC -> Icons.Rounded.MusicNote
    ActivityKind.MESSAGE -> Icons.Rounded.ChatBubble
    ActivityKind.CALL -> Icons.Rounded.Call
    ActivityKind.TASK_REMINDER -> Icons.Rounded.Alarm
    ActivityKind.LORETO_VOICE -> Icons.Rounded.GraphicEq
    ActivityKind.FEEDBACK -> Icons.Rounded.AutoAwesome
}
