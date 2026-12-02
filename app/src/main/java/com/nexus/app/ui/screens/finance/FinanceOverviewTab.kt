package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.CashflowSeriesMode
import com.nexus.app.domain.rules.CategorySpendScope
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import com.nexus.app.ui.components.AlertBannerCard
import com.nexus.app.ui.components.AlertSeverity
import com.nexus.app.ui.components.MonthYearSelectorBar
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.charts.BarGroupEntry
import com.nexus.app.ui.components.charts.DonutSlice
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
internal fun OverviewTabContent(
    dashboardData: MonthlyFinanceDashboardData,
    allTransactions: List<TransactionWithDetails>,
    cardsWithStatements: List<CardWithStatements>,
    selectedMonth: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    onEditDeclaredBalance: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    onToggleSettleTransaction: (String) -> Unit,
    onCreateTransaction: (TransactionType) -> Unit,
    onCreateBudget: () -> Unit,
    onEditBudget: (BudgetProgress) -> Unit,
    onCopyPreviousMonthBudgets: () -> Unit,
    onFilterCategoryInTransactions: (String?) -> Unit,
    onOpenOverdueTransactions: () -> Unit,
    onOpenCardsControl: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val today = DateTimeUtils.todayLocalDate()
    val currentMonth = YearMonth.from(today)
    val monthTitle = remember(selectedMonth) {
        val raw = selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", DateTimeUtils.LOCALE_PT_BR))
        raw.replaceFirstChar { it.uppercase() }
    }

    var spendScope by remember { mutableStateOf(CategorySpendScope.PAID_AND_PLANNED) }
    var selectedCategorySliceId by remember(selectedMonth, spendScope) { mutableStateOf<String?>(null) }
    var cashflowMode by remember { mutableStateOf(CashflowSeriesMode.REALIZED) }
    var selectedBarMonthIso by remember(selectedMonth) { mutableStateOf<String?>(selectedMonth.toString()) }

    val summary = dashboardData.monthlySummary
    val monthResultCents = dashboardData.monthResultCents
    val activeCategoryPoints = remember(dashboardData, spendScope) {
        when (spendScope) {
            CategorySpendScope.PAID_ONLY -> dashboardData.categorySpendPaidOnly
            CategorySpendScope.PAID_AND_PLANNED -> dashboardData.categorySpendPaidAndPlanned
        }
    }
    val categoryTotalCents = remember(activeCategoryPoints) {
        activeCategoryPoints.sumOf { it.totalCents }
    }
    val donutSlices = remember(activeCategoryPoints, categoryTotalCents, palette) {
        val safeTotal = categoryTotalCents.coerceAtLeast(1L).toFloat()
        activeCategoryPoints.mapIndexed { idx, pt ->
            val fallbackColor = palette.chartPalette[idx % palette.chartPalette.size]
            val parsedColor = parseHexColorOrDefault(pt.colorHex, fallbackColor)
            DonutSlice(
                id = pt.categoryId ?: "__UNCATEGORIZED__",
                label = pt.categoryName,
                valueCents = pt.totalCents,
                color = parsedColor,
                percentage = (pt.totalCents.toFloat() / safeTotal) * 100f
            )
        }
    }

    val topExplicitCategoryIds = remember(activeCategoryPoints) {
        activeCategoryPoints
            .mapNotNull { it.categoryId }
            .filter { it != FinanceRules.OTHERS_CATEGORY_ID }
            .toSet()
    }

    val filteredMonthCategoryTransactions = remember(
        allTransactions,
        selectedMonth,
        spendScope,
        selectedCategorySliceId,
        topExplicitCategoryIds
    ) {
        val sel = selectedCategorySliceId ?: return@remember emptyList()
        allTransactions.filter { item ->
            val tx = FinanceRules.effectiveTransactionStatus(item.transaction, today)
            if (tx.type != TransactionType.EXPENSE || tx.status == FinancialStatus.CANCELLED) return@filter false
            if (spendScope == CategorySpendScope.PAID_ONLY && tx.status != FinancialStatus.SETTLED) return@filter false
            val ym = YearMonth.from(DateTimeUtils.toLocalDate(tx.dueAt ?: tx.occurredAt))
            if (ym != selectedMonth) return@filter false
            when (sel) {
                FinanceRules.OTHERS_CATEGORY_ID -> tx.categoryId != null && tx.categoryId !in topExplicitCategoryIds
                "__UNCATEGORIZED__" -> tx.categoryId == null
                else -> tx.categoryId == sel
            }
        }
    }

    val cashflowEntries = remember(dashboardData, cashflowMode) {
        val list = when (cashflowMode) {
            CashflowSeriesMode.REALIZED -> dashboardData.sixMonthCashflowRealized
            CashflowSeriesMode.PLANNED -> dashboardData.sixMonthCashflowPlanned
        }
        list.map { pt ->
            BarGroupEntry(
                id = pt.yearMonthIso,
                label = pt.yearMonthLabel,
                primaryValueCents = pt.receivedIncomeCents,
                secondaryValueCents = pt.paidExpenseCents
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "fin_month_selector") {
                MonthYearSelectorBar(
                    currentMonth = selectedMonth,
                    onPreviousMonth = { onMonthChange(selectedMonth.minusMonths(1)) },
                    onNextMonth = { onMonthChange(selectedMonth.plusMonths(1)) },
                    onResetToCurrentMonth = if (selectedMonth != currentMonth) {
                        { onMonthChange(currentMonth) }
                    } else null
                )
            }

            if (isWide) {
                item(key = "fin_top_summary_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(0.46f)) {
                            OverviewBalanceCard(
                                declaredBalanceCents = dashboardData.declaredBalanceCents,
                                monthResultCents = monthResultCents,
                                onEditDeclaredBalance = onEditDeclaredBalance
                            )
                        }
                        Box(modifier = Modifier.weight(0.54f)) {
                            OverviewMonthTotalsRow(summary = summary)
                        }
                    }
                }
            } else {
                item(key = "fin_balance_and_result") {
                    OverviewBalanceCard(
                        declaredBalanceCents = dashboardData.declaredBalanceCents,
                        monthResultCents = monthResultCents,
                        onEditDeclaredBalance = onEditDeclaredBalance
                    )
                }
            }

            item(key = "fin_quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NexusGlassSurface(
                        onClick = { onCreateTransaction(TransactionType.INCOME) },
                        shape = RoundedCornerShape(18.dp),
                        elevated = true,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = palette.positive,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Receita",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.positive
                            )
                        }
                    }
                    NexusGlassSurface(
                        onClick = { onCreateTransaction(TransactionType.EXPENSE) },
                        shape = RoundedCornerShape(18.dp),
                        elevated = true,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Despesa",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            if (!isWide) {
                item(key = "fin_month_totals") {
                    OverviewMonthTotalsRow(summary = summary)
                }
            }

            if (summary.overdueExpenseCents > 0L) {
                item(key = "fin_overdue_alert") {
                    AlertBannerCard(
                        severity = AlertSeverity.DANGER,
                        title = "${summary.overdueCount} ${if (summary.overdueCount == 1) "conta vencida" else "contas vencidas"}",
                        subtitle = "Total em aberto (todas as datas): ${DateTimeUtils.formatBrl(summary.overdueExpenseCents)}",
                        onClick = onOpenOverdueTransactions
                    )
                }
            }

            if (cardsWithStatements.isNotEmpty()) {
                item(key = "fin_cards_summary") {
                    OverviewCardsSummaryCard(
                        cards = cardsWithStatements,
                        onOpenCardsControl = onOpenCardsControl
                    )
                }
            }

            if (isWide) {
                item(key = "fin_charts_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OverviewCategoryDonutCard(
                                spendScope = spendScope,
                                onSpendScopeChange = { spendScope = it },
                                donutSlices = donutSlices,
                                categoryTotalCents = categoryTotalCents,
                                selectedCategorySliceId = selectedCategorySliceId,
                                onSelectCategorySlice = { selectedCategorySliceId = it },
                                filteredMonthCategoryTransactions = filteredMonthCategoryTransactions,
                                onFilterCategoryInTransactions = onFilterCategoryInTransactions,
                                onOpenTransaction = onOpenTransaction,
                                onToggleSettleTransaction = onToggleSettleTransaction
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            OverviewSixMonthBarsCard(
                                cashflowMode = cashflowMode,
                                onCashflowModeChange = { cashflowMode = it },
                                cashflowEntries = cashflowEntries,
                                selectedBarMonthIso = selectedBarMonthIso,
                                onSelectBarEntry = { entry ->
                                    selectedBarMonthIso = entry.id
                                    runCatching { YearMonth.parse(entry.id) }.getOrNull()?.let { pickedYm ->
                                        if (pickedYm != selectedMonth) {
                                            onMonthChange(pickedYm)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                item(key = "fin_forecast_budgets_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OverviewForecast30DaysCard(
                                forecast = dashboardData.forecast30Days,
                                onOpenTransaction = onOpenTransaction,
                                onToggleSettleTransaction = onToggleSettleTransaction
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            OverviewBudgetsCard(
                                monthTitle = monthTitle,
                                budgetProgress = dashboardData.budgetProgress,
                                hasPreviousMonthBudgets = dashboardData.hasPreviousMonthBudgets,
                                onCreateBudget = onCreateBudget,
                                onEditBudget = onEditBudget,
                                onCopyPreviousMonthBudgets = onCopyPreviousMonthBudgets
                            )
                        }
                    }
                }
            } else {
                item(key = "fin_donut_categories") {
                    OverviewCategoryDonutCard(
                        spendScope = spendScope,
                        onSpendScopeChange = { spendScope = it },
                        donutSlices = donutSlices,
                        categoryTotalCents = categoryTotalCents,
                        selectedCategorySliceId = selectedCategorySliceId,
                        onSelectCategorySlice = { selectedCategorySliceId = it },
                        filteredMonthCategoryTransactions = filteredMonthCategoryTransactions,
                        onFilterCategoryInTransactions = onFilterCategoryInTransactions,
                        onOpenTransaction = onOpenTransaction,
                        onToggleSettleTransaction = onToggleSettleTransaction
                    )
                }

                item(key = "fin_bars_6months") {
                    OverviewSixMonthBarsCard(
                        cashflowMode = cashflowMode,
                        onCashflowModeChange = { cashflowMode = it },
                        cashflowEntries = cashflowEntries,
                        selectedBarMonthIso = selectedBarMonthIso,
                        onSelectBarEntry = { entry ->
                            selectedBarMonthIso = entry.id
                            runCatching { YearMonth.parse(entry.id) }.getOrNull()?.let { pickedYm ->
                                if (pickedYm != selectedMonth) {
                                    onMonthChange(pickedYm)
                                }
                            }
                        }
                    )
                }

                item(key = "fin_forecast_30d") {
                    OverviewForecast30DaysCard(
                        forecast = dashboardData.forecast30Days,
                        onOpenTransaction = onOpenTransaction,
                        onToggleSettleTransaction = onToggleSettleTransaction
                    )
                }

                item(key = "fin_budgets_overview") {
                    OverviewBudgetsCard(
                        monthTitle = monthTitle,
                        budgetProgress = dashboardData.budgetProgress,
                        hasPreviousMonthBudgets = dashboardData.hasPreviousMonthBudgets,
                        onCreateBudget = onCreateBudget,
                        onEditBudget = onEditBudget,
                        onCopyPreviousMonthBudgets = onCopyPreviousMonthBudgets
                    )
                }
            }
        }
    }
}
