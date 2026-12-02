package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.ui.FinanceFilterState
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.theme.LocalNexusPalette

private enum class TransactionsSubView(val label: String) {
    LEDGER("Extrato"),
    RECURRING_AND_INSTALLMENTS("Fixos & Parcelas")
}

@Composable
internal fun TransactionsTabContent(
    transactions: List<TransactionWithDetails>,
    categories: List<CategoryEntity>,
    filter: FinanceFilterState,
    installmentPurchases: List<InstallmentPurchaseWithItems>,
    recurringRules: List<RecurringRuleEntity>,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onStatusFilterChange: (FinancialStatus?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onPaymentMethodFilterChange: (PaymentMethod?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    onToggleSettleTransaction: (String) -> Unit,
    onCreateTransaction: () -> Unit,
    onExportCsv: () -> Unit,
    onCreateInstallment: () -> Unit,
    onSettleRemainingInstallments: (String) -> Unit,
    onDeleteInstallmentPurchase: (String) -> Unit,
    onCreateRecurring: () -> Unit,
    onToggleRecurringActive: (RecurringRuleEntity) -> Unit,
    onDeleteRecurringRule: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var subView by rememberSaveable { mutableStateOf(TransactionsSubView.LEDGER) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val activeFilterCount = remember(filter) {
        var c = 0
        if (filter.typeFilter != null) c++
        if (filter.statusFilter != null) c++
        if (filter.selectedCategoryFilterId != null && filter.selectedCategoryFilterId != FinanceRules.OTHERS_CATEGORY_ID) c++
        if (filter.paymentMethodFilter != null) c++
        c
    }

    if (showFilterSheet) {
        FinanceFilterBottomSheet(
            filter = filter,
            categories = categories.filter { it.scope == CategoryScope.FINANCE || it.scope == CategoryScope.GENERAL },
            onTypeFilterChange = onTypeFilterChange,
            onStatusFilterChange = onStatusFilterChange,
            onCategoryFilterChange = onCategoryFilterChange,
            onPaymentMethodFilterChange = onPaymentMethodFilterChange,
            onClearFilters = onClearFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexusGlassSegmentedControl(
            options = TransactionsSubView.entries.toList(),
            selected = subView,
            labelOf = { it.label },
            onSelect = { subView = it },
            compact = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        when (subView) {
            TransactionsSubView.LEDGER -> {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isWide = maxWidth >= 680.dp

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "tx_compact_actions") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${transactions.size} ${if (transactions.size == 1) "lançamento" else "lançamentos"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NexusGlassPill(
                                        selected = activeFilterCount > 0,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                        onClick = { showFilterSheet = true }
                                    ) {
                                        Icon(
                                            Icons.Outlined.FilterList,
                                            contentDescription = "Filtros",
                                            modifier = Modifier.size(16.dp),
                                            tint = if (activeFilterCount > 0) palette.background else palette.textPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (activeFilterCount > 0) "Filtros ($activeFilterCount)" else "Filtros",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (activeFilterCount > 0) palette.background else palette.textPrimary
                                        )
                                    }
                                    NexusGlassPill(
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                        onClick = onExportCsv
                                    ) {
                                        Icon(
                                            Icons.Outlined.Download,
                                            contentDescription = "Exportar CSV",
                                            modifier = Modifier.size(16.dp),
                                            tint = palette.textPrimary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("CSV", color = palette.textPrimary, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        if (transactions.isEmpty()) {
                            item(key = "tx_empty") {
                                NexusEmptyState(
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    title = "Nenhum lançamento encontrado",
                                    subtitle = if (activeFilterCount > 0) {
                                        "Nenhum registro corresponde aos filtros selecionados."
                                    } else {
                                        "Registre receitas, despesas ou contas para acompanhar previstos e realizados."
                                    },
                                    actionLabel = if (activeFilterCount > 0) "Limpar filtros" else "Novo lançamento",
                                    onAction = if (activeFilterCount > 0) onClearFilters else onCreateTransaction
                                )
                            }
                        } else {
                            adaptiveTwoColumnFinanceItems(
                                itemsList = transactions,
                                isWide = isWide,
                                keyPrefix = "tx",
                                keyOf = { it.transaction.id }
                            ) { item ->
                                TransactionRowCard(
                                    item = item,
                                    onClick = { onOpenTransaction(item.transaction.id) },
                                    onToggleSettle = { onToggleSettleTransaction(item.transaction.id) }
                                )
                            }
                        }
                    }
                }
            }

            TransactionsSubView.RECURRING_AND_INSTALLMENTS -> {
                RecurringAndInstallmentsContent(
                    installmentPurchases = installmentPurchases,
                    recurringRules = recurringRules,
                    onCreateInstallment = onCreateInstallment,
                    onSettleRemainingInstallments = onSettleRemainingInstallments,
                    onDeleteInstallmentPurchase = onDeleteInstallmentPurchase,
                    onCreateRecurring = onCreateRecurring,
                    onToggleRecurringActive = onToggleRecurringActive,
                    onDeleteRecurringRule = onDeleteRecurringRule
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    item: TransactionWithDetails,
    onClick: () -> Unit,
    onToggleSettle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val tx = item.transaction
    val isSettled = tx.status == FinancialStatus.SETTLED
    val isIncome = tx.type == TransactionType.INCOME

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleSettle,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isSettled) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (isSettled) "Reabrir como pendente" else "Marcar realizado",
                    tint = when (tx.status) {
                        FinancialStatus.SETTLED -> palette.positive
                        FinancialStatus.OVERDUE -> palette.danger
                        else -> palette.textSecondary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add(tx.status.label)
                    add(tx.paymentMethod.label)
                    val dateRef = tx.dueAt ?: tx.occurredAt
                    add(DateTimeUtils.formatDate(dateRef))
                    item.category?.let { add(it.name) }
                    item.task?.let { add("Tarefa: ${it.title}") }
                    item.event?.let { add("Evento: ${it.name}") }
                    item.creditCard?.let { add(it.name) }
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (tx.status == FinancialStatus.OVERDUE) palette.danger else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = (if (isIncome) "+" else "-") + DateTimeUtils.formatBrl(tx.amountCents),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isIncome) palette.positive else palette.textPrimary
            )
        }
    }
}
