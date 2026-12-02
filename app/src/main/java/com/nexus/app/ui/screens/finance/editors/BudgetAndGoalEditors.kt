package com.nexus.app.ui.screens.finance.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.app.core.BrlAmountValidationResult
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun BudgetEditorDialog(
    categories: List<CategoryEntity>,
    initialCategoryId: String? = null,
    initialLimitCents: Long? = null,
    onDismiss: () -> Unit,
    onSave: (categoryId: String, limitCents: Long) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val eligibleCategories = remember(categories, initialCategoryId) {
        val filtered = categories.filter { it.scope == CategoryScope.FINANCE || it.scope == CategoryScope.GENERAL }
        val base = filtered.ifEmpty { categories }
        if (initialCategoryId != null && base.none { it.id == initialCategoryId }) {
            (categories.filter { it.id == initialCategoryId } + base).distinctBy { it.id }
        } else {
            base
        }
    }

    val isEditing = initialCategoryId != null
    val initialCatId = remember(eligibleCategories, initialCategoryId) {
        initialCategoryId ?: eligibleCategories.firstOrNull()?.id
    }
    val initialLimitInput = remember(initialCategoryId, initialLimitCents) {
        initialLimitCents?.let { DateTimeUtils.centsToInputString(it) } ?: ""
    }

    var selectedCatId by remember(initialCatId) { mutableStateOf(initialCatId) }
    var limitInput by remember(initialCategoryId, initialLimitCents) { mutableStateOf(initialLimitInput) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var limitError by remember { mutableStateOf<String?>(null) }
    var showCategorySelector by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val selectedCategory = eligibleCategories.firstOrNull { it.id == selectedCatId }
    val hasUnsavedChanges = selectedCatId != initialCatId || limitInput != initialLimitInput
    LaunchedEffect(hasUnsavedChanges) { onDirtyStateChange(hasUnsavedChanges) }
    val requestDismiss: () -> Unit = {
        val action = resolveBackAction(
            BackNavigationState(
                hasOpenEditor = true,
                editorHasUnsavedChanges = hasUnsavedChanges,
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
        title = if (isEditing) "Editar orçamento mensal" else "Definir orçamento mensal",
        subtitle = "Calculado sobre todas as despesas do mês (pagas + previstas).",
        onDismiss = requestDismiss,
        confirmLabel = "Salvar",
        onConfirm = {
            var hasError = false
            val catId = selectedCatId
            if (catId == null) {
                categoryError = "Selecione uma categoria financeira."
                hasError = true
            }
            val limitResult = DateTimeUtils.validateBrlAmountInput(
                raw = limitInput,
                allowBlankAsZero = false,
                allowZero = false,
                allowNegative = false,
                blankErrorMessage = "Informe o limite mensal.",
                nonPositiveMessage = "Informe um limite maior que zero."
            )
            if (limitResult is BrlAmountValidationResult.Invalid) {
                limitError = limitResult.message
                hasError = true
            }
            if (!hasError && catId != null && limitResult is BrlAmountValidationResult.Valid) {
                onSave(catId, limitResult.cents)
            }
        }
    ) {
        NexusSelectField(
            label = "Categoria",
            value = selectedCategory?.name ?: "",
            placeholder = if (eligibleCategories.isEmpty()) "Nenhuma categoria disponível" else "Selecionar categoria",
            leadingDotColor = selectedCategory?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) },
            errorText = categoryError,
            enabled = !isEditing && eligibleCategories.isNotEmpty(),
            onClick = {
                categoryError = null
                showCategorySelector = true
            }
        )
        NexusTextField(
            value = limitInput,
            onValueChange = {
                limitInput = it
                limitError = null
            },
            label = "Limite mensal (R$) *",
            placeholder = "0,00",
            errorText = limitError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }

    if (showCategorySelector) {
        NexusSelectionDialog(
            title = "Selecionar categoria",
            options = eligibleCategories,
            selected = selectedCategory,
            labelOf = { it.name },
            dotColorOf = { parseHexColorOrDefault(it.colorHex, palette.textSecondary) },
            onSelect = { cat ->
                selectedCatId = cat.id
                categoryError = null
            },
            onDismiss = { showCategorySelector = false },
            emptyMessage = "Nenhuma categoria financeira cadastrada."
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
fun FinancialGoalEditorDialog(
    existing: FinancialGoalEntity?,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, targetCents: Long, currentCents: Long, deadlineAt: Long?, notes: String) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val goalIdKey: String? = existing?.id
    val initialTargetInput = remember(goalIdKey) { existing?.let { DateTimeUtils.centsToInputString(it.targetAmountCents) } ?: "" }
    val initialCurrentInput = remember(goalIdKey) { existing?.let { DateTimeUtils.centsToInputString(it.currentAmountCents) } ?: "" }
    val initialDeadlineDate = remember(goalIdKey) { existing?.deadlineAt?.let { DateTimeUtils.toLocalDate(it) } }
    val initName = existing?.name ?: ""
    val initNotes = existing?.notes ?: ""

    var name by remember(goalIdKey) { mutableStateOf(initName) }
    var targetInput by remember(goalIdKey) { mutableStateOf(initialTargetInput) }
    var currentInput by remember(goalIdKey) { mutableStateOf(initialCurrentInput) }
    var deadlineDate by remember(goalIdKey) { mutableStateOf(initialDeadlineDate) }
    var notes by remember(goalIdKey) { mutableStateOf(initNotes) }
    var nameError by remember(goalIdKey) { mutableStateOf<String?>(null) }
    var targetError by remember(goalIdKey) { mutableStateOf<String?>(null) }
    var currentError by remember(goalIdKey) { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val hasUnsavedChanges = name != initName ||
        targetInput != initialTargetInput ||
        currentInput != initialCurrentInput ||
        deadlineDate != initialDeadlineDate ||
        notes != initNotes
    LaunchedEffect(hasUnsavedChanges) { onDirtyStateChange(hasUnsavedChanges) }

    val requestDismiss: () -> Unit = {
        val action = resolveBackAction(
            BackNavigationState(
                hasOpenEditor = true,
                editorHasUnsavedChanges = hasUnsavedChanges,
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
        title = if (existing == null) "Nova meta financeira" else "Editar meta",
        onDismiss = requestDismiss,
        confirmLabel = "Salvar",
        onConfirm = {
            var hasError = false
            if (name.isBlank()) {
                nameError = "Informe o nome da meta."
                hasError = true
            }
            val targetResult = DateTimeUtils.validateBrlAmountInput(
                raw = targetInput,
                allowBlankAsZero = false,
                allowZero = false,
                allowNegative = false,
                blankErrorMessage = "Informe o valor desejado.",
                nonPositiveMessage = "Informe um valor maior que zero."
            )
            if (targetResult is BrlAmountValidationResult.Invalid) {
                targetError = targetResult.message
                hasError = true
            }
            val currentResult = DateTimeUtils.validateBrlAmountInput(
                raw = currentInput,
                allowBlankAsZero = true,
                allowZero = true,
                allowNegative = false
            )
            if (currentResult is BrlAmountValidationResult.Invalid) {
                currentError = currentResult.message
                hasError = true
            }
            if (!hasError &&
                targetResult is BrlAmountValidationResult.Valid &&
                currentResult is BrlAmountValidationResult.Valid
            ) {
                onSave(
                    existing?.id,
                    name.trim(),
                    targetResult.cents,
                    currentResult.cents,
                    deadlineDate?.let { DateTimeUtils.localDateToEndOfDayEpoch(it) },
                    notes
                )
            }
        }
    ) {
        NexusTextField(
            value = name,
            onValueChange = {
                name = it
                nameError = null
            },
            label = "Nome *",
            errorText = nameError
        )
        NexusTextField(
            value = targetInput,
            onValueChange = {
                targetInput = it
                targetError = null
            },
            label = "Valor desejado (R$) *",
            placeholder = "0,00",
            errorText = targetError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        NexusTextField(
            value = currentInput,
            onValueChange = {
                currentInput = it
                currentError = null
            },
            label = "Valor atual (R$)",
            placeholder = "0,00",
            errorText = currentError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexusSelectField(
                label = "Prazo",
                value = deadlineDate?.let { DateTimeUtils.formatDate(it) } ?: "Sem prazo",
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1f)
            )
            if (deadlineDate != null) {
                TextButton(
                    onClick = { deadlineDate = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Limpar", color = palette.textSecondary)
                }
            }
        }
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
            initialDate = deadlineDate ?: DateTimeUtils.todayLocalDate(),
            onDateSelected = { deadlineDate = it },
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
