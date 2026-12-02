package com.nexus.app.ui.screens.finance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import com.nexus.app.ui.FinanceFilterState
import com.nexus.app.ui.FinanceTabMode
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.theme.LocalNexusPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

@Composable
fun FinanceScreen(
    dashboardData: MonthlyFinanceDashboardData,
    onAutoRefreshMarketQuotes: () -> Unit,
    allTransactions: List<TransactionWithDetails>,
    transactions: List<TransactionWithDetails>,
    categories: List<CategoryEntity>,
    filter: FinanceFilterState,
    cardsWithStatements: List<CardWithStatements>,
    installmentPurchases: List<InstallmentPurchaseWithItems>,
    recurringRules: List<RecurringRuleEntity>,
    financialGoals: List<FinancialGoalEntity>,
    loans: List<LoanEntity>,
    onTabChange: (FinanceTabMode) -> Unit,
    onMonthChange: (YearMonth) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onStatusFilterChange: (FinancialStatus?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onPaymentMethodFilterChange: (PaymentMethod?) -> Unit,
    onClearFilters: () -> Unit,
    onEditDeclaredBalance: () -> Unit,
    onCreateTransaction: (TransactionType) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onToggleSettleTransaction: (String) -> Unit,
    onCreateCard: () -> Unit,
    onEditCard: (CreditCardEntity) -> Unit,
    onCloseStatement: (String) -> Unit,
    onPayStatement: (String) -> Unit,
    onCreateInstallment: () -> Unit,
    onSettleRemainingInstallments: (String) -> Unit,
    onDeleteInstallmentPurchase: (String) -> Unit,
    onCreateRecurring: () -> Unit,
    onToggleRecurringActive: (RecurringRuleEntity) -> Unit,
    onDeleteRecurringRule: (String) -> Unit,
    onCreateBudget: () -> Unit,
    onEditBudget: (BudgetProgress) -> Unit,
    onCopyPreviousMonthBudgets: () -> Unit,
    onDeleteBudget: (String) -> Unit,
    onCreateGoal: () -> Unit,
    onEditGoal: (FinancialGoalEntity) -> Unit,
    onUpdateGoalAmount: (FinancialGoalEntity, Long) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onCreateLoan: () -> Unit,
    onEditLoan: (LoanEntity) -> Unit,
    onPayLoanInstallment: (LoanEntity) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onGenerateCsv: suspend () -> Result<String>,
    onCsvExported: () -> Unit,
    onLogError: (String, Throwable) -> Unit,
    showHeader: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        onAutoRefreshMarketQuotes()
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val csvResult = onGenerateCsv()
            csvResult.onSuccess { csv ->
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível abrir o destino selecionado.")
                    }
                }.onSuccess {
                    onCsvExported()
                }.onFailure { err ->
                    onLogError("Financeiro (Exportação CSV)", err)
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Financeiro",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    onClick = { onCreateTransaction(TransactionType.EXPENSE) }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lançamento", color = palette.textPrimary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FinanceTabMode.entries, key = { it.name }) { tab ->
                val isSelected = filter.tabMode == tab
                NexusGlassPill(
                    selected = isSelected,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    onClick = { onTabChange(tab) }
                ) {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) palette.background else palette.textPrimary
                    )
                }
            }
        }

        when (filter.tabMode) {
            FinanceTabMode.OVERVIEW -> OverviewTabContent(
                dashboardData = dashboardData,
                allTransactions = allTransactions,
                cardsWithStatements = cardsWithStatements,
                selectedMonth = filter.selectedMonth,
                onMonthChange = onMonthChange,
                onEditDeclaredBalance = onEditDeclaredBalance,
                onOpenTransaction = onOpenTransaction,
                onToggleSettleTransaction = onToggleSettleTransaction,
                onCreateTransaction = onCreateTransaction,
                onCreateBudget = onCreateBudget,
                onEditBudget = onEditBudget,
                onCopyPreviousMonthBudgets = onCopyPreviousMonthBudgets,
                onFilterCategoryInTransactions = { catId ->
                    onCategoryFilterChange(catId)
                    onTypeFilterChange(TransactionType.EXPENSE)
                    onTabChange(FinanceTabMode.TRANSACTIONS)
                },
                onOpenOverdueTransactions = {
                    onStatusFilterChange(FinancialStatus.OVERDUE)
                    onTabChange(FinanceTabMode.TRANSACTIONS)
                },
                onOpenCardsControl = { onTabChange(FinanceTabMode.CONTROL) }
            )

            FinanceTabMode.TRANSACTIONS -> TransactionsTabContent(
                transactions = transactions,
                categories = categories,
                filter = filter,
                installmentPurchases = installmentPurchases,
                recurringRules = recurringRules,
                onTypeFilterChange = onTypeFilterChange,
                onStatusFilterChange = onStatusFilterChange,
                onCategoryFilterChange = onCategoryFilterChange,
                onPaymentMethodFilterChange = onPaymentMethodFilterChange,
                onClearFilters = onClearFilters,
                onOpenTransaction = onOpenTransaction,
                onToggleSettleTransaction = onToggleSettleTransaction,
                onCreateTransaction = { onCreateTransaction(TransactionType.EXPENSE) },
                onExportCsv = {
                    val stamp = DateTimeUtils.formatDate(DateTimeUtils.nowEpochMillis()).replace("/", "-")
                    csvLauncher.launch("nexus-financeiro-$stamp.csv")
                },
                onCreateInstallment = onCreateInstallment,
                onSettleRemainingInstallments = onSettleRemainingInstallments,
                onDeleteInstallmentPurchase = onDeleteInstallmentPurchase,
                onCreateRecurring = onCreateRecurring,
                onToggleRecurringActive = onToggleRecurringActive,
                onDeleteRecurringRule = onDeleteRecurringRule
            )

            FinanceTabMode.CONTROL -> FinanceControlTabContent(
                selectedMonth = filter.selectedMonth,
                budgets = dashboardData.budgetProgress,
                hasPreviousMonthBudgets = dashboardData.hasPreviousMonthBudgets,
                cards = cardsWithStatements,
                goals = financialGoals,
                loans = loans,
                onCreateBudget = onCreateBudget,
                onEditBudget = onEditBudget,
                onCopyPreviousMonthBudgets = onCopyPreviousMonthBudgets,
                onDeleteBudget = onDeleteBudget,
                onCreateCard = onCreateCard,
                onEditCard = onEditCard,
                onCloseStatement = onCloseStatement,
                onPayStatement = onPayStatement,
                onOpenTransaction = onOpenTransaction,
                onCreateGoal = onCreateGoal,
                onEditGoal = onEditGoal,
                onUpdateGoalAmount = onUpdateGoalAmount,
                onDeleteGoal = onDeleteGoal,
                onCreateLoan = onCreateLoan,
                onEditLoan = onEditLoan,
                onPayLoanInstallment = onPayLoanInstallment,
                onDeleteLoan = onDeleteLoan
            )
        }
    }
}

internal fun <T> LazyListScope.adaptiveTwoColumnFinanceItems(
    itemsList: List<T>,
    isWide: Boolean,
    keyPrefix: String,
    keyOf: (T) -> Any,
    itemContent: @Composable (T) -> Unit
) {
    if (!isWide) {
        items(itemsList.size, key = { idx -> "${keyPrefix}_${keyOf(itemsList[idx])}" }) { idx ->
            itemContent(itemsList[idx])
        }
    } else {
        val pairs = itemsList.chunked(2)
        items(
            count = pairs.size,
            key = { idx -> "${keyPrefix}_row_${keyOf(pairs[idx].first())}" }
        ) { idx ->
            val pair = pairs[idx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    itemContent(pair[0])
                }
                if (pair.size > 1) {
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(pair[1])
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun <T> SegmentedTogglePill(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    NexusGlassSegmentedControl(
        options = options,
        selected = selected,
        labelOf = labelOf,
        onSelect = onSelect,
        compact = true
    )
}
