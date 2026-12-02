package com.nexus.app.ui.screens.finance.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditCardEditorSheet(
    existing: CreditCardEntity?,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        institution: String,
        totalLimitCents: Long,
        availableLimitCents: Long,
        closingDay: Int,
        dueDay: Int,
        notes: String
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val cardIdKey: String? = existing?.id
    val initialTotalLimit = remember(cardIdKey) {
        existing?.let { DateTimeUtils.centsToInputString(it.totalLimitCents) } ?: ""
    }
    val initialAvailableLimit = remember(cardIdKey) {
        existing?.let { DateTimeUtils.centsToInputString(it.availableLimitCents) } ?: ""
    }
    val initName = existing?.name ?: ""
    val initInstitution = existing?.institution ?: ""
    val initClosingDay = (existing?.closingDay ?: 10).toString()
    val initDueDay = (existing?.dueDay ?: 17).toString()
    val initNotes = existing?.notes ?: ""

    var name by remember(cardIdKey) { mutableStateOf(initName) }
    var institution by remember(cardIdKey) { mutableStateOf(initInstitution) }
    var totalLimit by remember(cardIdKey) { mutableStateOf(initialTotalLimit) }
    var availableLimit by remember(cardIdKey) { mutableStateOf(initialAvailableLimit) }
    var closingDay by remember(cardIdKey) { mutableStateOf(initClosingDay) }
    var dueDay by remember(cardIdKey) { mutableStateOf(initDueDay) }
    var notes by remember(cardIdKey) { mutableStateOf(initNotes) }

    var nameError by remember(cardIdKey) { mutableStateOf<String?>(null) }
    var totalLimitError by remember(cardIdKey) { mutableStateOf<String?>(null) }
    var availableLimitError by remember(cardIdKey) { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val hasUnsavedChanges = name != initName ||
        institution != initInstitution ||
        totalLimit != initialTotalLimit ||
        availableLimit != initialAvailableLimit ||
        closingDay != initClosingDay ||
        dueDay != initDueDay ||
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
        title = if (existing == null) "Novo cartão" else "Editar cartão",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        headerAction = if (existing != null) {
            {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir cartão",
                        tint = palette.danger
                    )
                }
            }
        } else null,
        footer = {
            NexusPrimaryButton(
                text = "Salvar cartão",
                onClick = {
                    var hasError = false
                    if (name.isBlank()) {
                        nameError = "Informe o nome do cartão."
                        hasError = true
                    }
                    val totalResult = DateTimeUtils.validateBrlAmountInput(
                        raw = totalLimit,
                        allowBlankAsZero = true,
                        allowZero = true,
                        allowNegative = false
                    )
                    if (totalResult is BrlAmountValidationResult.Invalid) {
                        totalLimitError = totalResult.message
                        hasError = true
                    }
                    val availableResult = DateTimeUtils.validateBrlAmountInput(
                        raw = availableLimit,
                        allowBlankAsZero = true,
                        allowZero = true,
                        allowNegative = false
                    )
                    if (availableResult is BrlAmountValidationResult.Invalid) {
                        availableLimitError = availableResult.message
                        hasError = true
                    }
                    if (!hasError &&
                        totalResult is BrlAmountValidationResult.Valid &&
                        availableResult is BrlAmountValidationResult.Valid
                    ) {
                        onSave(
                            existing?.id,
                            name,
                            institution,
                            totalResult.cents,
                            availableResult.cents,
                            closingDay.toIntOrNull()?.coerceIn(1, 31) ?: 10,
                            dueDay.toIntOrNull()?.coerceIn(1, 31) ?: 17,
                            notes
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        NexusTextField(
            value = name,
            onValueChange = {
                name = it
                nameError = null
            },
            label = "Nome do cartão *",
            errorText = nameError
        )
        NexusTextField(
            value = institution,
            onValueChange = { institution = it },
            label = "Instituição"
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = totalLimit,
                onValueChange = {
                    totalLimit = it
                    totalLimitError = null
                },
                label = "Limite total (R$)",
                placeholder = "0,00",
                errorText = totalLimitError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = availableLimit,
                onValueChange = {
                    availableLimit = it
                    availableLimitError = null
                },
                label = "Disponível (R$)",
                placeholder = "0,00",
                errorText = availableLimitError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = closingDay,
                onValueChange = { closingDay = it.filter { c -> c.isDigit() } },
                label = "Dia fechamento",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = dueDay,
                onValueChange = { dueDay = it.filter { c -> c.isDigit() } },
                label = "Dia vencimento",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardConfirm = false
                onDismiss()
            },
            onContinueEditing = { showDiscardConfirm = false }
        )
    }

    if (showDeleteConfirm && existing != null) {
        ConfirmDangerDialog(
            title = "Excluir cartão?",
            message = "Deseja excluir o cartão \"${existing.name}\"? Faturas e lançamentos já registrados serão desvinculados ou mantidos no histórico.",
            confirmLabel = "Excluir cartão",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existing.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
