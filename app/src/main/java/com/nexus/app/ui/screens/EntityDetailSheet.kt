package com.nexus.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailSheet(
    item: TaskWithDetails,
    onDismiss: () -> Unit,
    onToggleComplete: (String) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String, RecurringEditScope) -> Unit
) {
    val palette = LocalNexusPalette.current
    val task = item.task
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Chips superiores de status e prioridade
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DetailBadgeChip(
                    label = task.status.label,
                    tint = if (item.isCompleted) palette.positive else palette.highlight
                )
                if (task.priority != TaskPriority.NORMAL) {
                    DetailBadgeChip(
                        label = "Prioridade: ${task.priority.label}",
                        tint = if (task.priority == TaskPriority.URGENT) palette.danger else palette.warning
                    )
                }
                item.category?.let { cat ->
                    DetailBadgeChip(label = cat.name, tint = palette.textSecondary)
                }
                item.project?.let { proj ->
                    DetailBadgeChip(label = "Projeto: ${proj.name}", tint = palette.info)
                }
                item.event?.let { ev ->
                    DetailBadgeChip(label = "Evento: ${ev.name}", tint = palette.info)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = task.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (item.isCompleted) palette.textSecondary else palette.textPrimary
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                // Data, recorrência e custo vinculado
                val hasMeta = task.dueAt != null || item.recurrence != null || item.totalExpenseCents > 0L
                if (hasMeta) {
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            task.dueAt?.let { due ->
                                val timeStr = if (task.hasDueTime) " às ${DateTimeUtils.formatTime(due)}" else ""
                                DetailInfoRow(
                                    icon = Icons.Outlined.CalendarToday,
                                    text = "Prazo: ${DateTimeUtils.formatDate(due)}$timeStr"
                                )
                            }
                            item.recurrence?.let {
                                DetailInfoRow(
                                    icon = Icons.Outlined.Repeat,
                                    text = "Recorrente (${it.frequency.label})"
                                )
                            }
                            if (item.totalExpenseCents > 0L) {
                                DetailInfoRow(
                                    icon = Icons.Outlined.Payments,
                                    text = "Custo vinculado: ${DateTimeUtils.formatBrl(item.totalExpenseCents)}",
                                    tint = palette.highlight
                                )
                            }
                        }
                    }
                }

                // Subtarefas clicáveis direto no card de leitura
                if (item.subtasks.isNotEmpty()) {
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Checklist (${item.completedSubtasksCount}/${item.subtasks.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                            }
                            HorizontalDivider(color = palette.border)
                            item.subtasks.sortedBy { it.sortOrder }.forEach { sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onToggleSubtask(sub) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (sub.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (sub.isCompleted) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (sub.isCompleted) palette.textSecondary else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (task.notes.isNotBlank()) {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Notas",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(12.dp))

            // Barra fixa de ações em 1 toque
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        onToggleComplete(task.id)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (item.isCompleted) palette.surfaceElevated else palette.highlight,
                        contentColor = if (item.isCompleted) palette.textPrimary else palette.background
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = if (item.isCompleted) Icons.Outlined.Replay else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (item.isCompleted) "Reabrir" else "Concluir")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onEdit(task.id)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar", color = palette.textPrimary)
                }

                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir tarefa",
                        tint = palette.danger
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Excluir tarefa?",
            message = "Deseja excluir '${task.title}' permanentemente?",
            confirmLabel = "Excluir",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(task.id, RecurringEditScope.THIS_OCCURRENCE_ONLY)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventDetailSheet(
    item: EventWithDetails,
    checklistItems: List<ScheduleChecklistItemEntity>,
    onDismiss: () -> Unit,
    onToggleChecklistItem: (ScheduleChecklistItemEntity) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String, RecurringEditScope) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val ev = item.event
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dateStr = if (ev.isAllDay) {
        "${DateTimeUtils.formatDate(ev.startAt)} · Dia inteiro"
    } else {
        "${DateTimeUtils.formatDate(ev.startAt)} · ${DateTimeUtils.formatTime(ev.startAt)}–${DateTimeUtils.formatTime(ev.endAt)}"
    }
    val locationLine = listOf(ev.locationName, ev.address, ev.city, ev.state)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DetailBadgeChip(label = ev.eventStatus.label, tint = palette.highlight)
                DetailBadgeChip(
                    label = ev.ticketStatus.label,
                    tint = if (ev.ticketStatus.isPaidOrBought) palette.positive else palette.warning
                )
                item.category?.let { cat ->
                    DetailBadgeChip(label = cat.name, tint = palette.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = ev.name,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                if (ev.description.isNotBlank()) {
                    Text(
                        text = ev.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailInfoRow(icon = Icons.Outlined.CalendarToday, text = dateStr)
                        if (locationLine.isNotBlank()) {
                            DetailInfoRow(icon = Icons.Outlined.LocationOn, text = locationLine)
                        }
                        if (item.estimatedTotalCostCents > 0L) {
                            DetailInfoRow(
                                icon = Icons.Outlined.ConfirmationNumber,
                                text = "Custo: ${DateTimeUtils.formatBrl(item.estimatedTotalCostCents)} · Pago: ${DateTimeUtils.formatBrl(item.paidTotalCostCents)}",
                                tint = palette.highlight
                            )
                        }
                    }
                }

                // Links clicáveis (Site oficial / Ingresso)
                if (ev.officialLink.isNotBlank() || ev.ticketLink.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ev.officialLink.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.officialLink)))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Site oficial", maxLines = 1)
                            }
                        }
                        if (ev.ticketLink.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.ticketLink)))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ingresso", maxLines = 1)
                            }
                        }
                    }
                }

                // Checklist do evento clicável direto na leitura
                if (checklistItems.isNotEmpty()) {
                    val doneCount = checklistItems.count { it.isCompleted }
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Checklist do evento ($doneCount/${checklistItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            HorizontalDivider(color = palette.border)
                            checklistItems.sortedBy { it.sortOrder }.forEach { checkItem ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onToggleChecklistItem(checkItem) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (checkItem.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (checkItem.isCompleted) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = checkItem.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (checkItem.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (checkItem.isCompleted) palette.textSecondary else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (ev.notes.isNotBlank()) {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Notas", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(ev.notes, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onEdit(ev.id)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.highlight,
                        contentColor = palette.background
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar evento")
                }

                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir evento",
                        tint = palette.danger
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Excluir evento?",
            message = "Deseja excluir '${ev.name}' permanentemente?",
            confirmLabel = "Excluir",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(ev.id, RecurringEditScope.THIS_OCCURRENCE_ONLY)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun DetailBadgeChip(
    label: String,
    tint: androidx.compose.ui.graphics.Color
) {
    val palette = LocalNexusPalette.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: androidx.compose.ui.graphics.Color? = null
) {
    val palette = LocalNexusPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = tint ?: palette.textPrimary
        )
    }
}
