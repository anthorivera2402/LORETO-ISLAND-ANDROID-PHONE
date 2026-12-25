package com.anthony.auraisland.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anthony.auraisland.data.local.TaskEntity
import com.anthony.auraisland.data.model.TaskPriority
import com.anthony.auraisland.ui.theme.AuraColors
import com.anthony.auraisland.ui.theme.GlassCard
import com.anthony.auraisland.ui.viewmodel.TaskTab
import com.anthony.auraisland.ui.viewmodel.TasksUiState
import com.anthony.auraisland.ui.viewmodel.UpdateUiState
import com.anthony.auraisland.util.DateTimeUtils
import com.anthony.auraisland.util.PermissionStatus

@Composable
fun TasksScreen(
    uiState: TasksUiState,
    allTasks: List<TaskEntity>,
    filteredTasks: List<TaskEntity>,
    categories: List<String>,
    hasApiKey: Boolean,
    isIslandRunning: Boolean,
    permissionStatus: PermissionStatus,
    updateState: UpdateUiState,
    wakeWord: String,
    onAiInputChange: (String) -> Unit,
    onSubmitAiTask: () -> Unit,
    onOpenLoretoChat: () -> Unit,
    onQuickVoiceClick: () -> Unit,
    onQuickAttachClick: () -> Unit,
    onSelectTab: (TaskTab) -> Unit,
    onSelectPriority: (TaskPriority?) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onNavigateToCalibration: () -> Unit,
    onNavigateToAiSettings: () -> Unit
) {
    val pendingCount = allTasks.count { !it.isCompleted }
    val completedCount = allTasks.count { it.isCompleted }
    val todayPendingCount = allTasks.count { !it.isCompleted && (DateTimeUtils.isToday(it.dueDateTime) || DateTimeUtils.isOverdue(it.dueDateTime)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Pill de estado de la Isla
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Loreto Island",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "$pendingCount pendientes · $todayPendingCount para hoy",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val statusColor = when {
                    isIslandRunning -> AuraColors.Emerald
                    !permissionStatus.overlayGranted -> AuraColors.Amber
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .clickable { onNavigateToCalibration() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = if (isIslandRunning) "Isla activa" else "Configurar Isla",
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Banner automático cuando existe una nueva versión en la nube
        updateState.availableUpdate?.let { update ->
            item {
                GlassCard(cornerRadius = 18.dp, accentBorder = true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToAiSettings() }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = AuraColors.Emerald,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Actualización disponible: v${update.versionName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraColors.Emerald
                            )
                            Text(
                                text = update.changelog.ifBlank { "Toca aquí para descargar e instalar la nueva versión verificada." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onNavigateToAiSettings) {
                            Text("Actualizar", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Aviso si faltan permisos clave
        if (!permissionStatus.allCoreGranted) {
            item {
                GlassCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToCalibration() }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = AuraColors.Amber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Permisos MIUI / Android (${permissionStatus.completedCount}/4)",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraColors.Amber
                            )
                            Text(
                                text = "Completa el checklist para habilitar overlay, notificaciones y alarmas exactas.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Tarjeta de entrada inteligente con Gemini
        item {
            GlassCard(accentBorder = true) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = AuraColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "$wakeWord · Entrada inteligente",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (!hasApiKey) {
                            TextButton(
                                onClick = onNavigateToAiSettings,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Agregar Key", fontSize = 12.sp)
                            }
                        } else {
                            TextButton(
                                onClick = onOpenLoretoChat,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(14.dp), tint = AuraColors.Violet)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Decidir juntos", fontSize = 12.sp, color = AuraColors.Violet, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = uiState.aiInput,
                        onValueChange = onAiInputChange,
                        placeholder = {
                            Text(
                                "Habla, adjunta un archivo o escribe una tarea...",
                                fontSize = 13.sp
                            )
                        },
                        enabled = !uiState.isParsingAi,
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AuraColors.Cyan,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSubmitAiTask() }),
                        leadingIcon = {
                            IconButton(
                                onClick = onQuickAttachClick,
                                enabled = !uiState.isParsingAi
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "Adjuntar foto o PDF para $wakeWord",
                                    tint = AuraColors.Cyan
                                )
                            }
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onQuickVoiceClick,
                                    enabled = !uiState.isParsingAi
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Hablar con $wakeWord",
                                        tint = AuraColors.Violet
                                    )
                                }
                                if (uiState.isParsingAi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(20.dp),
                                        strokeWidth = 2.5.dp,
                                        color = AuraColors.Cyan
                                    )
                                } else {
                                    IconButton(
                                        onClick = onSubmitAiTask,
                                        enabled = uiState.aiInput.isNotBlank()
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Crear con Gemini",
                                            tint = if (uiState.aiInput.isNotBlank()) AuraColors.Cyan else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Sugerencias rápidas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val samples = listOf(
                            "En 15 min revisar pedidos urgentes",
                            "Mañana a las 9 am llamar al proveedor",
                            "Hoy a las 6 pm entrenar gym"
                        )
                        samples.forEach { sample ->
                            SuggestionChip(
                                onClick = { onAiInputChange(sample) },
                                label = { Text(sample, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.aiErrorMessage != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.aiErrorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.showMissingKeyBanner) {
                                TextButton(onClick = onNavigateToAiSettings) {
                                    Text("Ir a IA", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pestañas Pendientes / Completadas
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TaskTab.entries.forEach { tab ->
                    val selected = uiState.selectedTab == tab
                    val count = if (tab == TaskTab.PENDING) pendingCount else completedCount
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(listOf(AuraColors.Cyan.copy(alpha = 0.85f), AuraColors.Violet.copy(alpha = 0.85f)))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${tab.label} ($count)",
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }

        // Filtros por prioridad y categoría
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.selectedPriority != null || uiState.selectedCategory != null) {
                        FilterChip(
                            selected = true,
                            onClick = onClearFilters,
                            leadingIcon = {
                                Icon(Icons.Rounded.FilterListOff, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("Limpiar", fontSize = 12.sp) }
                        )
                    }

                    TaskPriority.entries.reversed().forEach { priority ->
                        FilterChip(
                            selected = uiState.selectedPriority == priority,
                            onClick = { onSelectPriority(priority) },
                            label = { Text(priority.labelEs, fontSize = 12.sp) }
                        )
                    }
                }

                if (categories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = uiState.selectedCategory.equals(cat, ignoreCase = true),
                                onClick = { onSelectCategory(cat) },
                                label = { Text("#$cat", fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        // Lista de tareas o estado vacío
        if (filteredTasks.isEmpty()) {
            item {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = AuraColors.Cyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (uiState.selectedTab == TaskTab.PENDING) {
                                "No hay tareas pendientes"
                            } else {
                                "Aún no hay tareas completadas"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Escribe una instrucción arriba con Gemini o toca el botón + para crear una tarea manual.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                TaskCardItem(
                    task = task,
                    onToggleComplete = { onToggleComplete(task) },
                    onClick = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }
    }
}

@Composable
private fun TaskCardItem(
    task: TaskEntity,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val priorityColor = when (task.priority) {
        TaskPriority.URGENT -> AuraColors.Coral
        TaskPriority.HIGH -> AuraColors.Amber
        TaskPriority.MEDIUM -> AuraColors.Cyan
        TaskPriority.LOW -> AuraColors.Emerald
    }
    val overdue = !task.isCompleted && DateTimeUtils.isOverdue(task.dueDateTime)

    GlassCard(cornerRadius = 20.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox circular interactivo
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (task.isCompleted) AuraColors.Emerald else priorityColor.copy(alpha = 0.14f)
                    )
                    .border(
                        width = 2.dp,
                        color = if (task.isCompleted) AuraColors.Emerald else priorityColor,
                        shape = CircleShape
                    )
                    .clickable { onToggleComplete() },
                contentAlignment = Alignment.Center
            ) {
                if (task.isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Completada",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (task.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Badge de prioridad
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(priorityColor.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = task.priority.labelEs,
                            color = priorityColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Categoría
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = task.category,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (task.dueDateTime != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (overdue) AuraColors.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = DateTimeUtils.formatFriendlyDateTime(task.dueDateTime),
                                color = if (overdue) AuraColors.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = if (overdue) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Eliminar tarea",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
