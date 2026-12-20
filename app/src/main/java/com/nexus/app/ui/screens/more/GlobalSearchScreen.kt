package com.nexus.app.ui.screens.more

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.crm.NotyrPhoneLinks
import com.nexus.app.data.crm.searchCrmLeads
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
    onOpenCrmLeads: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val crmState by NotyrCrmStore.state.collectAsStateWithLifecycle()
    val matchedLeads = remember(crmState.leads, query) { searchCrmLeads(crmState.leads, query) }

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
                label = "Pesquisar no NOTYR",
                placeholder = "Tarefas, leads CRM, objetivos, eventos ou financeiro",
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
                        subtitle = "Pesquise em leads do CRM, tarefas, objetivos pessoais, projetos, compromissos, eventos, finanças e cartões."
                    )
                }
            } else if (results.isEmpty && matchedLeads.isEmpty()) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "Nenhum resultado",
                        subtitle = "Nenhum registro encontrado para \"$query\"."
                    )
                }
            } else {
                if (matchedLeads.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "CRM & Leads",
                            trailing = "${matchedLeads.size}",
                            actionLabel = "Abrir CRM",
                            onAction = onOpenCrmLeads
                        )
                    }
                    items(matchedLeads, key = { "gs_crm_${it.id}" }) { lead ->
                        val whatsAppUrl = remember(lead.phone) { NotyrPhoneLinks.buildWhatsAppUrl(lead.phone) }
                        val dialUri = remember(lead.phone) { NotyrPhoneLinks.buildDialUri(lead.phone) }
                        val subtitle = buildList {
                            if (lead.company.isNotBlank()) add(lead.company)
                            if (lead.phone.isNotBlank()) add(NotyrPhoneLinks.formatDisplayPhone(lead.phone))
                            if (lead.status.isNotBlank()) add(lead.status)
                        }.joinToString(" · ")
                        NexusCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            onClick = onOpenCrmLeads
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lead.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (lead.nextStep.isNotBlank()) {
                                        Text(
                                            text = "Próximo passo: ${lead.nextStep}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.info,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (whatsAppUrl != null) {
                                    Surface(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(whatsAppUrl)))
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.positive.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, palette.positive.copy(alpha = 0.45f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                                            contentDescription = "WhatsApp de ${lead.name}",
                                            tint = palette.positive,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(17.dp)
                                        )
                                    }
                                }
                                if (dialUri != null) {
                                    Surface(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(dialUri)))
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.info.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, palette.info.copy(alpha = 0.45f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Call,
                                            contentDescription = "Ligar para ${lead.name}",
                                            tint = palette.info,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
