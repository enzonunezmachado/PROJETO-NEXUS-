package com.nexus.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.wellness.NotyrWellnessState
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinanceSummary
import com.nexus.app.domain.model.MonthlyCashflowPoint
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.ui.components.AnimatedAttentionIcon
import com.nexus.app.ui.components.AttentionIconMotion
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
internal fun HomeCardHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    badgeText: String? = null,
    badgeColor: Color? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    attentionMotion: AttentionIconMotion = AttentionIconMotion.BREATH_ALPHA,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = if (palette.isDark) 0.16f else 0.13f))
                .border(
                    BorderStroke(1.dp, iconTint.copy(alpha = if (palette.isDark) 0.32f else 0.28f)),
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedAttentionIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                severity = attentionSeverity,
                motion = attentionMotion,
                size = 16.dp
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badgeText.isNullOrBlank()) {
                val resolvedBadgeColor = badgeColor ?: palette.textSecondary
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = resolvedBadgeColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = resolvedBadgeColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                }
            }
        }
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun HomeTasksTodayGroupedCard(
    overdueTasks: List<TaskWithDetails>,
    totalOverdueCount: Int,
    priorityTasksToday: List<TaskWithDetails>,
    totalPriorityTodayCount: Int,
    showOverdueSection: Boolean,
    useSubtleColor: Boolean,
    today: LocalDate,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTasksOverdue: () -> Unit,
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val combinedRows = buildList {
        if (showOverdueSection) {
            overdueTasks.forEach { add(it to true) }
        }
        priorityTasksToday.forEach { add(it to false) }
    }
    val totalPending = (if (showOverdueSection) totalOverdueCount else 0) + totalPriorityTodayCount
    val iconTint = if (showOverdueSection && totalOverdueCount > 0) {
        palette.danger
    } else if (useSubtleColor) {
        palette.info
    } else {
        palette.textPrimary
    }

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        HomeCardHeader(
            icon = Icons.Outlined.TaskAlt,
            iconTint = iconTint,
            title = "Para Hoje",
            badgeText = if (totalPending > 0) "$totalPending" else null,
            badgeColor = if (showOverdueSection && totalOverdueCount > 0) palette.danger else palette.textSecondary,
            actionLabel = "Ver todas",
            onAction = onOpenTasks,
            attentionSeverity = attentionSeverity
        )

        if (showOverdueSection && totalOverdueCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                onClick = onOpenTasksOverdue,
                shape = RoundedCornerShape(10.dp),
                color = palette.danger.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
                border = BorderStroke(1.dp, palette.danger.copy(alpha = if (palette.isDark) 0.34f else 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$totalOverdueCount tarefa(s) atrasada(s) exigindo atenção",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.danger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.danger,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (combinedRows.isEmpty()) {
            Text(
                text = "Nenhuma tarefa atrasada ou com prazo para hoje.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        } else {
            combinedRows.forEachIndexed { index, (taskItem, isOverdue) ->
                if (index > 0) {
                    HorizontalDivider(
                        color = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                HomeGroupedTaskRow(
                    item = taskItem,
                    isOverdue = isOverdue,
                    today = today,
                    onClick = { onOpenTask(taskItem.task.id) },
                    onToggleComplete = { onToggleTaskComplete(taskItem.task.id) }
                )
            }
            val remaining = totalPending - combinedRows.size
            if (remaining > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTasks),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "+$remaining tarefa(s) em Tarefas",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (useSubtleColor) palette.info else palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeGroupedTaskRow(
    item: TaskWithDetails,
    isOverdue: Boolean,
    today: LocalDate,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val isDone = item.isCompleted
    val priorityColor = when (item.task.priority) {
        TaskPriority.URGENT -> palette.danger
        TaskPriority.HIGH -> palette.warning
        TaskPriority.NORMAL -> palette.info
        TaskPriority.LOW -> palette.textSecondary
    }
    val dueLabel = item.task.dueAt?.let { dueAt ->
        val dueDate = DateTimeUtils.toLocalDate(dueAt)
        val timeText = DateTimeUtils.formatTime(dueAt)
        val hasExplicitTime = timeText != "00:00" && timeText != "23:59"
        when {
            isOverdue -> "Atrasada · ${DateTimeUtils.formatDayMonth(dueDate)}"
            dueDate == today && hasExplicitTime -> "Hoje · $timeText"
            dueDate == today -> "Hoje"
            else -> DateTimeUtils.formatDayMonth(dueDate)
        }
    }
    val metaParts = buildList {
        if (!dueLabel.isNullOrBlank()) add(dueLabel)
        item.project?.let { add(it.name) }
        if (item.subtasks.isNotEmpty()) add("${item.completedSubtasksCount}/${item.subtasks.size} itens")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (isDone) "Concluída" else "Concluir tarefa",
            tint = when {
                isDone -> palette.positive
                isOverdue -> palette.danger
                else -> palette.textSecondary
            },
            modifier = Modifier
                .size(21.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleComplete)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.task.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (isDone) palette.textSecondary else palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (metaParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isOverdue && !isDone) palette.danger else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!isDone && (item.task.priority == TaskPriority.URGENT || item.task.priority == TaskPriority.HIGH)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(priorityColor)
            )
        }
    }
}

@Composable
internal fun HomeAgendaTodayGroupedCard(
    nextAppointment: AgendaItem.AppointmentItem?,
    remainingTodayAppointments: List<AgendaItem.AppointmentItem>,
    totalRemainingCount: Int,
    showPrimaryNext: Boolean,
    showConflictAlert: Boolean,
    useSubtleColor: Boolean,
    onOpenAgenda: () -> Unit,
    onOpenAppointment: (String) -> Unit,
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val totalCount = (if (showPrimaryNext && nextAppointment != null) 1 else 0) + totalRemainingCount
    val hasAnyConflict = showConflictAlert && (
        (showPrimaryNext && nextAppointment?.hasConflict == true) ||
            remainingTodayAppointments.any { it.hasConflict }
        )
    val accentTint = when {
        hasAnyConflict -> palette.warning
        useSubtleColor -> palette.info
        else -> palette.textPrimary
    }

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        HomeCardHeader(
            icon = Icons.Outlined.Schedule,
            iconTint = accentTint,
            title = "Agora e Próximo",
            badgeText = if (totalCount > 0) "$totalCount" else null,
            badgeColor = if (hasAnyConflict) palette.warning else palette.textSecondary,
            actionLabel = "Agenda",
            onAction = onOpenAgenda,
            attentionSeverity = attentionSeverity,
            attentionMotion = AttentionIconMotion.PULSE
        )

        Spacer(modifier = Modifier.height(10.dp))

        val showEmpty = (!showPrimaryNext || nextAppointment == null) && remainingTodayAppointments.isEmpty()
        if (showEmpty) {
            Text(
                text = "Agenda livre — nenhum compromisso agendado para agora.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        } else {
            if (showPrimaryNext && nextAppointment != null) {
                val appt = nextAppointment.appointment
                val isConflict = showConflictAlert && nextAppointment.hasConflict
                val highlightColor = if (isConflict) palette.warning else if (useSubtleColor) palette.info else palette.highlight
                Surface(
                    onClick = { onOpenAppointment(appt.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = highlightColor.copy(alpha = if (palette.isDark) 0.10f else 0.08f),
                    border = BorderStroke(
                        1.dp,
                        highlightColor.copy(alpha = if (isConflict) 0.45f else 0.22f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PRÓXIMO COMPROMISSO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isConflict) palette.warning else if (useSubtleColor) palette.info else palette.textSecondary
                            )
                            Text(
                                text = if (appt.isAllDay) {
                                    "${DateTimeUtils.formatDayMonth(nextAppointment.date)} · Dia inteiro"
                                } else {
                                    "${DateTimeUtils.formatTime(appt.startAt)}–${DateTimeUtils.formatTime(appt.endAt)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = appt.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            if (nextAppointment.recurrenceId != null || nextAppointment.isVirtualRecurrence) add("Recorrente")
                            nextAppointment.category?.let { add(it.name) }
                            if (appt.location.isNotBlank()) add(appt.location)
                        }.joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isConflict) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Conflito",
                                    tint = palette.warning,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Conflito com: ${nextAppointment.conflictTitles.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.warning,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (remainingTodayAppointments.isNotEmpty()) {
                if (showPrimaryNext && nextAppointment != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                remainingTodayAppointments.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.65f),
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    HomeGroupedAppointmentRow(
                        item = item,
                        showConflictAlert = showConflictAlert,
                        onClick = { onOpenAppointment(item.appointment.id) }
                    )
                }
                val hiddenCount = totalRemainingCount - remainingTodayAppointments.size
                if (hiddenCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAgenda),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "+$hiddenCount compromisso(s) na Agenda",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (useSubtleColor) palette.info else palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGroupedAppointmentRow(
    item: AgendaItem.AppointmentItem,
    showConflictAlert: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val appt = item.appointment
    val isRecurring = item.recurrenceId != null || item.isVirtualRecurrence
    val isConflict = showConflictAlert && item.hasConflict

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (appt.isAllDay) "Dia" else DateTimeUtils.formatTime(appt.startAt),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (isConflict) palette.warning else palette.textPrimary,
            modifier = Modifier.width(46.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = appt.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isRecurring) {
                    Icon(
                        imageVector = Icons.Outlined.Repeat,
                        contentDescription = "Recorrente",
                        tint = palette.accentNeon,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            val sub = buildList {
                if (!appt.isAllDay) add("até ${DateTimeUtils.formatTime(appt.endAt)}")
                item.category?.let { add(it.name) }
                if (appt.location.isNotBlank()) add(appt.location)
            }.joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isConflict) palette.warning else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isConflict) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "Conflito",
                tint = palette.warning,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun HomeFinancePulseGroupedCard(
    financeSummary: FinanceSummary,
    totalUpcomingEventCostCents: Long,
    paidUpcomingEventCostCents: Long,
    useSubtleColor: Boolean,
    onOpenFinance: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val hasDeclaredBalance = financeSummary.declaredBalanceCents != 0L
    val heroLabel = if (hasDeclaredBalance) "Saldo declarado" else "Resultado do mês"
    val heroValueCents = if (hasDeclaredBalance) financeSummary.declaredBalanceCents else financeSummary.monthResultCents
    val monthResult = financeSummary.monthResultCents
    val walletTint = if (useSubtleColor) palette.positive else palette.accentNeon
    val recentCashflow = financeSummary.monthlyCashflow.takeLast(6)

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = onOpenFinance
    ) {
        HomeCardHeader(
            icon = Icons.Outlined.AccountBalanceWallet,
            iconTint = walletTint,
            title = "Pulso Financeiro",
            badgeText = if (financeSummary.overdueExpenseCents > 0L) "Vencidas" else null,
            badgeColor = palette.danger,
            actionLabel = "Finanças",
            onAction = onOpenFinance,
            attentionSeverity = attentionSeverity
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heroLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateTimeUtils.formatBrl(heroValueCents),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (hasDeclaredBalance && (financeSummary.receivedIncomeCents > 0L || financeSummary.paidExpenseCents > 0L)) {
                val deltaColor = if (monthResult >= 0L) palette.positive else palette.danger
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = deltaColor.copy(alpha = if (palette.isDark) 0.14f else 0.10f)
                ) {
                    Text(
                        text = (if (monthResult >= 0L) "+" else "") + DateTimeUtils.formatBrl(monthResult),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = deltaColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FinanceMiniMetricBox(
                label = "Receitas",
                value = DateTimeUtils.formatBrl(financeSummary.receivedIncomeCents),
                accent = palette.positive,
                modifier = Modifier.weight(1f)
            )
            FinanceMiniMetricBox(
                label = "Despesas",
                value = DateTimeUtils.formatBrl(financeSummary.paidExpenseCents),
                accent = palette.danger,
                modifier = Modifier.weight(1f)
            )
            if (financeSummary.pendingExpenseCents > 0L || financeSummary.overdueExpenseCents > 0L) {
                val pendingTotal = financeSummary.pendingExpenseCents + financeSummary.overdueExpenseCents
                FinanceMiniMetricBox(
                    label = if (financeSummary.overdueExpenseCents > 0L) "Em aberto" else "A pagar",
                    value = DateTimeUtils.formatBrl(pendingTotal),
                    accent = if (financeSummary.overdueExpenseCents > 0L) palette.danger else palette.warning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (recentCashflow.any { it.receivedIncomeCents > 0L || it.paidExpenseCents > 0L }) {
            Spacer(modifier = Modifier.height(12.dp))
            HomeFinanceMiniCashflowChart(points = recentCashflow)
        }

        val nextDue = financeSummary.nextDueTransaction
        if (nextDue != null || totalUpcomingEventCostCents > 0L) {
            HorizontalDivider(
                color = palette.border.copy(alpha = 0.65f),
                modifier = Modifier.padding(vertical = 10.dp)
            )
            if (nextDue != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTransaction(nextDue.transaction.id) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Próximo vencimento",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = nextDue.transaction.description,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = DateTimeUtils.formatBrl(nextDue.transaction.amountCents),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.warning
                        )
                        nextDue.transaction.dueAt?.let { dueAt ->
                            Text(
                                text = DateTimeUtils.formatDayMonth(DateTimeUtils.toLocalDate(dueAt)),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else if (totalUpcomingEventCostCents > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custos previstos em eventos",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = buildString {
                            append(DateTimeUtils.formatBrl(totalUpcomingEventCostCents))
                            if (paidUpcomingEventCostCents > 0L) {
                                append(" · pago ${DateTimeUtils.formatBrl(paidUpcomingEventCostCents)}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceMiniMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.72f else 0.85f),
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeFinanceMiniCashflowChart(
    points: List<MonthlyCashflowPoint>
) {
    val palette = LocalNexusPalette.current
    val maxVal = points.maxOfOrNull { maxOf(it.receivedIncomeCents, it.paidExpenseCents) }
        ?.coerceAtLeast(1L) ?: 1L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        points.forEach { point ->
            val incomeFrac = (point.receivedIncomeCents.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
            val expenseFrac = (point.paidExpenseCents.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .fillMaxHeight(if (point.receivedIncomeCents > 0L) incomeFrac else 0.08f)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                if (point.receivedIncomeCents > 0L) palette.positive.copy(alpha = 0.85f)
                                else palette.chartTrack
                            )
                    )
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .fillMaxHeight(if (point.paidExpenseCents > 0L) expenseFrac else 0.08f)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                if (point.paidExpenseCents > 0L) palette.danger.copy(alpha = 0.72f)
                                else palette.chartTrack
                            )
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = point.yearMonthLabel.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun HomeGoalsGroupedCard(
    personalGoals: List<PersonalGoalWithDetails>,
    financialGoals: List<FinancialGoalEntity>,
    totalGoalsCount: Int,
    useSubtleColor: Boolean,
    onOpenPlanning: (String?) -> Unit,
    onOpenFinance: () -> Unit,
    wellnessState: NotyrWellnessState? = null,
    today: LocalDate = DateTimeUtils.todayLocalDate(),
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val hasAny = personalGoals.isNotEmpty() || financialGoals.isNotEmpty()

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        HomeCardHeader(
            icon = Icons.Outlined.LocalFireDepartment,
            iconTint = palette.warning,
            title = "Hábitos & Metas",
            badgeText = if (totalGoalsCount > 0) "$totalGoalsCount" else null,
            badgeColor = palette.warning,
            actionLabel = "Planejar",
            onAction = { onOpenPlanning(null) },
            attentionSeverity = attentionSeverity,
            attentionMotion = AttentionIconMotion.PULSE
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (wellnessState != null) {
            HomeDailyHabitsEmbeddedSection(
                wellnessState = wellnessState,
                today = today
            )
            if (hasAny) {
                HorizontalDivider(
                    color = palette.border.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        }

        if (!hasAny) {
            if (wellnessState == null) {
                Text(
                    text = "Nenhum objetivo ativo ainda. Toque em Planejar para criar metas e acompanhar evolução.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlanning(null) }
                )
            }
        } else {
            var renderedCount = 0
            personalGoals.forEach { pg ->
                if (renderedCount > 0) {
                    HorizontalDivider(
                        color = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                renderedCount++
                val fraction = (pg.progressPercent / 100f).coerceIn(0f, 1f)
                val subtitle = buildList {
                    pg.category?.let { add(it.name) }
                    if (pg.milestones.isNotEmpty()) {
                        add("${pg.completedMilestonesCount}/${pg.milestones.size} marcos")
                    } else if (pg.linkedTasks.isNotEmpty()) {
                        add("${pg.completedTasksCount}/${pg.linkedTasks.size} tarefas")
                    }
                    if (pg.isOverdue) add("Prazo vencido")
                }.joinToString(" · ")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlanning(pg.goal.id) }
                        .padding(vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pg.goal.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${pg.progressPercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (pg.isOverdue) palette.danger else palette.positive
                        )
                    }
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pg.isOverdue) palette.danger else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (useSubtleColor) palette.warning else palette.highlight,
                        trackColor = palette.chartTrack
                    )
                }
            }

            financialGoals.forEach { fg ->
                if (renderedCount > 0) {
                    HorizontalDivider(
                        color = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                renderedCount++
                val fraction = if (fg.targetAmountCents > 0L) {
                    (fg.currentAmountCents.toFloat() / fg.targetAmountCents.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenFinance)
                        .padding(vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = fg.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${(fraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.positive
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${DateTimeUtils.formatBrl(fg.currentAmountCents)} de ${DateTimeUtils.formatBrl(fg.targetAmountCents)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (useSubtleColor) palette.accentNeon else palette.highlight,
                        trackColor = palette.chartTrack
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeUpcomingEventsGroupedCard(
    events: List<EventWithDetails>,
    totalEventsCount: Int,
    today: LocalDate,
    useSubtleColor: Boolean,
    onOpenEvent: (String) -> Unit,
    onOpenEvents: () -> Unit,
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val iconTint = if (useSubtleColor) palette.info else palette.textPrimary

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        HomeCardHeader(
            icon = Icons.Outlined.Event,
            iconTint = iconTint,
            title = "Próximos Eventos",
            badgeText = "$totalEventsCount",
            badgeColor = palette.textSecondary,
            actionLabel = "Eventos",
            onAction = onOpenEvents,
            attentionSeverity = attentionSeverity
        )

        Spacer(modifier = Modifier.height(10.dp))

        events.forEachIndexed { index, ew ->
            if (index > 0) {
                HorizontalDivider(
                    color = palette.border.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            val startDate = DateTimeUtils.toLocalDate(ew.event.startAt)
            val daysUntil = ChronoUnit.DAYS.between(today, startDate)
            val countdownLabel = when {
                daysUntil <= 0L -> "Hoje"
                daysUntil == 1L -> "Amanhã"
                else -> "Em ${daysUntil}d"
            }
            val meta = buildList {
                add(DateTimeUtils.formatDayMonth(startDate))
                if (!ew.event.isAllDay) add(DateTimeUtils.formatTime(ew.event.startAt))
                if (ew.event.locationName.isNotBlank()) add(ew.event.locationName)
                else if (ew.event.city.isNotBlank()) add(ew.event.city)
                if (ew.estimatedTotalCostCents > 0L) add(DateTimeUtils.formatBrl(ew.estimatedTotalCostCents))
            }.joinToString(" · ")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenEvent(ew.event.id) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ew.event.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = (if (daysUntil <= 1L) palette.accentNeon else palette.textSecondary)
                        .copy(alpha = if (palette.isDark) 0.16f else 0.12f)
                ) {
                    Text(
                        text = countdownLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (daysUntil <= 1L) palette.accentNeon else palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
