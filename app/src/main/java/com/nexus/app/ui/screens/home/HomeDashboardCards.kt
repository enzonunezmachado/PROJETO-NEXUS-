package com.nexus.app.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.TaskDistributionSummary
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.charts.TaskRingChart
import com.nexus.app.ui.components.charts.TaskRingSliceKind
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

@Composable
internal fun HomeTaskRingCard(
    distribution: TaskDistributionSummary,
    today: LocalDate,
    onOpenTasks: () -> Unit,
    onOpenTasksOverdue: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexusCard(modifier = modifier, elevated = true) {
        SectionHeader(
            title = "Tarefas do mês",
            actionLabel = "Ver todas",
            onAction = onOpenTasks
        )
        Spacer(modifier = Modifier.height(8.dp))
        TaskRingChart(
            completedCount = distribution.completedCount,
            inProgressCount = distribution.inProgressCount,
            pendingCount = distribution.pendingCount,
            overdueCount = distribution.overdueCount,
            undatedPendingCount = distribution.undatedPendingCount,
            periodLabel = DateTimeUtils.formatMonthYear(today),
            onSliceClick = { kind ->
                when (kind) {
                    TaskRingSliceKind.COMPLETED,
                    TaskRingSliceKind.IN_PROGRESS,
                    TaskRingSliceKind.PENDING -> onOpenTasks()
                }
            },
            onOverdueClick = onOpenTasksOverdue
        )
    }
}

@Composable
internal fun HomeNextAppointmentSection(
    nextAppointment: AgendaItem.AppointmentItem?,
    useSubtleColor: Boolean,
    showConflictAlert: Boolean,
    onOpenAgenda: () -> Unit,
    onOpenAppointment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Column(modifier = modifier) {
        SectionHeader(
            title = "Próximo compromisso",
            actionLabel = "Agenda",
            onAction = onOpenAgenda
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (nextAppointment == null) {
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = if (useSubtleColor) palette.info else palette.textSecondary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Nenhum compromisso futuro agendado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            AppointmentCompactCard(
                item = nextAppointment,
                showConflictAlert = showConflictAlert,
                onClick = { onOpenAppointment(nextAppointment.appointment.id) }
            )
        }
    }
}

@Composable
internal fun HomeUpcomingEventCostsCard(
    totalUpcomingEventCostCents: Long,
    paidUpcomingEventCostCents: Long,
    onOpenFinance: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = false,
        onClick = onOpenFinance
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Custos previstos em eventos",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateTimeUtils.formatBrl(totalUpcomingEventCostCents),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
                if (paidUpcomingEventCostCents > 0L) {
                    Text(
                        text = "Pago: ${DateTimeUtils.formatBrl(paidUpcomingEventCostCents)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.positive
                    )
                }
            }
            TextButton(onClick = onOpenFinance) {
                Text("Finanças", color = palette.info)
            }
        }
    }
}

@Composable
internal fun HomeFinancialGoalCard(
    goal: FinancialGoalEntity,
    useSubtleColor: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val fraction = if (goal.targetAmountCents > 0L) {
        (goal.currentAmountCents.toFloat() / goal.targetAmountCents.toFloat()).coerceIn(0f, 1f)
    } else 0f

    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(goal.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(
                "${(fraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = palette.positive
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (useSubtleColor) palette.accentNeon else palette.highlight,
            trackColor = palette.chartTrack
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${DateTimeUtils.formatBrl(goal.currentAmountCents)} de ${DateTimeUtils.formatBrl(goal.targetAmountCents)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary
        )
    }
}
