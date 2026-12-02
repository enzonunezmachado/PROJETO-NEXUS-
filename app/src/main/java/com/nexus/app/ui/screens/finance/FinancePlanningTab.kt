package com.nexus.app.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Savings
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.app.core.BrlAmountValidationResult
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.charts.ProgressBarRow
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
internal fun FinanceControlTabContent(
    selectedMonth: YearMonth,
    budgets: List<BudgetProgress>,
    hasPreviousMonthBudgets: Boolean,
    cards: List<CardWithStatements>,
    goals: List<FinancialGoalEntity>,
    loans: List<LoanEntity>,
    onCreateBudget: () -> Unit,
    onEditBudget: (BudgetProgress) -> Unit,
    onCopyPreviousMonthBudgets: () -> Unit,
    onDeleteBudget: (String) -> Unit,
    onCreateCard: () -> Unit,
    onEditCard: (CreditCardEntity) -> Unit,
    onCloseStatement: (String) -> Unit,
    onPayStatement: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onCreateGoal: () -> Unit,
    onEditGoal: (FinancialGoalEntity) -> Unit,
    onUpdateGoalAmount: (FinancialGoalEntity, Long) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onCreateLoan: () -> Unit,
    onEditLoan: (LoanEntity) -> Unit,
    onPayLoanInstallment: (LoanEntity) -> Unit,
    onDeleteLoan: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    var goalAmountDialogTarget by remember { mutableStateOf<FinancialGoalEntity?>(null) }
    var pendingDeleteBudget by remember { mutableStateOf<BudgetProgress?>(null) }
    var pendingDeleteGoal by remember { mutableStateOf<FinancialGoalEntity?>(null) }
    var pendingDeleteLoan by remember { mutableStateOf<LoanEntity?>(null) }
    val monthLabel = remember(selectedMonth) {
        selectedMonth.format(DateTimeFormatter.ofPattern("MM/yyyy", DateTimeUtils.LOCALE_PT_BR))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            creditCardsSectionItems(
                cards = cards,
                isWide = isWide,
                onCreateCard = onCreateCard,
                onEditCard = onEditCard,
                onCloseStatement = onCloseStatement,
                onPayStatement = onPayStatement,
                onOpenTransaction = onOpenTransaction
            )

            item(key = "ctrl_budgets_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Orçamentos ($monthLabel)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            onClick = onCreateBudget
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Definir", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                        }
                    }
                    Text(
                        text = "Considera todas as despesas do mês (pagas + previstas), exceto canceladas. Toque em um item para editar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            if (budgets.isEmpty()) {
                item(key = "ctrl_budgets_empty") {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Nenhum limite mensal definido por categoria em $monthLabel.",
                            style = MaterialTheme.typography.bodyMedium,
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
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Copiar orçamentos do mês anterior",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.info
                                )
                            }
                        }
                    }
                }
            } else {
                adaptiveTwoColumnFinanceItems(
                    itemsList = budgets,
                    isWide = isWide,
                    keyPrefix = "bud",
                    keyOf = { it.budget.id }
                ) { bp ->
                    NexusCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true,
                        onClick = { onEditBudget(bp) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                ProgressBarRow(
                                    label = bp.category.name,
                                    currentCents = bp.spentCents,
                                    targetCents = bp.budget.limitCents,
                                    usedPercent = bp.usedPercent,
                                    exceededCents = bp.exceededCents
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteBudget = bp },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover orçamento", tint = palette.danger)
                            }
                        }
                    }
                }
            }

            item(key = "ctrl_goals_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Metas Financeiras", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = onCreateGoal
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nova meta", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            if (goals.isEmpty()) {
                item(key = "ctrl_goals_empty") {
                    NexusEmptyState(
                        icon = Icons.Outlined.Savings,
                        title = "Nenhuma meta financeira",
                        subtitle = "Defina reservas de emergência, viagens ou aquisições e acompanhe o progresso.",
                        actionLabel = "Criar meta",
                        onAction = onCreateGoal
                    )
                }
            } else {
                adaptiveTwoColumnFinanceItems(
                    itemsList = goals,
                    isWide = isWide,
                    keyPrefix = "fgoal",
                    keyOf = { it.id }
                ) { goal ->
                    val fraction = if (goal.targetAmountCents > 0L) {
                        (goal.currentAmountCents.toFloat() / goal.targetAmountCents.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val pct = (fraction * 100f).toInt()
                    NexusCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true,
                        onClick = { onEditGoal(goal) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = "${DateTimeUtils.formatBrl(goal.currentAmountCents)} de ${DateTimeUtils.formatBrl(goal.targetAmountCents)} ($pct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (pct >= 100) palette.positive else palette.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                NexusGlassPill(
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    onClick = { goalAmountDialogTarget = goal }
                                ) {
                                    Text("Atualizar", style = MaterialTheme.typography.labelMedium, color = palette.info)
                                }
                                IconButton(
                                    onClick = { pendingDeleteGoal = goal },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = palette.danger)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (pct >= 100) palette.positive else palette.highlight,
                            trackColor = palette.border
                        )
                    }
                }
            }

            item(key = "ctrl_loans_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Empréstimos e Dívidas", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = onCreateLoan
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Novo empréstimo", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            if (loans.isEmpty()) {
                item(key = "ctrl_loans_empty") {
                    NexusCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Nenhum empréstimo ou financiamento cadastrado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                adaptiveTwoColumnFinanceItems(
                    itemsList = loans,
                    isWide = isWide,
                    keyPrefix = "loan",
                    keyOf = { it.id }
                ) { loan ->
                    val done = loan.paidInstallments >= loan.installmentsTotal
                    NexusCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true,
                        onClick = { onEditLoan(loan) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(loan.creditor, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = "${loan.paidInstallments}/${loan.installmentsTotal} pagas · Saldo devedor: ${DateTimeUtils.formatBrl(loan.remainingBalanceCents)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (done) palette.positive else palette.warning
                                )
                                loan.nextDueAt?.let { due ->
                                    Text(
                                        text = "Próximo vencimento: ${DateTimeUtils.formatDate(due)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!done) {
                                    NexusGlassPill(
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        onClick = { onPayLoanInstallment(loan) }
                                    ) {
                                        Text("Pagar parcela", style = MaterialTheme.typography.labelMedium, color = palette.positive)
                                    }
                                }
                                IconButton(
                                    onClick = { pendingDeleteLoan = loan },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    goalAmountDialogTarget?.let { goal ->
        var amountInput by remember(goal.id) {
            mutableStateOf(
                if (goal.currentAmountCents == 0L) "0,00"
                else DateTimeUtils.centsToInputString(goal.currentAmountCents)
            )
        }
        var amountError by remember(goal.id) { mutableStateOf<String?>(null) }

        NexusDialog(
            title = "Atualizar progresso",
            subtitle = goal.name,
            onDismiss = { goalAmountDialogTarget = null },
            confirmLabel = "Salvar",
            onConfirm = {
                when (
                    val result = DateTimeUtils.validateBrlAmountInput(
                        raw = amountInput,
                        allowBlankAsZero = false,
                        allowZero = true,
                        allowNegative = false,
                        blankErrorMessage = "Informe o valor acumulado (ou 0,00)."
                    )
                ) {
                    is BrlAmountValidationResult.Invalid -> amountError = result.message
                    is BrlAmountValidationResult.Valid -> {
                        onUpdateGoalAmount(goal, result.cents)
                        goalAmountDialogTarget = null
                    }
                }
            }
        ) {
            NexusTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    amountError = null
                },
                label = "Valor acumulado (R$)",
                placeholder = "0,00",
                errorText = amountError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
    }

    pendingDeleteBudget?.let { bp ->
        ConfirmDangerDialog(
            title = "Remover orçamento?",
            message = "Deseja remover o limite mensal de \"${bp.category.name}\" em $monthLabel? Seus lançamentos não serão apagados.",
            confirmLabel = "Remover orçamento",
            onConfirm = {
                val targetId = bp.budget.id
                pendingDeleteBudget = null
                onDeleteBudget(targetId)
            },
            onDismiss = { pendingDeleteBudget = null }
        )
    }

    pendingDeleteGoal?.let { goal ->
        ConfirmDangerDialog(
            title = "Excluir meta financeira?",
            message = "Deseja excluir a meta \"${goal.name}\"? Esta ação não pode ser desfeita.",
            confirmLabel = "Excluir meta",
            onConfirm = {
                val targetId = goal.id
                pendingDeleteGoal = null
                onDeleteGoal(targetId)
            },
            onDismiss = { pendingDeleteGoal = null }
        )
    }

    pendingDeleteLoan?.let { loan ->
        ConfirmDangerDialog(
            title = "Excluir empréstimo?",
            message = "Deseja excluir o registro de \"${loan.creditor}\"? Lançamentos já registrados no extrato serão mantidos.",
            confirmLabel = "Excluir empréstimo",
            onConfirm = {
                val targetId = loan.id
                pendingDeleteLoan = null
                onDeleteLoan(targetId)
            },
            onDismiss = { pendingDeleteLoan = null }
        )
    }
}
