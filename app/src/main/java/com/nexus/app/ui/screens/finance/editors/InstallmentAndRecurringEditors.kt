package com.nexus.app.ui.screens.finance.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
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
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallmentPurchaseEditorSheet(
    creditCards: List<CreditCardEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        description: String,
        totalAmountCents: Long,
        installmentsCount: Int,
        firstDueDate: LocalDate,
        creditCardId: String?,
        categoryId: String?,
        notes: String
    ) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val initialDueDate = remember { DateTimeUtils.todayLocalDate() }
    var description by remember { mutableStateOf("") }
    var totalInput by remember { mutableStateOf("") }
    var countInput by remember { mutableStateOf("2") }
    var firstDueDate by remember { mutableStateOf(initialDueDate) }
    var creditCardId by remember { mutableStateOf<String?>(null) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var showCatDialog by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var descriptionError by remember { mutableStateOf<String?>(null) }
    var totalError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = description.isNotEmpty() ||
        totalInput.isNotEmpty() ||
        countInput != "2" ||
        firstDueDate != initialDueDate ||
        creditCardId != null ||
        categoryId != null ||
        notes.isNotEmpty()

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

    val selectedCard = creditCards.firstOrNull { it.id == creditCardId }
    val selectedCategory = categories.firstOrNull { it.id == categoryId }

    NexusFormSheet(
        title = "Nova compra parcelada",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        footer = {
            NexusPrimaryButton(
                text = "Gerar parcelas",
                onClick = {
                    var hasError = false
                    if (description.isBlank()) {
                        descriptionError = "Informe a descrição."
                        hasError = true
                    }
                    val totalResult = DateTimeUtils.validateBrlAmountInput(
                        raw = totalInput,
                        allowBlankAsZero = false,
                        allowZero = false,
                        allowNegative = false,
                        blankErrorMessage = "Informe o valor total.",
                        nonPositiveMessage = "Informe um valor maior que zero."
                    )
                    if (totalResult is BrlAmountValidationResult.Invalid) {
                        totalError = totalResult.message
                        hasError = true
                    }
                    if (!hasError && totalResult is BrlAmountValidationResult.Valid) {
                        val count = (countInput.toIntOrNull() ?: 2).coerceIn(2, 120)
                        onSave(description, totalResult.cents, count, firstDueDate, creditCardId, categoryId, notes)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusTextField(
            value = description,
            onValueChange = {
                description = it
                descriptionError = null
            },
            label = "Descrição *",
            errorText = descriptionError
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = totalInput,
                onValueChange = {
                    totalInput = it
                    totalError = null
                },
                label = "Valor total (R$) *",
                placeholder = "0,00",
                errorText = totalError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1.4f)
            )
            NexusTextField(
                value = countInput,
                onValueChange = { countInput = it.filter { c -> c.isDigit() } },
                label = "Parcelas",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.8f)
            )
        }
        NexusSelectField(
            label = "1ª parcela",
            value = DateTimeUtils.formatDate(firstDueDate),
            onClick = { showDatePicker = true }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusSelectField(
                label = "Cartão",
                value = selectedCard?.name ?: "Sem cartão",
                onClick = { showCardDialog = true },
                modifier = Modifier.weight(1f)
            )
            NexusSelectField(
                label = "Categoria",
                value = selectedCategory?.name ?: "Sem categoria",
                leadingDotColor = selectedCategory?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) },
                onClick = { showCatDialog = true },
                modifier = Modifier.weight(1f)
            )
        }
        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Observações",
            singleLine = false,
            minLines = 2
        )
    }

    if (showCardDialog) {
        NexusSelectionDialog<CreditCardEntity?>(
            title = "Cartão de crédito",
            options = listOf(null) + creditCards,
            selected = selectedCard,
            labelOf = { it?.name ?: "Sem cartão" },
            onSelect = { creditCardId = it?.id },
            onDismiss = { showCardDialog = false }
        )
    }

    if (showCatDialog) {
        NexusSelectionDialog<CategoryEntity?>(
            title = "Selecionar categoria",
            options = listOf(null) + categories,
            selected = selectedCategory,
            labelOf = { it?.name ?: "Sem categoria" },
            dotColorOf = { cat -> cat?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) } },
            onSelect = { categoryId = it?.id },
            onDismiss = { showCatDialog = false }
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = firstDueDate,
            onDateSelected = { firstDueDate = it },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringRuleEditorSheet(
    categories: List<CategoryEntity>,
    creditCards: List<CreditCardEntity>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        type: TransactionType,
        amountCents: Long,
        categoryId: String?,
        paymentMethod: PaymentMethod,
        creditCardId: String?,
        frequency: RecurrenceFrequency,
        customIntervalDays: Int,
        startDate: LocalDate,
        maxOccurrences: Int?,
        notes: String
    ) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val initialStartDate = remember { DateTimeUtils.todayLocalDate() }
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountInput by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var customDaysInput by remember { mutableStateOf("30") }
    var maxOccInput by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(initialStartDate) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.PIX) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var creditCardId by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }

    var showFreqDialog by remember { mutableStateOf(false) }
    var showCatDialog by remember { mutableStateOf(false) }
    var showPayDialog by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = title.isNotEmpty() ||
        type != TransactionType.EXPENSE ||
        amountInput.isNotEmpty() ||
        frequency != RecurrenceFrequency.MONTHLY ||
        customDaysInput != "30" ||
        maxOccInput.isNotEmpty() ||
        startDate != initialStartDate ||
        paymentMethod != PaymentMethod.PIX ||
        categoryId != null ||
        creditCardId != null ||
        notes.isNotEmpty()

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

    val selectedCategory = categories.firstOrNull { it.id == categoryId }
    val selectedCard = creditCards.firstOrNull { it.id == creditCardId }

    NexusFormSheet(
        title = "Nova conta ou receita recorrente",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        footer = {
            NexusPrimaryButton(
                text = "Salvar recorrência",
                onClick = {
                    var hasError = false
                    if (title.isBlank()) {
                        titleError = "Informe o título."
                        hasError = true
                    }
                    val amountResult = DateTimeUtils.validateBrlAmountInput(
                        raw = amountInput,
                        allowBlankAsZero = false,
                        allowZero = false,
                        allowNegative = false,
                        blankErrorMessage = "Informe o valor.",
                        nonPositiveMessage = "Informe um valor maior que zero."
                    )
                    if (amountResult is BrlAmountValidationResult.Invalid) {
                        amountError = amountResult.message
                        hasError = true
                    }
                    if (!hasError && amountResult is BrlAmountValidationResult.Valid) {
                        onSave(
                            title,
                            type,
                            amountResult.cents,
                            categoryId,
                            paymentMethod,
                            creditCardId,
                            frequency,
                            customDaysInput.toIntOrNull() ?: 30,
                            startDate,
                            maxOccInput.toIntOrNull(),
                            notes
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusGlassSegmentedControl(
            options = TransactionType.entries.toList(),
            selected = type,
            labelOf = { it.label },
            onSelect = { type = it },
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            value = title,
            onValueChange = {
                title = it
                titleError = null
            },
            label = "Título *",
            errorText = titleError
        )
        NexusTextField(
            value = amountInput,
            onValueChange = {
                amountInput = it
                amountError = null
            },
            label = "Valor (R$) *",
            placeholder = "0,00",
            errorText = amountError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusSelectField(
                label = "Frequência",
                value = frequency.label,
                onClick = { showFreqDialog = true },
                modifier = Modifier.weight(1f)
            )
            NexusSelectField(
                label = "Início",
                value = DateTimeUtils.formatDate(startDate),
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1f)
            )
        }
        if (frequency == RecurrenceFrequency.CUSTOM_DAYS) {
            NexusTextField(
                value = customDaysInput,
                onValueChange = { customDaysInput = it.filter { c -> c.isDigit() } },
                label = "Intervalo em dias",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusSelectField(
                label = "Categoria",
                value = selectedCategory?.name ?: "Sem categoria",
                leadingDotColor = selectedCategory?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) },
                onClick = { showCatDialog = true },
                modifier = Modifier.weight(1f)
            )
            NexusSelectField(
                label = "Pagamento",
                value = paymentMethod.label,
                onClick = { showPayDialog = true },
                modifier = Modifier.weight(1f)
            )
        }
        if (paymentMethod == PaymentMethod.CREDIT_CARD) {
            NexusSelectField(
                label = "Cartão de crédito",
                value = selectedCard?.name ?: "Selecionar cartão",
                onClick = { showCardDialog = true }
            )
        }
        NexusTextField(
            value = maxOccInput,
            onValueChange = { maxOccInput = it.filter { c -> c.isDigit() } },
            label = "Quantidade de ocorrências (opcional)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Observações",
            singleLine = false,
            minLines = 2
        )
    }

    if (showFreqDialog) {
        NexusSelectionDialog(
            title = "Frequência da recorrência",
            options = RecurrenceFrequency.entries.toList(),
            selected = frequency,
            labelOf = { it.label },
            onSelect = { frequency = it },
            onDismiss = { showFreqDialog = false }
        )
    }

    if (showCatDialog) {
        NexusSelectionDialog<CategoryEntity?>(
            title = "Selecionar categoria",
            options = listOf(null) + categories,
            selected = selectedCategory,
            labelOf = { it?.name ?: "Sem categoria" },
            dotColorOf = { cat -> cat?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) } },
            onSelect = { categoryId = it?.id },
            onDismiss = { showCatDialog = false }
        )
    }

    if (showPayDialog) {
        NexusSelectionDialog(
            title = "Forma de pagamento",
            options = PaymentMethod.entries.toList(),
            selected = paymentMethod,
            labelOf = { it.label },
            onSelect = { paymentMethod = it },
            onDismiss = { showPayDialog = false }
        )
    }

    if (showCardDialog) {
        NexusSelectionDialog<CreditCardEntity?>(
            title = "Cartão de crédito",
            options = listOf(null) + creditCards,
            selected = selectedCard,
            labelOf = { it?.name ?: "Nenhum" },
            onSelect = { creditCardId = it?.id },
            onDismiss = { showCardDialog = false }
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = startDate,
            onDateSelected = { startDate = it },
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
