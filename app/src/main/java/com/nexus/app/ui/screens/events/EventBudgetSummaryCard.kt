package com.nexus.app.ui.screens.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.events.NotyrEventBudgetDraft
import com.nexus.app.data.events.NotyrEventBudgetStore
import com.nexus.app.data.events.evaluateEventBudget
import com.nexus.app.data.events.parseBrlInputToCents
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun EventBudgetSummaryCard(
    item: EventWithDetails,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val eventId = item.event.id

    LaunchedEffect(context) {
        NotyrEventBudgetStore.init(context)
    }

    val allBudgets by NotyrEventBudgetStore.budgets.collectAsStateWithLifecycle()
    val draft = allBudgets[eventId]
    var showBudgetDialog by remember { mutableStateOf(false) }

    val activeExpenses = remember(item.linkedTransactions) {
        item.linkedTransactions.filter {
            it.transaction.type == TransactionType.EXPENSE &&
                it.transaction.status != FinancialStatus.CANCELLED
        }
    }

    val summary = remember(
        draft?.plannedBudgetCents,
        item.estimatedTotalCostCents,
        item.paidTotalCostCents
    ) {
        evaluateEventBudget(
            plannedBudgetCents = draft?.plannedBudgetCents ?: 0L,
            estimatedSpentCents = item.estimatedTotalCostCents,
            paidSpentCents = item.paidTotalCostCents
        )
    }

    val progressColor = when {
        summary.isOverBudget -> palette.danger
        summary.isNearLimit -> palette.warning
        else -> palette.positive
    }

    NexusGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccountBalanceWallet,
                    contentDescription = null,
                    tint = palette.accentNeon,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Orçamento e Custos",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                onClick = { showBudgetDialog = true }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (summary.plannedBudgetCents > 0L) "Editar teto" else "Definir teto",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EventBudgetMetricCol(
                label = "TOTAL LANÇADO",
                value = DateTimeUtils.formatBrl(summary.estimatedSpentCents),
                valueColor = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            EventBudgetMetricCol(
                label = "PAGO",
                value = DateTimeUtils.formatBrl(summary.paidSpentCents),
                valueColor = palette.positive,
                modifier = Modifier.weight(1f)
            )
            EventBudgetMetricCol(
                label = "PENDENTE",
                value = DateTimeUtils.formatBrl(summary.pendingSpentCents),
                valueColor = if (summary.pendingSpentCents > 0L) palette.warning else palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        if (summary.plannedBudgetCents > 0L) {
            Spacer(modifier = Modifier.height(12.dp))
            val pct = ((summary.estimatedSpentCents.toFloat() / summary.plannedBudgetCents.toFloat()) * 100f)
                .toInt()
                .coerceAtLeast(0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Teto previsto: ${DateTimeUtils.formatBrl(summary.plannedBudgetCents)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = progressColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { summary.usageFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = progressColor,
                trackColor = palette.chartTrack
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (summary.isOverBudget) {
                    "Acima do teto em ${DateTimeUtils.formatBrl(abs(summary.remainingCents))}"
                } else {
                    "Folga disponível: ${DateTimeUtils.formatBrl(summary.remainingCents)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = progressColor
            )
        }

        if (!draft?.notes.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Rascunho: ${draft?.notes.orEmpty()}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        if (activeExpenses.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(8.dp))
            activeExpenses.take(4).forEach { txItem ->
                val tx = txItem.transaction
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tx.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${DateTimeUtils.formatBrl(tx.amountCents)} · ${tx.status.label}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (tx.status == FinancialStatus.SETTLED) palette.positive else palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            if (activeExpenses.size > 4) {
                Text(
                    text = "+${activeExpenses.size - 4} lançamento(s) — toque em Editar para ver todos.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }

    if (showBudgetDialog) {
        EventBudgetDraftDialog(
            existing = draft,
            onDismiss = { showBudgetDialog = false },
            onSave = { plannedCents, notes ->
                NotyrEventBudgetStore.setBudget(eventId, plannedCents, notes)
                showBudgetDialog = false
            },
            onClear = {
                NotyrEventBudgetStore.clearBudget(eventId)
                showBudgetDialog = false
            }
        )
    }
}

@Composable
private fun EventBudgetMetricCol(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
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

@Composable
private fun EventBudgetDraftDialog(
    existing: NotyrEventBudgetDraft?,
    onDismiss: () -> Unit,
    onSave: (plannedBudgetCents: Long, notes: String) -> Unit,
    onClear: () -> Unit
) {
    var budgetInput by remember(existing) {
        val initial = existing?.plannedBudgetCents?.takeIf { it > 0L }?.let { cents ->
            String.format(Locale.forLanguageTag("pt-BR"), "%.2f", cents / 100.0)
        }.orEmpty()
        mutableStateOf(initial)
    }
    var notesInput by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var budgetError by remember { mutableStateOf<String?>(null) }

    NexusDialog(
        title = "Orçamento do evento",
        subtitle = "Defina um teto previsto para acompanhar gastos e folga em tempo real.",
        onDismiss = onDismiss,
        confirmLabel = "Salvar",
        onConfirm = {
            if (budgetInput.isBlank()) {
                onSave(0L, notesInput)
            } else {
                val parsed = parseBrlInputToCents(budgetInput)
                if (parsed == null) {
                    budgetError = "Informe um valor válido (ex.: 450,00)."
                } else {
                    onSave(parsed, notesInput)
                }
            }
        }
    ) {
        NexusTextField(
            value = budgetInput,
            onValueChange = {
                budgetInput = it
                budgetError = null
            },
            label = "Teto previsto (R$)",
            placeholder = "Ex.: 500,00",
            errorText = budgetError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        NexusTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = "Rascunho de divisão / notas (opcional)",
            placeholder = "Ex.: Ingresso + transporte + alimentação",
            singleLine = false
        )
        if (existing != null && (existing.plannedBudgetCents > 0L || existing.notes.isNotBlank())) {
            NexusSecondaryButton(
                text = "Remover teto",
                leadingIcon = Icons.Outlined.DeleteOutline,
                onClick = onClear,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
