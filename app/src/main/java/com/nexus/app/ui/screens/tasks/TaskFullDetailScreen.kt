package com.nexus.app.ui.screens.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.rules.DeadlineCondition
import com.nexus.app.domain.rules.TaskRules
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.components.formatContextualDueDate
import com.nexus.app.ui.components.nexusTactileClickable
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskFullDetailScreen(
    item: TaskWithDetails,
    onBack: () -> Unit,
    onToggleComplete: (String) -> Unit,
    onUpdateStatus: (String, TaskStatus) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String, RecurringEditScope) -> Unit
) {
    val palette = LocalNexusPalette.current
    val task = item.task
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val today = DateTimeUtils.todayLocalDate()
    val deadlineCond = TaskRules.deadlineCondition(task)
    val dueLabel = task.dueAt?.let { formatContextualDueDate(it, task.hasDueTime, today) } ?: "Sem prazo"

    val priorityAccent = when (task.priority) {
        TaskPriority.URGENT -> palette.danger
        TaskPriority.HIGH -> palette.warning
        else -> palette.textPrimary
    }

    val kickerParts = buildList {
        item.category?.let { add(it.name.uppercase()) }
        item.project?.let { add("PROJETO · ${it.name.uppercase()}") }
        item.event?.let { add("EVENTO · ${it.name.uppercase()}") }
        if (isEmpty()) add("TAREFA")
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background,
        contentColor = palette.textPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 112.dp)
            ) {
                // Hero edge-to-edge com Halftone Orbit sutil
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                ) {
                    NexusHalftoneSphere(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 42.dp, y = (-14).dp)
                            .size(210.dp),
                        spacingDp = 10.5.dp,
                        maxDotRadiusDp = 3.6.dp,
                        minDotRadiusDp = 0.6.dp,
                        animateBreathing = true
                    )

                    // Barra superior flutuante em vidro
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                            onClick = onBack
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Voltar",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tarefas",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                                onClick = { onEdit(task.id) }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Editar",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Editar",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                            }

                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = { showDeleteConfirm = true }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Excluir tarefa",
                                    tint = palette.danger,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Kicker e Título
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (deadlineCond == DeadlineCondition.OVERDUE && !item.isCompleted) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette.danger)
                                )
                                Text(
                                    text = "ATRASADA ·",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.danger
                                )
                            }
                            Text(
                                text = kickerParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.isCompleted) palette.textSecondary else palette.textPrimary
                        )
                    }
                }

                // Corpo principal
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Troca rápida de status em 1 toque (Pílulas Glass)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "STATUS RÁPIDO",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TaskStatus.entries.forEach { st ->
                                val isSelected = task.status == st
                                NexusGlassPill(
                                    selected = isSelected,
                                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                                    onClick = {
                                        if (!isSelected) {
                                            onUpdateStatus(task.id, st)
                                        }
                                    }
                                ) {
                                    Text(
                                        text = st.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) palette.background else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Grade de 3 métricas Glass
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TaskGlassMetricTile(
                            label = "PRAZO",
                            value = dueLabel,
                            valueColor = if (deadlineCond == DeadlineCondition.OVERDUE && !item.isCompleted) {
                                palette.danger
                            } else {
                                palette.textPrimary
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TaskGlassMetricTile(
                            label = "PRIORIDADE",
                            value = task.priority.label,
                            valueColor = priorityAccent,
                            modifier = Modifier.weight(1f)
                        )
                        val thirdLabel = when {
                            item.subtasks.isNotEmpty() -> "CHECKLIST"
                            item.totalExpenseCents > 0L -> "CUSTO"
                            else -> "PROJETO"
                        }
                        val thirdValue = when {
                            item.subtasks.isNotEmpty() -> "${item.completedSubtasksCount}/${item.subtasks.size}"
                            item.totalExpenseCents > 0L -> DateTimeUtils.formatBrl(item.totalExpenseCents)
                            else -> item.project?.name ?: "Sem projeto"
                        }
                        TaskGlassMetricTile(
                            label = thirdLabel,
                            value = thirdValue,
                            valueColor = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Recorrência / Custo extra se ambos existirem
                    if (item.recurrence != null || (item.subtasks.isNotEmpty() && item.totalExpenseCents > 0L)) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                item.recurrence?.let { rec ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Repeat,
                                            contentDescription = null,
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Recorrente (${rec.frequency.label})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                                if (item.subtasks.isNotEmpty() && item.totalExpenseCents > 0L) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Payments,
                                            contentDescription = null,
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Custo vinculado: ${DateTimeUtils.formatBrl(item.totalExpenseCents)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (task.description.isNotBlank()) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "DESCRIÇÃO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }

                    // Checklist interativo de subtarefas
                    if (item.subtasks.isNotEmpty()) {
                        val sortedSubtasks = remember(item.subtasks) {
                            item.subtasks.sortedBy { it.sortOrder }
                        }
                        val progress = if (sortedSubtasks.isEmpty()) {
                            0f
                        } else {
                            item.completedSubtasksCount.toFloat() / sortedSubtasks.size.toFloat()
                        }

                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CHECKLIST",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "${item.completedSubtasksCount}/${sortedSubtasks.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (item.completedSubtasksCount == sortedSubtasks.size) {
                                        palette.positive
                                    } else {
                                        palette.textPrimary
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (progress >= 1f) palette.positive else palette.highlight,
                                trackColor = palette.border
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                sortedSubtasks.forEach { sub ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .nexusTactileClickable { onToggleSubtask(sub) }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (sub.isCompleted) {
                                                Icons.Outlined.CheckCircle
                                            } else {
                                                Icons.Outlined.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (sub.isCompleted) palette.positive else palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = sub.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (sub.isCompleted) {
                                                    TextDecoration.LineThrough
                                                } else {
                                                    TextDecoration.None
                                                }
                                            ),
                                            color = if (sub.isCompleted) palette.textSecondary else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (task.notes.isNotBlank()) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "NOTAS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = task.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            // Barra inferior fixa flutuante
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.35f to palette.background.copy(alpha = 0.88f),
                            1.0f to palette.background
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = { onToggleComplete(task.id) },
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (item.isCompleted) palette.surfaceElevated else palette.highlight,
                        contentColor = if (item.isCompleted) palette.textPrimary else palette.background
                    ),
                    border = if (item.isCompleted) BorderStroke(1.dp, palette.border) else null
                ) {
                    Icon(
                        imageVector = if (item.isCompleted) Icons.Outlined.Replay else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (item.isCompleted) "Reabrir tarefa" else "Concluir tarefa",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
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
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun TaskGlassMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
