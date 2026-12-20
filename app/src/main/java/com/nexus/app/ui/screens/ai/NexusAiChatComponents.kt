package com.nexus.app.ui.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.AiChatActionKind
import com.nexus.app.data.ai.AiChatExecutedAction
import com.nexus.app.data.ai.AiChatMessage
import com.nexus.app.data.ai.AiChatRole
import com.nexus.app.data.ai.AiChatSessionSummary
import com.nexus.app.data.ai.AiChatTaskChoice
import com.nexus.app.data.ai.SerializableSmartPlan
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

@Composable
internal fun AiChatMessageBubble(
    message: AiChatMessage,
    isBusy: Boolean,
    onUndoAction: (messageId: String, action: AiChatExecutedAction) -> Unit,
    onSelectDisambiguationChoice: (choice: AiChatTaskChoice) -> Unit,
    onUpdateMessagePlan: (messageId: String, updatedPlan: SerializableSmartPlan) -> Unit,
    onConfirmMessagePlan: (messageId: String, plan: SerializableSmartPlan) -> Unit
) {
    val palette = LocalNexusPalette.current
    val isUser = message.role == AiChatRole.USER

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Surface(
                modifier = Modifier.widthIn(max = 310.dp),
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 6.dp
                ),
                color = palette.highlight.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.hasImageAttachment) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = palette.accentNeon,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Print anexado",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentNeon
                            )
                        }
                    }
                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(0.95f),
                shape = RoundedCornerShape(
                    topStart = 6.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 20.dp
                ),
                color = palette.surfaceElevated,
                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.85f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Cabeçalho discreto da resposta (NOTYR IA + selo Offline quando aplicável)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexusGeminiSparkleIcon(size = 13.dp, tint = palette.accentNeon)
                            Text(
                                text = "NOTYR IA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                        }
                        if (message.isOfflineFallback) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.warning.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.40f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = palette.warning,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Offline",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp
                                        ),
                                        color = palette.warning
                                    )
                                }
                            }
                        }
                    }

                    // Selos cirúrgicos das ferramentas consultadas localmente
                    if (message.toolBadges.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            message.toolBadges.forEach { badge ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.background.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = badge.summaryLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = palette.textPrimary
                        )
                    }

                    // Card persistente de ação executada em Modo Híbrido + botão Desfazer
                    message.executedAction?.let { action ->
                        AiInlineExecutedActionCard(
                            action = action,
                            enabled = !isBusy,
                            onUndo = { onUndoAction(message.id, action) }
                        )
                    }

                    // Card de desambiguação quando houver mais de 1 tarefa parecida
                    if (message.disambiguationChoices.isNotEmpty()) {
                        AiInlineDisambiguationCard(
                            choices = message.disambiguationChoices,
                            enabled = !isBusy,
                            onSelect = onSelectDisambiguationChoice
                        )
                    }

                    // Card interativo de revisão/confirmação de plano (SmartInputPlan)
                    message.plan?.let { plan ->
                        AiInlinePlanReviewCard(
                            plan = plan,
                            planSaved = message.planSaved,
                            planSavedSummary = message.planSavedSummary,
                            isBusy = isBusy,
                            onUpdatePlan = { updated -> onUpdateMessagePlan(message.id, updated) },
                            onConfirm = { onConfirmMessagePlan(message.id, plan) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiInlineExecutedActionCard(
    action: AiChatExecutedAction,
    enabled: Boolean,
    onUndo: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val accent = if (action.undone) palette.textSecondary else palette.positive
    val icon = when (action.actionKind) {
        AiChatActionKind.COMPLETE_TASK -> Icons.Outlined.CheckCircle
        AiChatActionKind.POSTPONE_TASK_TOMORROW -> Icons.Outlined.Schedule
        AiChatActionKind.CREATE_TASK -> Icons.Outlined.TaskAlt
        AiChatActionKind.MEMORY_APPEND -> Icons.Outlined.Description
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.background.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (action.undone) 0.30f else 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (action.undone) "${action.summaryLabel} (desfeito)" else action.summaryLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )
                if (action.detailLabel.isNotBlank()) {
                    Text(
                        text = action.detailLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDecoration = if (action.undone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (action.undone) palette.textSecondary else palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!action.undone) {
                OutlinedButton(
                    onClick = onUndo,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Desfazer ação",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Desfazer",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AiInlineDisambiguationCard(
    choices: List<AiChatTaskChoice>,
    enabled: Boolean,
    onSelect: (AiChatTaskChoice) -> Unit
) {
    val palette = LocalNexusPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        choices.forEach { choice ->
            val actionTag = if (choice.actionKind == AiChatActionKind.COMPLETE_TASK) "Concluir" else "Adiar"
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { onSelect(choice) },
                shape = RoundedCornerShape(12.dp),
                color = palette.background.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = choice.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (choice.subtitle.isNotBlank()) {
                            Text(
                                text = choice.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accentNeon.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = actionTag,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accentNeon,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiInlinePlanReviewCard(
    plan: SerializableSmartPlan,
    planSaved: Boolean,
    planSavedSummary: String?,
    isBusy: Boolean,
    onUpdatePlan: (SerializableSmartPlan) -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val selectedCount = plan.tasks.count { it.selected } +
        plan.appointments.count { it.selected } +
        plan.events.count { it.selected } +
        plan.transactions.count { it.selected }
    val totalCount = plan.tasks.size + plan.appointments.size + plan.events.size + plan.transactions.size
    val interactive = !planSaved && !isBusy

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.background.copy(alpha = 0.78f),
        border = BorderStroke(
            width = 1.dp,
            color = if (planSaved) palette.positive.copy(alpha = 0.45f) else palette.border
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Plano estruturado ($selectedCount/$totalCount)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                if (planSaved) {
                    Text(
                        text = "Salvo ✓",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.positive
                    )
                }
            }

            if (!plan.notice.isNullOrBlank()) {
                Text(
                    text = plan.notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            // Eventos
            plan.events.forEachIndexed { idx, ev ->
                val dateStr = formatIsoShort(ev.dateIso)
                val subtitle = buildString {
                    append("$dateStr · ${ev.startTime}")
                    if (ev.locationName.isNotBlank()) append(" · ${ev.locationName}")
                    if (ev.checklist.isNotEmpty()) append(" · ${ev.checklist.size} item(ns) no checklist")
                }
                AiPlanSelectableItemRow(
                    icon = Icons.Outlined.Event,
                    tag = "Evento",
                    title = ev.name,
                    subtitle = subtitle,
                    selected = ev.selected,
                    enabled = interactive,
                    badgeLabel = null,
                    onToggle = {
                        val updated = plan.events.toMutableList()
                        updated[idx] = ev.copy(selected = !ev.selected)
                        onUpdatePlan(plan.copy(events = updated))
                    }
                )
            }

            // Compromissos
            plan.appointments.forEachIndexed { idx, appt ->
                val dateStr = formatIsoShort(appt.dateIso)
                val subtitle = buildString {
                    append("$dateStr · ${appt.startTime}–${appt.endTime}")
                    if (appt.location.isNotBlank()) append(" · ${appt.location}")
                    if (appt.checklist.isNotEmpty()) append(" · ${appt.checklist.size} checklist")
                }
                AiPlanSelectableItemRow(
                    icon = Icons.Outlined.CalendarMonth,
                    tag = "Compromisso",
                    title = appt.title,
                    subtitle = subtitle,
                    selected = appt.selected,
                    enabled = interactive,
                    badgeLabel = null,
                    onToggle = {
                        val updated = plan.appointments.toMutableList()
                        updated[idx] = appt.copy(selected = !appt.selected)
                        onUpdatePlan(plan.copy(appointments = updated))
                    }
                )
            }

            // Tarefas
            plan.tasks.forEachIndexed { idx, task ->
                val dateStr = task.dueDateIso?.let { formatIsoShort(it) } ?: "Sem data"
                val subtitle = buildString {
                    append(dateStr)
                    task.dueTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
                    if (task.subtasks.isNotEmpty()) append(" · ${task.subtasks.size} subtarefa(s)")
                }
                AiPlanSelectableItemRow(
                    icon = Icons.Outlined.TaskAlt,
                    tag = "Tarefa",
                    title = task.title,
                    subtitle = subtitle,
                    selected = task.selected,
                    enabled = interactive,
                    badgeLabel = null,
                    onToggle = {
                        val updated = plan.tasks.toMutableList()
                        updated[idx] = task.copy(selected = !task.selected)
                        onUpdatePlan(plan.copy(tasks = updated))
                    }
                )
            }

            // Financeiro (com selo Previsto quando PLANNED)
            plan.transactions.forEachIndexed { idx, tx ->
                val isPlanned = tx.status.equals("PLANNED", ignoreCase = true) ||
                    tx.status.equals("PREVISTO", ignoreCase = true)
                val sign = if (tx.type.equals("INCOME", ignoreCase = true)) "+" else "-"
                val amountStr = "$sign${DateTimeUtils.formatBrl(tx.amountCents)}"
                val subtitle = "${formatIsoShort(tx.dateIso)} · $amountStr · ${tx.categoryName.ifBlank { tx.paymentMethod }}"
                AiPlanSelectableItemRow(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    tag = if (tx.type.equals("INCOME", ignoreCase = true)) "Receita" else "Despesa",
                    title = tx.description,
                    subtitle = subtitle,
                    selected = tx.selected,
                    enabled = interactive,
                    badgeLabel = if (isPlanned) "Previsto" else null,
                    onToggle = {
                        val updated = plan.transactions.toMutableList()
                        updated[idx] = tx.copy(selected = !tx.selected)
                        onUpdatePlan(plan.copy(transactions = updated))
                    }
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            if (planSaved) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.positive.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.positive.copy(alpha = 0.40f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = palette.positive,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Salvo no NOTYR ✓",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.positive
                            )
                            if (!planSavedSummary.isNullOrBlank()) {
                                Text(
                                    text = planSavedSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = onConfirm,
                    enabled = selectedCount > 0 && !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentNeon,
                        contentColor = palette.onAccentNeon
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Text(
                        text = if (selectedCount > 0) {
                            "Confirmar e salvar ($selectedCount)"
                        } else {
                            "Marque ao menos 1 item para salvar"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiPlanSelectableItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    badgeLabel: String?,
    onToggle: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val alpha = if (selected) 1f else 0.56f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onToggle),
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceElevated.copy(alpha = if (selected) 0.9f else 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.border else palette.border.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                contentDescription = if (selected) "Selecionado" else "Desmarcado",
                tint = if (selected) palette.accentNeon else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary.copy(alpha = alpha),
                modifier = Modifier.size(15.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary.copy(alpha = alpha),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.warning.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.warning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$tag · $subtitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary.copy(alpha = alpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun AiChatSessionsSheetDialog(
    sessions: List<AiChatSessionSummary>,
    activeSessionId: String,
    onDismiss: () -> Unit,
    onSelectSession: (String) -> Unit,
    onCreateNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = palette.accentNeon,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Conversas da IA",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NexusGlassPill(
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            onClick = {
                                onCreateNewSession()
                                onDismiss()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Novo chat",
                                tint = palette.background,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Novo chat",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.background
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Fechar",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Cada conversa fica salva em arquivo local próprio. Apagar um chat remove apenas o histórico — nunca apaga tarefas, eventos ou finanças salvos no NOTYR.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                HorizontalDivider(color = palette.border.copy(alpha = 0.6f))

                if (sessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nenhuma conversa salva ainda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sessions, key = { it.id }) { summary ->
                            val isActive = summary.id == activeSessionId
                            val isConfirmingDelete = pendingDeleteId == summary.id

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectSession(summary.id)
                                        onDismiss()
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive) {
                                    palette.highlight.copy(alpha = 0.14f)
                                } else {
                                    palette.background.copy(alpha = 0.6f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isActive) palette.highlight.copy(alpha = 0.45f) else palette.border
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = summary.title.ifBlank { "Nova conversa" },
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${summary.messageCount} msg(s)" +
                                                    if (summary.lastPreview.isNotBlank()) " · ${summary.lastPreview}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!isConfirmingDelete) {
                                            IconButton(
                                                onClick = { pendingDeleteId = summary.id },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Apagar conversa",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (isConfirmingDelete) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Text(
                                                text = "Apagar só o histórico?",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.danger,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { pendingDeleteId = null },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Cancelar", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                            }
                                            TextButton(
                                                onClick = {
                                                    pendingDeleteId = null
                                                    onDeleteSession(summary.id)
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    "Apagar",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = palette.danger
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
        }
    }
}

private fun formatIsoShort(iso: String): String =
    runCatching { DateTimeUtils.formatDayMonth(LocalDate.parse(iso)) }.getOrDefault(iso)
