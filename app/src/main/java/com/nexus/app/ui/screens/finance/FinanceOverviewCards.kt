package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.Forecast30DaysSummary
import com.nexus.app.domain.rules.MonthlyFinanceSummary
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.charts.ProgressBarRow
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun OverviewBalanceCard(
    declaredBalanceCents: Long,
    monthResultCents: Long,
    onEditDeclaredBalance: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onEditDeclaredBalance),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Saldo atual informado",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateTimeUtils.formatBrl(declaredBalanceCents),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (declaredBalanceCents >= 0L) palette.textPrimary else palette.danger
                )
            }
            IconButton(
                onClick = onEditDeclaredBalance,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Editar saldo informado", tint = palette.highlight)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Resultado do mês (realizado)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            Text(
                text = DateTimeUtils.formatBrl(monthResultCents),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (monthResultCents >= 0L) palette.positive else palette.danger
            )
        }
    }
}

@Composable
internal fun OverviewMonthTotalsRow(summary: MonthlyFinanceSummary) {
    val palette = LocalNexusPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FinanceMetricCard(
            title = "Receitas realizadas",
            amountCents = summary.receivedIncomeCents,
            accent = palette.positive,
            subtitle = "Previstas no mês: ${DateTimeUtils.formatBrl(summary.plannedIncomeCents)}",
            modifier = Modifier.weight(1f)
        )
        FinanceMetricCard(
            title = "Despesas pagas",
            amountCents = summary.paidExpenseCents,
            accent = palette.textPrimary,
            subtitle = "Pendentes no mês: ${DateTimeUtils.formatBrl(summary.pendingExpenseCents)}",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun OverviewCardsSummaryCard(
    cards: List<CardWithStatements>,
    onOpenCardsControl: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val openTotalCents = remember(cards) { cards.sumOf { it.currentOpenTotalCents } }
    val pendingStatementsCount = remember(cards) {
        cards.sumOf { cw -> cw.statements.count { it.statement.status != StatementStatus.PAID } }
    }
    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        onClick = onOpenCardsControl
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreditCard,
                    contentDescription = null,
                    tint = palette.warning,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Cartões em aberto (${cards.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$pendingStatementsCount fatura(s) em aberto ou fechada(s) · Ver em Controle",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = DateTimeUtils.formatBrl(openTotalCents),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.warning
            )
        }
    }
}

@Composable
internal fun OverviewForecast30DaysCard(
    forecast: Forecast30DaysSummary,
    onOpenTransaction: (String) -> Unit,
    onToggleSettleTransaction: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Previsão próximos 30 dias",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Previsto",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.info
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Receitas previstas", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Text(
                    text = DateTimeUtils.formatBrl(forecast.plannedIncomeCents),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.positive
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("A vencer (não pago)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Text(
                    text = DateTimeUtils.formatBrl(forecast.upcomingExpensesCents),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.warning
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(8.dp))
        if (forecast.topUpcomingExpenses.isEmpty()) {
            Text(
                text = "Nenhuma conta a vencer nos próximos 30 dias.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                forecast.topUpcomingExpenses.forEach { txItem ->
                    CompactOverviewTransactionRow(
                        item = txItem,
                        onClick = { onOpenTransaction(txItem.transaction.id) },
                        onToggleSettle = { onToggleSettleTransaction(txItem.transaction.id) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun OverviewBudgetsCard(
    monthTitle: String,
    budgetProgress: List<BudgetProgress>,
    hasPreviousMonthBudgets: Boolean,
    onCreateBudget: () -> Unit,
    onEditBudget: (BudgetProgress) -> Unit,
    onCopyPreviousMonthBudgets: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Orçamentos do mês",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                onClick = onCreateBudget
            ) {
                Text(
                    text = "Definir",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.highlight
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Soma despesas pagas + previstas do mês · Toque no orçamento para editar",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (budgetProgress.isEmpty()) {
            Text(
                text = "Nenhum orçamento definido para $monthTitle.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (hasPreviousMonthBudgets) {
                Spacer(modifier = Modifier.height(10.dp))
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onCopyPreviousMonthBudgets
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = palette.info,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Copiar orçamentos do mês anterior",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.info
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                budgetProgress.forEach { bp ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onEditBudget(bp) }
                            .padding(vertical = 2.dp)
                    ) {
                        ProgressBarRow(
                            label = bp.category.name,
                            currentCents = bp.spentCents,
                            targetCents = bp.budget.limitCents,
                            usedPercent = bp.usedPercent,
                            exceededCents = bp.exceededCents
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompactOverviewTransactionRow(
    item: TransactionWithDetails,
    onClick: () -> Unit,
    onToggleSettle: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val tx = item.transaction
    val isSettled = tx.status == FinancialStatus.SETTLED
    val isIncome = tx.type == TransactionType.INCOME
    val refEpoch = tx.dueAt ?: tx.occurredAt

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleSettle,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (isSettled) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (isSettled) "Reabrir" else "Liquidar",
                tint = when (tx.status) {
                    FinancialStatus.SETTLED -> palette.positive
                    FinancialStatus.OVERDUE -> palette.danger
                    else -> palette.textSecondary
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildList {
                    add(DateTimeUtils.formatDate(refEpoch))
                    add(tx.status.label)
                    item.category?.let { add(it.name) }
                }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = if (tx.status == FinancialStatus.OVERDUE) palette.danger else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = (if (isIncome) "+" else "-") + DateTimeUtils.formatBrl(tx.amountCents),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (isIncome) palette.positive else palette.textPrimary
        )
    }
}

@Composable
private fun FinanceMetricCard(
    title: String,
    amountCents: Long,
    accent: Color,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = modifier, elevated = true) {
        Text(text = title, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = DateTimeUtils.formatBrl(amountCents),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
