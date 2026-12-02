package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette

internal fun LazyListScope.creditCardsSectionItems(
    cards: List<CardWithStatements>,
    isWide: Boolean,
    onCreateCard: () -> Unit,
    onEditCard: (CreditCardEntity) -> Unit,
    onCloseStatement: (String) -> Unit,
    onPayStatement: (String) -> Unit,
    onOpenTransaction: (String) -> Unit
) {
    item(key = "ctrl_cards_header") {
        val palette = LocalNexusPalette.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Cartões e Faturas", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                onClick = onCreateCard
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Novo cartão", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
        }
    }

    if (cards.isEmpty()) {
        item(key = "ctrl_cards_compact_empty") {
            val palette = LocalNexusPalette.current
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreditCard,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Nenhum cartão cadastrado",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Opcional: controle faturas por fechamento e limite disponível.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = onCreateCard
                    ) {
                        Text("Adicionar", style = MaterialTheme.typography.labelMedium, color = palette.highlight)
                    }
                }
            }
        }
    } else {
        adaptiveTwoColumnFinanceItems(
            itemsList = cards,
            isWide = isWide,
            keyPrefix = "card",
            keyOf = { it.card.id }
        ) { cw ->
            CreditCardExpandableCard(
                cw = cw,
                onEditCard = onEditCard,
                onCloseStatement = onCloseStatement,
                onPayStatement = onPayStatement,
                onOpenTransaction = onOpenTransaction
            )
        }
    }
}

@Composable
private fun CreditCardExpandableCard(
    cw: CardWithStatements,
    onEditCard: (CreditCardEntity) -> Unit,
    onCloseStatement: (String) -> Unit,
    onPayStatement: (String) -> Unit,
    onOpenTransaction: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val card = cw.card
    var isExpanded by remember(card.id) {
        mutableStateOf(cw.statements.any { it.statement.status != StatementStatus.PAID })
    }
    var showAllStatements by remember(card.id) { mutableStateOf(false) }

    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        onClick = { isExpanded = !isExpanded }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(card.name, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text(
                    text = buildList {
                        if (card.institution.isNotBlank()) add(card.institution)
                        add("Fecha dia ${card.closingDay}")
                        add("Vence dia ${card.dueDay}")
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = DateTimeUtils.formatBrl(cw.currentOpenTotalCents),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.warning
                )
                IconButton(
                    onClick = { onEditCard(card) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar cartão",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (isExpanded) "Recolher faturas" else "Ver faturas",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        val limitBreakdown = FinanceRules.resolveCreditCardLimitBreakdown(
            totalLimitCents = card.totalLimitCents,
            computedRemainingLimitCents = cw.computedRemainingLimitCents,
            declaredAvailableLimitCents = card.availableLimitCents
        )
        if (limitBreakdown.totalLimitCents > 0L || limitBreakdown.declaredAvailableCents != null) {
            Spacer(modifier = Modifier.height(6.dp))
            if (limitBreakdown.totalLimitCents > 0L) {
                Text(
                    text = "Limite total: ${DateTimeUtils.formatBrl(limitBreakdown.totalLimitCents)} · Disponível (calculado): ${DateTimeUtils.formatBrl(limitBreakdown.computedAvailableCents)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
            limitBreakdown.declaredAvailableCents?.let { declaredCents ->
                Text(
                    text = "Disponível (informado): ${DateTimeUtils.formatBrl(declaredCents)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.info
                )
            }
        }

        if (isExpanded && cw.statements.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(8.dp))
            val visibleStatements = if (showAllStatements) cw.statements else cw.statements.take(4)
            visibleStatements.forEach { sw ->
                val st = sw.statement
                var expandAllItems by remember(st.id) { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fatura ${st.yearMonth} · ${st.status.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (st.status == StatementStatus.PAID) palette.positive else palette.textPrimary
                        )
                        Text(
                            text = "Vence ${DateTimeUtils.formatDate(st.dueAt)} · ${sw.transactions.size} item(ns) · ${DateTimeUtils.formatBrl(sw.totalCents)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (st.status == StatementStatus.OPEN) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = { onCloseStatement(st.id) }
                            ) {
                                Text("Fechar", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            }
                        }
                        if (st.status != StatementStatus.PAID) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = { onPayStatement(st.id) }
                            ) {
                                Text("Pagar", style = MaterialTheme.typography.labelMedium, color = palette.positive)
                            }
                        }
                    }
                }

                if (sw.transactions.isNotEmpty()) {
                    val displayedItems = when {
                        expandAllItems -> sw.transactions
                        st.status == StatementStatus.PAID -> emptyList()
                        else -> sw.transactions.take(3)
                    }
                    displayedItems.forEach { txItem ->
                        TextButton(
                            onClick = { onOpenTransaction(txItem.transaction.id) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• ${txItem.transaction.description}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = DateTimeUtils.formatBrl(txItem.transaction.amountCents),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }

                    val canToggleItems = if (st.status == StatementStatus.PAID) {
                        sw.transactions.isNotEmpty()
                    } else {
                        sw.transactions.size > 3
                    }
                    if (canToggleItems) {
                        TextButton(
                            onClick = { expandAllItems = !expandAllItems },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (expandAllItems) {
                                    "Recolher itens"
                                } else {
                                    "Ver todos os ${sw.transactions.size} itens"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.info
                            )
                        }
                    }
                }
            }

            if (cw.statements.size > 4) {
                TextButton(
                    onClick = { showAllStatements = !showAllStatements },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (showAllStatements) "Mostrar menos faturas" else "Ver todas as ${cw.statements.size} faturas",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.highlight
                    )
                }
            }
        } else if (isExpanded && cw.statements.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Nenhuma fatura lançada ainda neste cartão.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}
