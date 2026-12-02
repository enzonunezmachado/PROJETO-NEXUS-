package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.CashflowSeriesMode
import com.nexus.app.domain.rules.CategorySpendScope
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.charts.BarGroupChart
import com.nexus.app.ui.components.charts.BarGroupEntry
import com.nexus.app.ui.components.charts.DonutChart
import com.nexus.app.ui.components.charts.DonutSlice
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun OverviewCategoryDonutCard(
    spendScope: CategorySpendScope,
    onSpendScopeChange: (CategorySpendScope) -> Unit,
    donutSlices: List<DonutSlice>,
    categoryTotalCents: Long,
    selectedCategorySliceId: String?,
    onSelectCategorySlice: (String?) -> Unit,
    filteredMonthCategoryTransactions: List<TransactionWithDetails>,
    onFilterCategoryInTransactions: (String?) -> Unit,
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
                text = "Despesas por categoria",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            SegmentedTogglePill(
                options = CategorySpendScope.entries.toList(),
                selected = spendScope,
                labelOf = { it.label },
                onSelect = onSpendScopeChange
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        DonutChart(
            slices = donutSlices,
            totalCents = categoryTotalCents,
            centerLabel = if (spendScope == CategorySpendScope.PAID_ONLY) "Pagas" else "Total do mês",
            selectedSliceId = selectedCategorySliceId,
            onSliceClick = onSelectCategorySlice,
            emptyMessage = "Sem despesas registradas para este mês."
        )

        if (selectedCategorySliceId != null) {
            val selLabel = donutSlices.firstOrNull { it.id == selectedCategorySliceId }?.label ?: "Categoria"
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lançamentos em $selLabel (${filteredMonthCategoryTransactions.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { onSelectCategorySlice(null) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Limpar", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                    if (selectedCategorySliceId != FinanceRules.OTHERS_CATEGORY_ID &&
                        selectedCategorySliceId != "__UNCATEGORIZED__"
                    ) {
                        TextButton(
                            onClick = { onFilterCategoryInTransactions(selectedCategorySliceId) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Ver todos", style = MaterialTheme.typography.labelMedium, color = palette.highlight)
                        }
                    }
                }
            }
            if (filteredMonthCategoryTransactions.isEmpty()) {
                Text(
                    text = "Nenhum lançamento encontrado para esta seleção.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredMonthCategoryTransactions.take(6).forEach { txItem ->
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
}

@Composable
internal fun OverviewSixMonthBarsCard(
    cashflowMode: CashflowSeriesMode,
    onCashflowModeChange: (CashflowSeriesMode) -> Unit,
    cashflowEntries: List<BarGroupEntry>,
    selectedBarMonthIso: String?,
    onSelectBarEntry: (BarGroupEntry) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Comparativo 6 meses",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            SegmentedTogglePill(
                options = CashflowSeriesMode.entries.toList(),
                selected = cashflowMode,
                labelOf = { it.label },
                onSelect = onCashflowModeChange
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (cashflowMode == CashflowSeriesMode.REALIZED) {
                "Valores efetivamente recebidos e pagos"
            } else {
                "Valores previstos/pendentes ainda não liquidados"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        BarGroupChart(
            entries = cashflowEntries,
            primaryLabel = if (cashflowMode == CashflowSeriesMode.REALIZED) "Receitas pagas" else "Receitas previstas",
            secondaryLabel = if (cashflowMode == CashflowSeriesMode.REALIZED) "Despesas pagas" else "Despesas previstas",
            selectedEntryId = selectedBarMonthIso,
            onSelectEntry = onSelectBarEntry,
            emptyMessage = "Sem lançamentos ${cashflowMode.label.lowercase()} nos últimos 6 meses."
        )
    }
}
