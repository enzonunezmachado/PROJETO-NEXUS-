package com.nexus.app.ui.screens.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.ui.AgendaFilterState
import com.nexus.app.ui.components.NexusFilterBottomSheet
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AgendaFilterBottomSheet(
    filter: AgendaFilterState,
    categories: List<CategoryEntity>,
    onKindFilterChange: (AgendaOccurrenceKind?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onShowPaidChange: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val contextualCategories = remember(categories, filter.kindFilter) {
        AgendaEngine.contextualCategoriesForKind(categories, filter.kindFilter)
    }

    NexusFilterBottomSheet(
        title = "Filtrar Agenda",
        onClearFilters = onClearFilters,
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Tipo de registro",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allSelected = filter.kindFilter == null
                NexusGlassPill(
                    selected = allSelected,
                    onClick = { onKindFilterChange(null) }
                ) {
                    Text(
                        text = "Tudo",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (allSelected) palette.background else palette.textPrimary
                    )
                }
                AgendaOccurrenceKind.entries.forEach { kind ->
                    val isSelected = filter.kindFilter == kind
                    NexusGlassPill(
                        selected = isSelected,
                        onClick = {
                            onKindFilterChange(if (isSelected) null else kind)
                        }
                    ) {
                        Text(
                            text = kind.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) palette.background else palette.textPrimary
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Categoria",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            if (contextualCategories.isEmpty()) {
                val emptyText = if (filter.kindFilter != null) {
                    "Nenhuma categoria específica disponível para ${filter.kindFilter.label}."
                } else {
                    "Nenhuma categoria cadastrada."
                }
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allCats = filter.categoryFilterId == null
                    NexusGlassPill(
                        selected = allCats,
                        onClick = { onCategoryFilterChange(null) }
                    ) {
                        Text(
                            text = "Todas",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (allCats) palette.background else palette.textPrimary
                        )
                    }
                    contextualCategories.forEach { cat ->
                        val isSelected = filter.categoryFilterId == cat.id
                        val dotColor = parseHexColorOrDefault(cat.colorHex, palette.textSecondary)
                        NexusGlassPill(
                            selected = isSelected,
                            onClick = {
                                onCategoryFilterChange(if (isSelected) null else cat.id)
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) palette.background else dotColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) palette.background else palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        if (filter.kindFilter == null || filter.kindFilter == AgendaOccurrenceKind.FINANCE) {
            HorizontalDivider(color = palette.border)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mostrar já pagos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Exibe contas e faturas já liquidadas neste período.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                NexusSwitch(
                    checked = filter.showPaid,
                    onCheckedChange = onShowPaidChange
                )
            }
        }
    }
}
