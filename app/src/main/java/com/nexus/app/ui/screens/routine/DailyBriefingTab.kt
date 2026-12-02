package com.nexus.app.ui.screens.routine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.TaskRowCard
import com.nexus.app.ui.screens.events.EventSummaryCard
import com.nexus.app.ui.screens.home.AppointmentCompactCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun DailyBriefingTab(
    snapshot: DailyBriefingSnapshot,
    onMarkReviewed: () -> Unit,
    onOpenAppointment: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onPostponeTaskToTomorrow: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onSettleTransaction: (String) -> Unit,
    onPostponeTransactionToTomorrow: (String) -> Unit,
    onOpenFinanceCards: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val today = DateTimeUtils.todayLocalDate()
    val billsCount = snapshot.billsDueToday.size + snapshot.overdueBills.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = palette.highlight)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Briefing Diário",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = DateTimeUtils.formatFullDateWithWeekday(today),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                    if (snapshot.isReviewedToday) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = palette.positive)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Revisado", style = MaterialTheme.typography.labelMedium, color = palette.positive)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${snapshot.todayAppointments.size} compromissos · ${snapshot.todayTasks.size} tarefas hoje · ${snapshot.overdueTasks.size} atrasadas · $billsCount contas (${DateTimeUtils.formatBrl(snapshot.totalBillsDueAmountCents)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                if (!snapshot.isReviewedToday) {
                    Spacer(modifier = Modifier.height(12.dp))
                    NexusPrimaryButton(
                        text = "Marcar Briefing como revisado",
                        onClick = onMarkReviewed,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (snapshot.todayAppointments.isNotEmpty()) {
            item {
                SectionHeader(title = "Compromissos de hoje", trailing = "${snapshot.todayAppointments.size}")
            }
            items(snapshot.todayAppointments, key = { "db_appt_${it.id}" }) { appt ->
                AppointmentCompactCard(
                    item = appt,
                    onClick = { onOpenAppointment(appt.appointment.id) }
                )
            }
        }

        if (snapshot.overdueTasks.isNotEmpty()) {
            item {
                SectionHeader(title = "Tarefas atrasadas", trailing = "${snapshot.overdueTasks.size}")
            }
            items(snapshot.overdueTasks, key = { "db_over_t_${it.task.id}" }) { tw ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskRowCard(
                        item = tw,
                        onClick = { onOpenTask(tw.task.id) },
                        onToggleComplete = { onToggleTaskComplete(tw.task.id) }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onPostponeTaskToTomorrow(tw.task.id) }) {
                            Text("Adiar p/ amanhã", color = palette.info)
                        }
                    }
                }
            }
        }

        if (snapshot.todayTasks.isNotEmpty()) {
            item {
                SectionHeader(title = "Tarefas de hoje", trailing = "${snapshot.todayTasks.size}")
            }
            items(snapshot.todayTasks, key = { "db_tod_t_${it.task.id}" }) { tw ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskRowCard(
                        item = tw,
                        onClick = { onOpenTask(tw.task.id) },
                        onToggleComplete = { onToggleTaskComplete(tw.task.id) }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onPostponeTaskToTomorrow(tw.task.id) }) {
                            Text("Adiar p/ amanhã", color = palette.info)
                        }
                    }
                }
            }
        }

        if (snapshot.todayEvents.isNotEmpty()) {
            item {
                SectionHeader(title = "Eventos de hoje", trailing = "${snapshot.todayEvents.size}")
            }
            items(snapshot.todayEvents, key = { "db_ev_${it.event.id}" }) { ew ->
                EventSummaryCard(item = ew, onClick = { onOpenEvent(ew.event.id) })
            }
        }

        val allBills = (snapshot.overdueBills + snapshot.billsDueToday).distinctBy { it.transaction.id }
        if (allBills.isNotEmpty()) {
            item {
                SectionHeader(title = "Contas vencendo hoje ou em atraso", trailing = "${allBills.size}")
            }
            items(allBills, key = { "db_tx_${it.transaction.id}" }) { tw ->
                val tx = tw.transaction
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true, onClick = { onOpenTransaction(tx.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.description, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "${tx.status.label} · ${tx.dueAt?.let { DateTimeUtils.formatDate(it) } ?: "Sem data"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Text(
                            text = DateTimeUtils.formatBrl(tx.amountCents),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.warning
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onPostponeTransactionToTomorrow(tx.id) }) {
                            Text("Adiar p/ amanhã", color = palette.info)
                        }
                        TextButton(onClick = { onSettleTransaction(tx.id) }) {
                            Text("Quitar", color = palette.positive)
                        }
                    }
                }
            }
        }

        if (snapshot.statementsDueTodayOrOverdue.isNotEmpty()) {
            item {
                SectionHeader(title = "Faturas de cartão", trailing = "${snapshot.statementsDueTodayOrOverdue.size}")
            }
            items(snapshot.statementsDueTodayOrOverdue, key = { "db_st_${it.statement.id}" }) { sw ->
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true, onClick = onOpenFinanceCards) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sw.card.name} (${sw.statement.yearMonth})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "Vence ${DateTimeUtils.formatDate(sw.statement.dueAt)} · ${sw.statement.status.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Text(
                            text = DateTimeUtils.formatBrl(sw.totalCents),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.danger
                        )
                    }
                }
            }
        }

        if (
            snapshot.todayAppointments.isEmpty() &&
            snapshot.overdueTasks.isEmpty() &&
            snapshot.todayTasks.isEmpty() &&
            snapshot.todayEvents.isEmpty() &&
            allBills.isEmpty() &&
            snapshot.statementsDueTodayOrOverdue.isEmpty()
        ) {
            item {
                NexusEmptyState(
                    icon = Icons.Outlined.WbSunny,
                    title = "Dia limpo no radar",
                    subtitle = "Não há compromissos, tarefas ou contas vencendo hoje."
                )
            }
        }
    }
}
