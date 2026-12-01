package com.nexus.app.ui.screens.agenda

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.nexusTactileClickable
import com.nexus.app.ui.theme.ColoredBorderRole
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.coloredBorder

@Composable
internal fun AgendaConflictNoticeCard(conflictCount: Int) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "Alerta de conflito",
                tint = palette.warning
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Atenção: $conflictCount compromisso(s) com conflito de horário neste período.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.warning
            )
        }
    }
}

@Composable
internal fun AllDayEventBandCard(
    occurrence: AgendaOccurrence,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val statusColor = resolveOccurrenceStatusColor(occurrence)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .nexusTactileClickable(pressedScale = 0.98f, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceElevated,
        border = palette.coloredBorder(statusColor, ColoredBorderRole.MEDIUM_ACCENT)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AgendaKindBadge(
                kind = occurrence.kind,
                statusColor = statusColor,
                isDone = occurrence.isDoneOrSettled,
                hasConflict = occurrence.hasConflict
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (occurrence.recurrenceId != null || occurrence.isVirtualRecurrence) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Recorrente",
                            tint = palette.accentNeon,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Recorrente ·",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentNeon
                        )
                    }
                    val allDayChecklistSuffix = if ((occurrence.kind == AgendaOccurrenceKind.APPOINTMENT ||
                            occurrence.kind == AgendaOccurrenceKind.EVENT) &&
                        occurrence.checklistTotalCount > 0
                    ) {
                        " · Checklist: ${occurrence.checklistDoneCount}/${occurrence.checklistTotalCount}"
                    } else {
                        ""
                    }
                    Text(
                        text = "Dia inteiro · ${occurrence.subtitle}$allDayChecklistSuffix",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun AgendaOccurrenceRow(
    occurrence: AgendaOccurrence,
    showDateInMeta: Boolean,
    checklistItems: List<ScheduleChecklistItemEntity> = emptyList(),
    onToggleChecklistItem: (ScheduleChecklistItemEntity) -> Unit = {},
    onMaterializeForChecklist: () -> Unit = {},
    onToggleTaskComplete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val statusColor = resolveOccurrenceStatusColor(occurrence)
    val strike = occurrence.isDoneOrSettled && occurrence.kind == AgendaOccurrenceKind.TASK
    val hasChecklist = (occurrence.kind == AgendaOccurrenceKind.APPOINTMENT ||
        occurrence.kind == AgendaOccurrenceKind.EVENT) &&
        (occurrence.checklistTotalCount > 0 || checklistItems.isNotEmpty())
    val totalChecklistCount = if (checklistItems.isNotEmpty()) checklistItems.size else occurrence.checklistTotalCount
    val doneChecklistCount = if (checklistItems.isNotEmpty()) checklistItems.count { it.isCompleted } else occurrence.checklistDoneCount
    var isChecklistExpanded by remember(occurrence.stableKey) { mutableStateOf(false) }

    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = occurrence.kind == AgendaOccurrenceKind.APPOINTMENT || occurrence.kind == AgendaOccurrenceKind.EVENT,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            val isInteractiveTask = onToggleTaskComplete != null && occurrence.kind == AgendaOccurrenceKind.TASK
            Box(
                modifier = if (isInteractiveTask) {
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .nexusTactileClickable(pressedScale = 0.90f, onClick = onToggleTaskComplete)
                        .semantics {
                            contentDescription = if (occurrence.isDoneOrSettled) {
                                "Reabrir tarefa ${occurrence.title}"
                            } else {
                                "Concluir tarefa ${occurrence.title}"
                            }
                        }
                } else {
                    Modifier.padding(top = 2.dp)
                },
                contentAlignment = Alignment.Center
            ) {
                AgendaKindBadge(
                    kind = occurrence.kind,
                    statusColor = statusColor,
                    isDone = occurrence.isDoneOrSettled,
                    hasConflict = occurrence.hasConflict
                )
            }
            Spacer(modifier = Modifier.width(if (isInteractiveTask) 6.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = occurrence.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (strike) palette.textSecondary else palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    occurrence.amountCents?.let { cents ->
                        if (occurrence.kind == AgendaOccurrenceKind.FINANCE) {
                            Spacer(modifier = Modifier.width(8.dp))
                            val prefix = if (occurrence.isIncome) "+" else "-"
                            Text(
                                text = "$prefix${DateTimeUtils.formatBrl(cents)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = statusColor
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                val meta = buildString {
                    if (showDateInMeta) {
                        append(DateTimeUtils.formatDate(occurrence.occurrenceDate))
                        append(" · ")
                    }
                    append(occurrence.subtitle)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (occurrence.isOverdue) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.danger)
                        )
                    }
                    if (occurrence.recurrenceId != null || occurrence.isVirtualRecurrence) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Recorrente",
                            tint = palette.accentNeon,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Recorrente ·",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentNeon
                        )
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (occurrence.isOverdue) palette.danger else palette.textSecondary
                    )
                }
                if (occurrence.hasConflict && occurrence.conflictTitles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = palette.warning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Conflito de horário com: ${occurrence.conflictTitles.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warning
                        )
                    }
                }

                // Checklist inline no dia (ex.: ficha de treino A/B/C ou preparo de evento)
                if (hasChecklist && totalChecklistCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val progress = (doneChecklistCount.toFloat() / totalChecklistCount.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .nexusTactileClickable(pressedScale = 0.98f) {
                                if (occurrence.isVirtualRecurrence && checklistItems.isEmpty()) {
                                    isChecklistExpanded = true
                                    onMaterializeForChecklist()
                                } else {
                                    isChecklistExpanded = !isChecklistExpanded
                                }
                            }
                            .background(palette.surface.copy(alpha = 0.55f))
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Checklist $doneChecklistCount/$totalChecklistCount",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (doneChecklistCount == totalChecklistCount) palette.positive else palette.textPrimary
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = if (progress >= 1f) palette.positive else palette.highlight,
                                trackColor = palette.border
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (isChecklistExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (isChecklistExpanded) "Recolher checklist" else "Expandir checklist",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (isChecklistExpanded && checklistItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface.copy(alpha = 0.42f))
                                .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            checklistItems.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .nexusTactileClickable(pressedScale = 0.98f) {
                                            onToggleChecklistItem(item)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.isCompleted) {
                                            Icons.Outlined.CheckCircle
                                        } else {
                                            Icons.Outlined.RadioButtonUnchecked
                                        },
                                        contentDescription = null,
                                        tint = if (item.isCompleted) palette.positive else palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textDecoration = if (item.isCompleted) {
                                                TextDecoration.LineThrough
                                            } else {
                                                TextDecoration.None
                                            }
                                        ),
                                        color = if (item.isCompleted) palette.textSecondary else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun resolveOccurrenceStatusColor(occurrence: AgendaOccurrence): Color {
    val palette = LocalNexusPalette.current
    return when {
        occurrence.isOverdue -> palette.danger
        occurrence.hasConflict -> palette.warning
        occurrence.isDoneOrSettled -> palette.positive
        occurrence.kind == AgendaOccurrenceKind.FINANCE && occurrence.isIncome -> palette.positive
        occurrence.kind == AgendaOccurrenceKind.FINANCE -> palette.textPrimary
        occurrence.kind == AgendaOccurrenceKind.APPOINTMENT ||
            occurrence.kind == AgendaOccurrenceKind.EVENT -> palette.textPrimary
        else -> palette.textSecondary
    }
}

@Composable
internal fun AgendaKindBadge(
    kind: AgendaOccurrenceKind,
    statusColor: Color,
    isDone: Boolean,
    hasConflict: Boolean = false
) {
    val palette = LocalNexusPalette.current
    val shape = RoundedCornerShape(10.dp)
    val bgAlpha = if (isDone || hasConflict) 0.14f else 0.08f
    val borderColor = when {
        hasConflict -> palette.warning.copy(alpha = if (palette.isDark) 0.65f else 0.85f)
        isDone -> statusColor.copy(alpha = if (palette.isDark) 0.55f else 0.80f)
        else -> palette.border
    }

    val icon = when (kind) {
        AgendaOccurrenceKind.TASK -> if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked
        AgendaOccurrenceKind.APPOINTMENT -> Icons.Outlined.Schedule
        AgendaOccurrenceKind.EVENT -> Icons.Outlined.ConfirmationNumber
        AgendaOccurrenceKind.FINANCE -> Icons.Outlined.AccountBalanceWallet
        AgendaOccurrenceKind.PROJECT -> Icons.Outlined.FolderOpen
    }
    val description = when (kind) {
        AgendaOccurrenceKind.TASK -> if (isDone) "Tarefa concluída" else "Tarefa pendente"
        AgendaOccurrenceKind.APPOINTMENT -> "Compromisso"
        AgendaOccurrenceKind.EVENT -> "Evento"
        AgendaOccurrenceKind.FINANCE -> "Financeiro"
        AgendaOccurrenceKind.PROJECT -> "Projeto"
    }

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(shape)
            .background(statusColor.copy(alpha = bgAlpha), shape)
            .border(BorderStroke(1.dp, borderColor), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = statusColor,
            modifier = Modifier.size(18.dp)
        )
    }
}
