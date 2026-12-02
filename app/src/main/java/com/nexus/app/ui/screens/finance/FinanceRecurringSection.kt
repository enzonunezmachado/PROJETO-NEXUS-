package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun RecurringAndInstallmentsContent(
    installmentPurchases: List<InstallmentPurchaseWithItems>,
    recurringRules: List<RecurringRuleEntity>,
    onCreateInstallment: () -> Unit,
    onSettleRemainingInstallments: (String) -> Unit,
    onDeleteInstallmentPurchase: (String) -> Unit,
    onCreateRecurring: () -> Unit,
    onToggleRecurringActive: (RecurringRuleEntity) -> Unit,
    onDeleteRecurringRule: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var pendingDeleteInstallment by remember { mutableStateOf<InstallmentPurchaseWithItems?>(null) }
    var pendingDeleteRecurring by remember { mutableStateOf<RecurringRuleEntity?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "inst_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Compras Parceladas", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = onCreateInstallment
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Parcelamento", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            if (installmentPurchases.isEmpty()) {
                item(key = "inst_empty") {
                    NexusEmptyState(
                        icon = Icons.Outlined.CreditCard,
                        title = "Nenhum parcelamento cadastrado",
                        subtitle = "Gere parcelas mensais automaticamente no cartão ou em conta.",
                        actionLabel = "Criar parcelamento",
                        onAction = onCreateInstallment
                    )
                }
            } else {
                adaptiveTwoColumnFinanceItems(
                    itemsList = installmentPurchases,
                    isWide = isWide,
                    keyPrefix = "inst",
                    keyOf = { it.purchase.id }
                ) { item ->
                    val p = item.purchase
                    val progress = if (p.installmentsCount > 0) {
                        item.paidCount.toFloat() / p.installmentsCount.toFloat()
                    } else 0f

                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.description, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = "${item.paidCount}/${p.installmentsCount} pagas · Total ${DateTimeUtils.formatBrl(p.totalAmountCents)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (item.remainingCents > 0L) {
                                    NexusGlassPill(
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        onClick = { onSettleRemainingInstallments(p.id) }
                                    ) {
                                        Text("Quitar", style = MaterialTheme.typography.labelMedium, color = palette.positive)
                                    }
                                } else {
                                    Text("Quitado", style = MaterialTheme.typography.labelMedium, color = palette.positive)
                                }
                                IconButton(
                                    onClick = { pendingDeleteInstallment = item },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Excluir parcelamento",
                                        tint = palette.danger
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (item.remainingCents == 0L) palette.positive else palette.highlight,
                            trackColor = palette.border
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Pago: ${DateTimeUtils.formatBrl(item.paidCents)} · Restante: ${DateTimeUtils.formatBrl(item.remainingCents)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            item(key = "rec_header") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Contas e Receitas Recorrentes", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = onCreateRecurring
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Recorrência", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            if (recurringRules.isEmpty()) {
                item(key = "rec_empty") {
                    NexusEmptyState(
                        icon = Icons.Outlined.Repeat,
                        title = "Nenhuma recorrência ativa",
                        subtitle = "Configure assinaturas, aluguel ou salários com geração idempotente sem duplicação.",
                        actionLabel = "Criar recorrência",
                        onAction = onCreateRecurring
                    )
                }
            } else {
                adaptiveTwoColumnFinanceItems(
                    itemsList = recurringRules,
                    isWide = isWide,
                    keyPrefix = "rec",
                    keyOf = { it.id }
                ) { rule ->
                    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = "${rule.type.label} · ${DateTimeUtils.formatBrl(rule.amountCents)} · ${rule.frequency.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rule.type == TransactionType.INCOME) palette.positive else palette.textSecondary
                                )
                                Text(
                                    text = "Início: ${DateTimeUtils.formatDate(rule.startAt)} · ${rule.paymentMethod.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                NexusSwitch(
                                    checked = rule.isActive,
                                    onCheckedChange = { onToggleRecurringActive(rule) }
                                )
                                IconButton(
                                    onClick = { pendingDeleteRecurring = rule },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Excluir recorrência",
                                        tint = palette.danger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteInstallment?.let { item ->
        ConfirmDangerDialog(
            title = "Excluir parcelamento?",
            message = "Deseja excluir \"${item.purchase.description}\" e suas parcelas futuras vinculadas? Esta ação não pode ser desfeita.",
            confirmLabel = "Excluir parcelamento",
            onConfirm = {
                val targetId = item.purchase.id
                pendingDeleteInstallment = null
                onDeleteInstallmentPurchase(targetId)
            },
            onDismiss = { pendingDeleteInstallment = null }
        )
    }

    pendingDeleteRecurring?.let { rule ->
        ConfirmDangerDialog(
            title = "Excluir recorrência?",
            message = "Deseja excluir a regra recorrente \"${rule.title}\"? Lançamentos já liquidados serão mantidos.",
            confirmLabel = "Excluir recorrência",
            onConfirm = {
                val targetId = rule.id
                pendingDeleteRecurring = null
                onDeleteRecurringRule(targetId)
            },
            onDismiss = { pendingDeleteRecurring = null }
        )
    }
}
