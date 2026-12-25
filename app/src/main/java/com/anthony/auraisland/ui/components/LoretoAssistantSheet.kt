package com.anthony.auraisland.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anthony.auraisland.data.model.TaskPriority
import com.anthony.auraisland.data.remote.LoretoChatMessage
import com.anthony.auraisland.data.remote.ProposedTaskItem
import com.anthony.auraisland.ui.theme.AuraColors
import com.anthony.auraisland.ui.viewmodel.LoretoUiState
import com.anthony.auraisland.util.AttachmentHelper
import com.anthony.auraisland.util.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoretoAssistantSheet(
    wakeWord: String,
    uiState: LoretoUiState,
    onDismiss: () -> Unit,
    onClearChat: () -> Unit,
    onInputChange: (String) -> Unit,
    onAttachClick: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onMicClick: () -> Unit,
    onSend: () -> Unit,
    onToggleProposedTask: (messageId: Long, proposalId: Long) -> Unit,
    onSaveSelectedTasks: (messageId: Long) -> Unit,
    onGoToAiSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(AuraColors.Cyan, AuraColors.Violet))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "$wakeWord · Decidamos juntos",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Voz, fotos, PDFs y propuestas con aprobación",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
                if (uiState.messages.isNotEmpty()) {
                    IconButton(onClick = onClearChat) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Limpiar conversación",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Historial de conversación
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                if (uiState.messages.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "¡Hola! Soy $wakeWord.",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraColors.Cyan
                            )
                            Text(
                                text = "Puedes hablarme por micrófono o adjuntar una foto (factura, lista escrita a mano, captura) o un PDF. Lo analizaré contigo y tú decides qué tareas guardar.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SuggestionChip(
                                    onClick = { onInputChange("Ayúdame a organizar mis pendientes de negocio para mañana") },
                                    label = { Text("Organizar mañana", fontSize = 11.5.sp) }
                                )
                                SuggestionChip(
                                    onClick = onAttachClick,
                                    label = { Text("Adjuntar foto / PDF", fontSize = 11.5.sp) }
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.messages, key = { it.id }) { msg ->
                        LoretoMessageBubble(
                            message = msg,
                            wakeWord = wakeWord,
                            onToggleProposal = { propId -> onToggleProposedTask(msg.id, propId) },
                            onSaveSelected = { onSaveSelectedTasks(msg.id) }
                        )
                    }
                }

                if (uiState.isThinking) {
                    item {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(AuraColors.Violet.copy(alpha = 0.14f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AuraColors.Cyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "$wakeWord está analizando...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraColors.Cyan
                            )
                        }
                    }
                }
            }

            // Errores
            AnimatedVisibility(visible = uiState.errorMessage != null) {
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
                        text = uiState.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.missingApiKey) {
                        TextButton(onClick = {
                            onDismiss()
                            onGoToAiSettings()
                        }) {
                            Text("Configurar IA", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Vista previa del archivo adjunto + aviso explícito
            uiState.pendingAttachment?.let { att ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AuraColors.Cyan.copy(alpha = 0.12f))
                        .border(1.dp, AuraColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (att.previewBitmap != null) {
                        Image(
                            bitmap = att.previewBitmap.asImageBitmap(),
                            contentDescription = att.fileName,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AuraColors.Violet.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = AuraColors.Violet,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = att.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${AttachmentHelper.formatSize(att.sizeBytes)} · Se enviará a Gemini al pulsar Enviar",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onRemoveAttachment, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Quitar adjunto", modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (uiState.isLoadingAttachment) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Procesando archivo de forma segura...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Barra de entrada inferior (Adjuntar + Micrófono + Texto + Enviar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onAttachClick,
                    enabled = !uiState.isThinking && !uiState.isLoadingAttachment
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = "Adjuntar foto o PDF",
                        tint = AuraColors.Cyan
                    )
                }

                IconButton(
                    onClick = onMicClick,
                    enabled = !uiState.isThinking
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Hablar con $wakeWord",
                        tint = AuraColors.Violet
                    )
                }

                OutlinedTextField(
                    value = uiState.draftInput,
                    onValueChange = onInputChange,
                    placeholder = { Text("Pregúntale a $wakeWord...", fontSize = 13.sp) },
                    enabled = !uiState.isThinking,
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.weight(1f)
                )

                val canSend = !uiState.isThinking &&
                    (uiState.draftInput.isNotBlank() || uiState.pendingAttachment != null)
                IconButton(
                    onClick = onSend,
                    enabled = canSend
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Enviar a $wakeWord",
                        tint = if (canSend) AuraColors.Cyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LoretoMessageBubble(
    message: LoretoChatMessage,
    wakeWord: String,
    onToggleProposal: (Long) -> Unit,
    onSaveSelected: () -> Unit
) {
    if (message.isFromUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(AuraColors.Cyan.copy(alpha = 0.20f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (message.attachmentName != null) {
                    Text(
                        text = "📎 ${message.attachmentName}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AuraColors.Cyan
                    )
                }
                if (message.text.isNotBlank()) {
                    Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = wakeWord,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = AuraColors.Violet
            )
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium
            )

            if (message.followUpQuestion.isNotBlank()) {
                Text(
                    text = "💡 ${message.followUpQuestion}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraColors.Cyan,
                    fontWeight = FontWeight.Medium
                )
            }

            if (message.proposedTasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tareas propuestas (elige cuáles guardar):",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraColors.Emerald
                )

                message.proposedTasks.forEach { prop ->
                    ProposedTaskRow(
                        item = prop,
                        onToggle = { onToggleProposal(prop.id) }
                    )
                }

                val pendingToSave = message.proposedTasks.count { it.selected && !it.saved }
                val allSaved = message.proposedTasks.all { it.saved || !it.selected } &&
                    message.proposedTasks.any { it.saved }

                if (allSaved) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = AuraColors.Emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tareas aprobadas guardadas y alarmas programadas.",
                            fontSize = 12.sp,
                            color = AuraColors.Emerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Button(
                        onClick = onSaveSelected,
                        enabled = pendingToSave > 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Guardar $pendingToSave tarea(s) seleccionada(s)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProposedTaskRow(
    item: ProposedTaskItem,
    onToggle: () -> Unit
) {
    val prioColor = when (item.priority) {
        TaskPriority.URGENT -> AuraColors.Coral
        TaskPriority.HIGH -> AuraColors.Amber
        TaskPriority.MEDIUM -> AuraColors.Cyan
        TaskPriority.LOW -> AuraColors.Emerald
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .clickable(enabled = !item.saved) { onToggle() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.selected,
            enabled = !item.saved,
            onCheckedChange = { onToggle() }
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.priority.labelEs,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = prioColor
                )
                Text(
                    text = "· ${item.category}",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.dueDateTime != null) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = AuraColors.Cyan,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = DateTimeUtils.formatFriendlyDateTime(item.dueDateTime),
                        fontSize = 10.5.sp,
                        color = AuraColors.Cyan
                    )
                }
            }
        }
        if (item.saved) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Guardada",
                tint = AuraColors.Emerald,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
