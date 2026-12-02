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
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.TaskRowCard
import com.nexus.app.ui.screens.events.EventSummaryCard
import com.nexus.app.ui.screens.finance.TransactionRowCard
import com.nexus.app.ui.screens.home.AppointmentCompactCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun NightReviewTab(
    snapshot: NightReviewSnapshot,
    history: List<BriefingHistoryEntity>,
    onMarkReviewed: () -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onPostponeTaskToTomorrow: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onSettleTransaction: (String) -> Unit,
    onPostponeTransactionToTomorrow: (String) -> Unit,
    onOpenAppointment: (String) -> Unit,
    onOpenEvent: (String) -> Unit
) {
    val palette = LocalNexusPalette.current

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
                        Icon(Icons.Outlined.NightsStay, contentDescription = null, tint = palette.highlight)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Revisão Noturna", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "Fechamento do dia e preparação de amanhã",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                    if (snapshot.isReviewedTonight) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = palette.positive)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Concluída", style = MaterialTheme.typography.labelMedium, color = palette.positive)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Concluídas hoje: ${snapshot.completedTasksToday.size} · Tarefas em aberto: ${snapshot.pendingTasksTodayOrOverdue.size} · Contas pendentes: ${snapshot.pendingBillsTodayOrOverdue.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                if (!snapshot.isReviewedTonight) {
                    Spacer(modifier = Modifier.height(12.dp))
                    NexusPrimaryButton(
                        text = "Fechar revisão de hoje",
                        onClick = onMarkReviewed,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (snapshot.pendingTasksTodayOrOverdue.isNotEmpty()) {
            item {
                SectionHeader(title = "Tarefas em aberto de hoje / atrasadas", trailing = "${snapshot.pendingTasksTodayOrOverdue.size}")
            }
            items(snapshot.pendingTasksTodayOrOverdue, key = { "nr_t_${it.task.id}" }) { tw ->
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true, onClick = { onOpenTask(tw.task.id) }) {
                    Text(tw.task.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    tw.task.dueAt?.let { due ->
                        Text(
                            text = "Prazo: ${DateTimeUtils.formatDate(due)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onPostponeTaskToTomorrow(tw.task.id) }) {
                            Text("Adiar p/ amanhã", color = palette.info)
                        }
                        TextButton(onClick = { onToggleTaskComplete(tw.task.id) }) {
                            Text("Concluir", color = palette.positive)
                        }
                    }
                }
            }
        }

        if (snapshot.pendingBillsTodayOrOverdue.isNotEmpty()) {
            item {
                SectionHeader(title = "Contas em aberto de hoje / vencidas", trailing = "${snapshot.pendingBillsTodayOrOverdue.size}")
            }
            items(snapshot.pendingBillsTodayOrOverdue, key = { "nr_tx_${it.transaction.id}" }) { tw ->
                val tx = tw.transaction
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true, onClick = { onOpenTransaction(tx.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tx.description, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Text(DateTimeUtils.formatBrl(tx.amountCents), style = MaterialTheme.typography.titleMedium, color = palette.warning)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onPostponeTransactionToTomorrow(tx.id) }) {
                            Text("Adiar p/ amanhã", color = palette.info)
                        }
                        TextButton(onClick = { onSettleTransaction(tx.id) }) {
                            Text("Pagar", color = palette.positive)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Prévia de amanhã")
        }

        if (
            snapshot.tomorrowAppointments.isEmpty() &&
            snapshot.tomorrowTasks.isEmpty() &&
            snapshot.tomorrowEvents.isEmpty() &&
            snapshot.tomorrowBills.isEmpty()
        ) {
            item {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Nenhum compromisso, tarefa, evento ou conta agendado para amanhã.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            items(snapshot.tomorrowAppointments, key = { "tm_a_${it.id}" }) { appt ->
                AppointmentCompactCard(item = appt, onClick = { onOpenAppointment(appt.appointment.id) })
            }
            items(snapshot.tomorrowTasks, key = { "tm_t_${it.task.id}" }) { tw ->
                TaskRowCard(item = tw, onClick = { onOpenTask(tw.task.id) }, onToggleComplete = { onToggleTaskComplete(tw.task.id) })
            }
            items(snapshot.tomorrowEvents, key = { "tm_e_${it.event.id}" }) { ew ->
                EventSummaryCard(item = ew, onClick = { onOpenEvent(ew.event.id) })
            }
            items(snapshot.tomorrowBills, key = { "tm_b_${it.transaction.id}" }) { tw ->
                TransactionRowCard(item = tw, onClick = { onOpenTransaction(tw.transaction.id) }, onToggleSettle = { onSettleTransaction(tw.transaction.id) })
            }
        }

        if (history.isNotEmpty()) {
            item {
                SectionHeader(title = "Histórico recente de briefings")
            }
            items(history.take(10), key = { it.id }) { item ->
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(item.briefingType.label, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(item.dateIso, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(item.summaryText, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    item.reviewedAt?.let { rev ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Revisado em ${DateTimeUtils.formatDateTime(rev)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.positive
                        )
                    }
                }
            }
        }
    }
}
