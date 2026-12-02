package com.nexus.app.ui.screens.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.model.GlobalSearchResults
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.TaskRowCard
import com.nexus.app.ui.screens.events.EventSummaryCard
import com.nexus.app.ui.screens.finance.TransactionRowCard
import com.nexus.app.ui.screens.home.AppointmentCompactCard
import com.nexus.app.ui.screens.planning.PersonalGoalCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun GlobalSearchScreen(
    query: String,
    results: GlobalSearchResults,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenGoal: (String) -> Unit,
    onOpenAppointment: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onToggleSettleTransaction: (String) -> Unit = {},
    onOpenFinanceCards: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Voltar",
                    tint = palette.textPrimary
                )
            }
            NexusTextField(
                value = query,
                onValueChange = onQueryChange,
                label = "Pesquisar no NEXUS",
                placeholder = "Tarefas, objetivos, projetos, eventos ou financeiro",
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Limpar busca",
                                tint = palette.textSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (query.isBlank()) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "Pesquisa global",
                        subtitle = "Pesquise em tarefas, objetivos pessoais, projetos, compromissos, eventos, lançamentos financeiros e cartões."
                    )
                }
            } else if (results.isEmpty) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "Nenhum resultado",
                        subtitle = "Nenhum registro encontrado para \"$query\"."
                    )
                }
            } else {
                if (results.tasks.isNotEmpty()) {
                    item { SectionHeader(title = "Tarefas", trailing = "${results.tasks.size}") }
                    items(results.tasks, key = { "gs_t_${it.task.id}" }) { task ->
                        TaskRowCard(
                            item = task,
                            onClick = { onOpenTask(task.task.id) },
                            onToggleComplete = { onToggleTaskComplete(task.task.id) }
                        )
                    }
                }
                if (results.events.isNotEmpty()) {
                    item { SectionHeader(title = "Eventos", trailing = "${results.events.size}") }
                    items(results.events, key = { "gs_ev_${it.event.id}" }) { ew ->
                        EventSummaryCard(
                            item = ew,
                            onClick = { onOpenEvent(ew.event.id) }
                        )
                    }
                }
                if (results.transactions.isNotEmpty()) {
                    item { SectionHeader(title = "Lançamentos financeiros", trailing = "${results.transactions.size}") }
                    items(results.transactions, key = { "gs_tx_${it.transaction.id}" }) { tx ->
                        TransactionRowCard(
                            item = tx,
                            onClick = { onOpenTransaction(tx.transaction.id) },
                            onToggleSettle = { onToggleSettleTransaction(tx.transaction.id) }
                        )
                    }
                }
                if (results.creditCards.isNotEmpty()) {
                    item { SectionHeader(title = "Cartões", trailing = "${results.creditCards.size}") }
                    items(results.creditCards, key = { "gs_cc_${it.id}" }) { card ->
                        NexusCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            onClick = onOpenFinanceCards
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CreditCard, contentDescription = null, tint = palette.highlight)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(card.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text(
                                        text = "${card.institution.ifBlank { "Cartão" }} · Fecha dia ${card.closingDay} · Vence dia ${card.dueDay}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                if (results.projects.isNotEmpty()) {
                    item { SectionHeader(title = "Projetos", trailing = "${results.projects.size}") }
                    items(results.projects, key = { "gs_p_${it.project.id}" }) { pw ->
                        NexusCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            onClick = { onOpenProject(pw.project.id) }
                        ) {
                            Text(pw.project.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "${pw.project.status.label} · ${pw.completedTasks}/${pw.totalTasks} concluídas (${pw.progressPercent}%)",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                    }
                }
                if (results.personalGoals.isNotEmpty()) {
                    item { SectionHeader(title = "Objetivos pessoais", trailing = "${results.personalGoals.size}") }
                    items(results.personalGoals, key = { "gs_pg_${it.goal.id}" }) { pg ->
                        PersonalGoalCard(
                            item = pg,
                            onClick = { onOpenGoal(pg.goal.id) }
                        )
                    }
                }
                if (results.appointments.isNotEmpty()) {
                    item { SectionHeader(title = "Compromissos", trailing = "${results.appointments.size}") }
                    items(results.appointments, key = { "gs_a_${it.appointment.id}" }) { appt ->
                        AppointmentCompactCard(
                            item = appt,
                            onClick = { onOpenAppointment(appt.appointment.id) }
                        )
                    }
                }
            }
        }
    }
}
