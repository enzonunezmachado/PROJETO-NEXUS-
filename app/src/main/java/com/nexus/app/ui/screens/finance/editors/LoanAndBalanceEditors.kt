package com.nexus.app.ui.screens.finance.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.app.core.BrlAmountValidationResult
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanEditorSheet(
    existing: LoanEntity?,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        creditor: String,
        originalAmountCents: Long,
        contractedAmountCents: Long,
        installmentsTotal: Int,
        installmentAmountCents: Long,
        paidInstallments: Int,
        nextDueAt: Long?,
        remainingBalanceCents: Long,
        finalDateAt: Long?,
        notes: String
    ) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val loanIdKey: String? = existing?.id
    val initialOrig = remember(loanIdKey) { existing?.let { DateTimeUtils.centsToInputString(it.originalAmountCents) } ?: "" }
    val initialContr = remember(loanIdKey) { existing?.let { DateTimeUtils.centsToInputString(it.contractedAmountCents) } ?: "" }
    val initialInstAmt = remember(loanIdKey) { existing?.let { DateTimeUtils.centsToInputString(it.installmentAmountCents) } ?: "" }
    val initialRem = remember(loanIdKey) { existing?.let { DateTimeUtils.centsToInputString(it.remainingBalanceCents) } ?: "" }
    val initialNextDue = remember(loanIdKey) { existing?.nextDueAt?.let { DateTimeUtils.toLocalDate(it) } }
    val initCreditor = existing?.creditor ?: ""
    val initTotalInst = (existing?.installmentsTotal ?: 12).toString()
    val initPaidInst = (existing?.paidInstallments ?: 0).toString()
    val initNotes = existing?.notes ?: ""

    var creditor by remember(loanIdKey) { mutableStateOf(initCreditor) }
    var originalInput by remember(loanIdKey) { mutableStateOf(initialOrig) }
    var contractedInput by remember(loanIdKey) { mutableStateOf(initialContr) }
    var totalInstInput by remember(loanIdKey) { mutableStateOf(initTotalInst) }
    var instAmountInput by remember(loanIdKey) { mutableStateOf(initialInstAmt) }
    var paidInstInput by remember(loanIdKey) { mutableStateOf(initPaidInst) }
    var remainingInput by remember(loanIdKey) { mutableStateOf(initialRem) }
    var nextDueDate by remember(loanIdKey) { mutableStateOf(initialNextDue) }
    var notes by remember(loanIdKey) { mutableStateOf(initNotes) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var creditorError by remember(loanIdKey) { mutableStateOf<String?>(null) }
    var origError by remember(loanIdKey) { mutableStateOf<String?>(null) }
    var contrError by remember(loanIdKey) { mutableStateOf<String?>(null) }
    var instAmtError by remember(loanIdKey) { mutableStateOf<String?>(null) }
    var remError by remember(loanIdKey) { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = creditor != initCreditor ||
        originalInput != initialOrig ||
        contractedInput != initialContr ||
        totalInstInput != initTotalInst ||
        instAmountInput != initialInstAmt ||
        paidInstInput != initPaidInst ||
        remainingInput != initialRem ||
        nextDueDate != initialNextDue ||
        notes != initNotes

    val currentIsDirty by rememberUpdatedState(hasUnsavedChanges)
    LaunchedEffect(hasUnsavedChanges) { onDirtyStateChange(hasUnsavedChanges) }
    val requestDismiss: () -> Unit = {
        val action = resolveBackAction(
            BackNavigationState(
                hasOpenEditor = true,
                editorHasUnsavedChanges = currentIsDirty,
                subRouteKind = BackSubRouteKind.NONE,
                currentTab = BackTabKind.HOME
            )
        )
        if (action == BackAction.CONFIRM_DISCARD_EDITOR) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && currentIsDirty) {
                showDiscardConfirm = true
                false
            } else {
                true
            }
        }
    )

    NexusFormSheet(
        title = if (existing == null) "Novo empréstimo / dívida" else "Editar empréstimo",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        footer = {
            NexusPrimaryButton(
                text = "Salvar empréstimo",
                onClick = {
                    var hasError = false
                    if (creditor.isBlank()) {
                        creditorError = "Informe o credor."
                        hasError = true
                    }
                    val origResult = DateTimeUtils.validateBrlAmountInput(originalInput, allowBlankAsZero = true, allowZero = true, allowNegative = false)
                    if (origResult is BrlAmountValidationResult.Invalid) {
                        origError = origResult.message
                        hasError = true
                    }
                    val contrResult = DateTimeUtils.validateBrlAmountInput(contractedInput, allowBlankAsZero = true, allowZero = true, allowNegative = false)
                    if (contrResult is BrlAmountValidationResult.Invalid) {
                        contrError = contrResult.message
                        hasError = true
                    }
                    val instResult = DateTimeUtils.validateBrlAmountInput(instAmountInput, allowBlankAsZero = true, allowZero = true, allowNegative = false)
                    if (instResult is BrlAmountValidationResult.Invalid) {
                        instAmtError = instResult.message
                        hasError = true
                    }
                    val remResult = DateTimeUtils.validateBrlAmountInput(remainingInput, allowBlankAsZero = true, allowZero = true, allowNegative = false)
                    if (remResult is BrlAmountValidationResult.Invalid) {
                        remError = remResult.message
                        hasError = true
                    }
                    if (!hasError &&
                        origResult is BrlAmountValidationResult.Valid &&
                        contrResult is BrlAmountValidationResult.Valid &&
                        instResult is BrlAmountValidationResult.Valid &&
                        remResult is BrlAmountValidationResult.Valid
                    ) {
                        onSave(
                            existing?.id,
                            creditor,
                            origResult.cents,
                            contrResult.cents,
                            totalInstInput.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            instResult.cents,
                            paidInstInput.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            nextDueDate?.let { DateTimeUtils.localDateTimeToEpoch(it, LocalTime.of(12, 0)) },
                            remResult.cents,
                            null,
                            notes
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusTextField(
            value = creditor,
            onValueChange = {
                creditor = it
                creditorError = null
            },
            label = "Credor *",
            errorText = creditorError
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = originalInput,
                onValueChange = {
                    originalInput = it
                    origError = null
                },
                label = "Valor original",
                placeholder = "0,00",
                errorText = origError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = contractedInput,
                onValueChange = {
                    contractedInput = it
                    contrError = null
                },
                label = "Contratado",
                placeholder = "0,00",
                errorText = contrError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = totalInstInput,
                onValueChange = { totalInstInput = it.filter { c -> c.isDigit() } },
                label = "Total parcelas",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = paidInstInput,
                onValueChange = { paidInstInput = it.filter { c -> c.isDigit() } },
                label = "Pagas",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = instAmountInput,
                onValueChange = {
                    instAmountInput = it
                    instAmtError = null
                },
                label = "Valor parcela",
                placeholder = "0,00",
                errorText = instAmtError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = remainingInput,
                onValueChange = {
                    remainingInput = it
                    remError = null
                },
                label = "Saldo devedor",
                placeholder = "0,00",
                errorText = remError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        NexusSelectField(
            label = "Próximo vencimento",
            value = nextDueDate?.let { DateTimeUtils.formatDate(it) } ?: "",
            placeholder = "Definir próximo vencimento",
            onClick = { showDatePicker = true }
        )
        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Observações",
            singleLine = false,
            minLines = 2
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = nextDueDate ?: DateTimeUtils.todayLocalDate(),
            onDateSelected = { nextDueDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardConfirm = false
                onDismiss()
            },
            onContinueEditing = { showDiscardConfirm = false }
        )
    }
}

@Composable
fun LoanPaymentDialog(
    loan: LoanEntity,
    onDismiss: () -> Unit,
    onConfirm: (newRemainingBalanceCents: Long) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val suggested = (loan.remainingBalanceCents - loan.installmentAmountCents).coerceAtLeast(0L)
    val initialInput = remember(loan.id) {
        if (suggested == 0L) "0,00" else DateTimeUtils.centsToInputString(suggested)
    }
    var remainingInput by remember(loan.id) { mutableStateOf(initialInput) }
    var remainingError by remember(loan.id) { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(remainingInput != initialInput) { onDirtyStateChange(remainingInput != initialInput) }

    val requestDismiss: () -> Unit = {
        val action = resolveBackAction(
            BackNavigationState(
                hasOpenEditor = true,
                editorHasUnsavedChanges = remainingInput != initialInput,
                subRouteKind = BackSubRouteKind.NONE,
                currentTab = BackTabKind.HOME
            )
        )
        if (action == BackAction.CONFIRM_DISCARD_EDITOR) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    NexusDialog(
        title = "Registrar parcela paga",
        onDismiss = requestDismiss,
        confirmLabel = "Confirmar",
        onConfirm = {
            when (
                val result = DateTimeUtils.validateBrlAmountInput(
                    raw = remainingInput,
                    allowBlankAsZero = false,
                    allowZero = true,
                    allowNegative = false,
                    blankErrorMessage = "Informe o novo saldo devedor (ou 0,00)."
                )
            ) {
                is BrlAmountValidationResult.Invalid -> remainingError = result.message
                is BrlAmountValidationResult.Valid -> onConfirm(result.cents)
            }
        }
    ) {
        Text(
            text = "${loan.creditor} (${loan.paidInstallments + 1}/${loan.installmentsTotal}). Informe o novo saldo devedor atualizado:",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        NexusTextField(
            value = remainingInput,
            onValueChange = {
                remainingInput = it
                remainingError = null
            },
            label = "Saldo devedor informado (R$)",
            placeholder = "0,00",
            errorText = remainingError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardConfirm = false
                onDismiss()
            },
            onContinueEditing = { showDiscardConfirm = false }
        )
    }
}

@Composable
fun DeclaredBalanceDialog(
    currentBalanceCents: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val initialInput = remember(currentBalanceCents) {
        if (currentBalanceCents == 0L) "0,00" else DateTimeUtils.centsToInputString(currentBalanceCents)
    }
    var input by remember(currentBalanceCents) { mutableStateOf(initialInput) }
    var inputError by remember(currentBalanceCents) { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(input != initialInput) { onDirtyStateChange(input != initialInput) }

    val requestDismiss: () -> Unit = {
        val action = resolveBackAction(
            BackNavigationState(
                hasOpenEditor = true,
                editorHasUnsavedChanges = input != initialInput,
                subRouteKind = BackSubRouteKind.NONE,
                currentTab = BackTabKind.HOME
            )
        )
        if (action == BackAction.CONFIRM_DISCARD_EDITOR) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    NexusDialog(
        title = "Saldo atual informado",
        onDismiss = requestDismiss,
        confirmLabel = "Salvar",
        onConfirm = {
            when (
                val result = DateTimeUtils.validateBrlAmountInput(
                    raw = input,
                    allowBlankAsZero = false,
                    allowZero = true,
                    allowNegative = true,
                    blankErrorMessage = "Informe o saldo atual (ou 0,00)."
                )
            ) {
                is BrlAmountValidationResult.Invalid -> inputError = result.message
                is BrlAmountValidationResult.Valid -> onSave(result.cents)
            }
        }
    ) {
        NexusTextField(
            value = input,
            onValueChange = {
                input = it
                inputError = null
            },
            label = "Saldo (R$)",
            placeholder = "0,00",
            errorText = inputError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        Text(
            text = "Referência manual do seu caixa atual — não soma lançamentos retroativos automaticamente, evitando dupla contagem.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardConfirm = false
                onDismiss()
            },
            onContinueEditing = { showDiscardConfirm = false }
        )
    }
}
