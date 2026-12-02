package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.ui.FinanceFilterState
import com.nexus.app.ui.components.NexusFilterBottomSheet
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinanceFilterBottomSheet(
    filter: FinanceFilterState,
    categories: List<CategoryEntity>,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onStatusFilterChange: (FinancialStatus?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onPaymentMethodFilterChange: (PaymentMethod?) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNexusPalette.current

    NexusFilterBottomSheet(
        title = "Filtrar lançamentos",
        onClearFilters = onClearFilters,
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tipo", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val allTypes = filter.typeFilter == null
                NexusGlassPill(selected = allTypes, onClick = { onTypeFilterChange(null) }) {
                    Text("Todos", style = MaterialTheme.typography.labelMedium, color = if (allTypes) palette.background else palette.textPrimary)
                }
                TransactionType.entries.forEach { t ->
                    val isSel = filter.typeFilter == t
                    NexusGlassPill(selected = isSel, onClick = { onTypeFilterChange(if (isSel) null else t) }) {
                        Text(t.label, style = MaterialTheme.typography.labelMedium, color = if (isSel) palette.background else palette.textPrimary)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Situação", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val allStatus = filter.statusFilter == null
                NexusGlassPill(selected = allStatus, onClick = { onStatusFilterChange(null) }) {
                    Text("Todas", style = MaterialTheme.typography.labelMedium, color = if (allStatus) palette.background else palette.textPrimary)
                }
                FinancialStatus.entries.forEach { st ->
                    val isSel = filter.statusFilter == st
                    NexusGlassPill(selected = isSel, onClick = { onStatusFilterChange(if (isSel) null else st) }) {
                        Text(st.label, style = MaterialTheme.typography.labelMedium, color = if (isSel) palette.background else palette.textPrimary)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Forma de pagamento", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val allPm = filter.paymentMethodFilter == null
                NexusGlassPill(selected = allPm, onClick = { onPaymentMethodFilterChange(null) }) {
                    Text("Todas", style = MaterialTheme.typography.labelMedium, color = if (allPm) palette.background else palette.textPrimary)
                }
                PaymentMethod.entries.forEach { pm ->
                    val isSel = filter.paymentMethodFilter == pm
                    NexusGlassPill(selected = isSel, onClick = { onPaymentMethodFilterChange(if (isSel) null else pm) }) {
                        Text(pm.label, style = MaterialTheme.typography.labelMedium, color = if (isSel) palette.background else palette.textPrimary)
                    }
                }
            }
        }

        if (categories.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Categoria", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val allCat = filter.selectedCategoryFilterId == null
                    NexusGlassPill(selected = allCat, onClick = { onCategoryFilterChange(null) }) {
                        Text("Todas", style = MaterialTheme.typography.labelMedium, color = if (allCat) palette.background else palette.textPrimary)
                    }
                    categories.forEach { cat ->
                        val isSel = filter.selectedCategoryFilterId == cat.id
                        NexusGlassPill(selected = isSel, onClick = { onCategoryFilterChange(if (isSel) null else cat.id) }) {
                            Text(cat.name, style = MaterialTheme.typography.labelMedium, color = if (isSel) palette.background else palette.textPrimary)
                        }
                    }
                }
            }
        }
    }
}
