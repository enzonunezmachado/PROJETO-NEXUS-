package com.nexus.app.ui.screens.finance.editors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.app.core.BrlAmountValidationResult
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.ReminderLeadTimeSelector
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    existing: TransactionWithDetails?,
    initialType: TransactionType,
    initialEventId: String? = null,
    initialTaskId: String? = null,
    initialDescription: String? = null,
    initialCategoryId: String? = null,
    requireExplicitPaymentMethod: Boolean = false,
    existingReminder: ReminderEntity? = null,
    defaultReminderMinutes: Int = 0,
    categories: List<CategoryEntity>,
    projects: List<ProjectWithProgress>,
    events: List<EventWithDetails>,
    tasks: List<TaskWithDetails> = emptyList(),
    creditCards: List<CreditCardEntity>,
    existingTransactions: List<TransactionEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        type: TransactionType,
        description: String,
        amountCents: Long,
        categoryId: String?,
        status: FinancialStatus,
        paymentMethod: PaymentMethod,
        occurredAt: Long,
        dueAt: Long?,
        settledAt: Long?,
        projectId: String?,
        eventId: String?,
        taskId: String?,
        eventCostType: EventCostType?,
        creditCardId: String?,
        notes: String,
        reminderMinutesBefore: Int?
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val tx = existing?.transaction
    val txId: String? = tx?.id
    val reminderId: String? = existingReminder?.id
    val reminderMinutesKey: Int? = existingReminder?.minutesBefore
    val reminderStatusKey: Any? = existingReminder?.status

    val init = remember(
        txId,
        initialType,
        initialEventId,
        initialTaskId,
        initialDescription,
        initialCategoryId,
        requireExplicitPaymentMethod,
        reminderId,
        reminderMinutesKey,
        reminderStatusKey
    ) {
        buildTransactionEditorInitialState(
            tx = tx,
            initialType = initialType,
            initialEventId = initialEventId,
            initialTaskId = initialTaskId,
            initialDescription = initialDescription,
            initialCategoryId = initialCategoryId,
            requireExplicitPaymentMethod = requireExplicitPaymentMethod,
            existingReminder = existingReminder
        )
    }

    var type by remember(txId) { mutableStateOf(init.type) }
    var description by remember(txId, initialDescription) { mutableStateOf(init.description) }
    var amountInput by remember(txId) { mutableStateOf(init.amountInput) }
    var categoryId by remember(txId, initialCategoryId) { mutableStateOf(init.categoryId) }
    var status by remember(txId) { mutableStateOf(init.status) }
    var paymentMethod by remember(txId, requireExplicitPaymentMethod) { mutableStateOf(init.paymentMethod) }
    var dueDate by remember(txId) { mutableStateOf(init.dueDate) }
    var projectId by remember(txId) { mutableStateOf(init.projectId) }
    var eventId by remember(txId) { mutableStateOf(init.eventId) }
    var taskId by remember(txId, initialTaskId) { mutableStateOf(init.taskId) }
    var eventCostType by remember(txId) { mutableStateOf(init.eventCostType) }
    var creditCardId by remember(txId) { mutableStateOf(init.creditCardId) }
    var notes by remember(txId) { mutableStateOf(init.notes) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showCatDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var showPayDialog by remember { mutableStateOf(false) }
    var showProjDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showEventCostDialog by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    var descriptionError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var paymentMethodError by remember { mutableStateOf<String?>(null) }
    var reminderMinutesBefore by remember(txId, reminderId) { mutableStateOf(init.reminderMinutes) }
    var reminderModified by remember(txId, reminderId) { mutableStateOf(false) }

    val hasUnsavedChanges = type != init.type ||
        description != init.description ||
        amountInput != init.amountInput ||
        categoryId != init.categoryId ||
        status != init.status ||
        paymentMethod != init.paymentMethod ||
        dueDate != init.dueDate ||
        projectId != init.projectId ||
        eventId != init.eventId ||
        taskId != init.taskId ||
        eventCostType != init.eventCostType ||
        creditCardId != init.creditCardId ||
        notes != init.notes ||
        reminderModified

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
    val selectedProject = projects.firstOrNull { it.project.id == projectId }
    val selectedEvent = events.firstOrNull { it.event.id == eventId }
    val selectedTask = tasks.firstOrNull { it.task.id == taskId }
    val potentialDuplicate = remember(type, description, amountInput, dueDate, existingTransactions, txId) {
        val parsedAmount = DateTimeUtils.validateBrlAmountInput(
            raw = amountInput,
            allowBlankAsZero = false,
            allowZero = false,
            allowNegative = false
        )
        if (parsedAmount is BrlAmountValidationResult.Valid) {
            FinanceRules.findPotentialDuplicateTransaction(
                type = type,
                amountCents = parsedAmount.cents,
                description = description,
                targetDate = dueDate,
                existingTransactions = existingTransactions,
                excludeId = txId
            )
        } else {
            null
        }
    }

    NexusFormSheet(
        title = if (tx == null) "Novo lançamento" else "Editar lançamento",
        onDismiss = requestDismiss,
        sheetState = sheetState,
        headerAction = if (tx != null) {
            {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir lançamento",
                        tint = palette.danger
                    )
                }
            }
        } else null,
        footer = {
            NexusPrimaryButton(
                text = "Salvar lançamento",
                onClick = {
                    var hasError = false
                    if (description.isBlank()) {
                        descriptionError = "Informe a descrição."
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
                    val chosenPaymentMethod = paymentMethod
                    if (chosenPaymentMethod == null) {
                        paymentMethodError = "Selecione a forma de pagamento."
                        hasError = true
                    }
                    if (!hasError && chosenPaymentMethod != null && amountResult is BrlAmountValidationResult.Valid) {
                        val dateEpoch = DateTimeUtils.localDateTimeToEpoch(dueDate, LocalTime.of(12, 0))
                        onSave(
                            tx?.id,
                            type,
                            description,
                            amountResult.cents,
                            categoryId,
                            status,
                            chosenPaymentMethod,
                            tx?.occurredAt ?: dateEpoch,
                            dateEpoch,
                            if (status == FinancialStatus.SETTLED) (tx?.settledAt ?: DateTimeUtils.nowEpochMillis()) else null,
                            projectId,
                            eventId,
                            taskId,
                            eventCostType,
                            creditCardId,
                            notes,
                            if (reminderModified) (reminderMinutesBefore ?: defaultReminderMinutes) else null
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

        NexusGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevated = true,
            contentPadding = PaddingValues(14.dp)
        ) {
            Text(
                text = "IDENTIFICAÇÃO & VALOR",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            NexusTextField(
                value = description,
                onValueChange = {
                    description = it
                    descriptionError = null
                },
                label = "Descrição *",
                errorText = descriptionError
            )
            Spacer(modifier = Modifier.height(10.dp))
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
        }

        if (potentialDuplicate != null) {
            val dupDateLabel = DateTimeUtils.formatDate(potentialDuplicate.dueAt ?: potentialDuplicate.occurredAt)
            val dupValueLabel = DateTimeUtils.formatBrl(potentialDuplicate.amountCents)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = palette.warning.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Possível duplicidade",
                        tint = palette.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Possível lançamento duplicado",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.warning
                        )
                        Text(
                            text = "Já existe \"${potentialDuplicate.description}\" de $dupValueLabel em $dupDateLabel. Revise antes de salvar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        NexusGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Text(
                text = "CLASSIFICAÇÃO & DATA",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusSelectField(
                    label = "Categoria",
                    value = selectedCategory?.name ?: "Sem categoria",
                    leadingDotColor = selectedCategory?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) },
                    onClick = { showCatDialog = true },
                    modifier = Modifier.weight(1f)
                )
                NexusSelectField(
                    label = "Situação",
                    value = status.label,
                    onClick = { showStatusDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusSelectField(
                    label = "Pagamento *",
                    value = paymentMethod?.label ?: "",
                    placeholder = "Selecionar",
                    errorText = paymentMethodError,
                    onClick = {
                        paymentMethodError = null
                        showPayDialog = true
                    },
                    modifier = Modifier.weight(1f)
                )
                NexusSelectField(
                    label = "Data",
                    value = DateTimeUtils.formatDate(dueDate),
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                )
            }
            if (type == TransactionType.EXPENSE && paymentMethod == PaymentMethod.CREDIT_CARD) {
                Spacer(modifier = Modifier.height(8.dp))
                NexusSelectField(
                    label = "Cartão de crédito",
                    value = selectedCard?.name ?: "Nenhum cartão",
                    onClick = { showCardDialog = true }
                )
            }
        }

        NexusGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Text(
                text = "VÍNCULOS & OBSERVAÇÕES",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusSelectField(
                    label = "Projeto",
                    value = selectedProject?.project?.name ?: "Sem projeto",
                    onClick = { showProjDialog = true },
                    modifier = Modifier.weight(1f)
                )
                NexusSelectField(
                    label = "Evento",
                    value = selectedEvent?.event?.name ?: "Sem evento",
                    onClick = { showEventDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
            if (tasks.isNotEmpty() || taskId != null) {
                Spacer(modifier = Modifier.height(8.dp))
                NexusSelectField(
                    label = "Tarefa vinculada",
                    value = selectedTask?.task?.title ?: "Sem tarefa vinculada",
                    onClick = { showTaskDialog = true }
                )
            }
            if (eventId != null && type == TransactionType.EXPENSE) {
                Spacer(modifier = Modifier.height(8.dp))
                NexusSelectField(
                    label = "Tipo de custo no evento",
                    value = eventCostType?.label ?: "Opcional (não definido)",
                    onClick = { showEventCostDialog = true }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            NexusTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Observações",
                singleLine = false,
                minLines = 2
            )
        }

        if (status != FinancialStatus.SETTLED && status != FinancialStatus.CANCELLED) {
            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                ReminderLeadTimeSelector(
                    selectedMinutes = reminderMinutesBefore,
                    onSelectMinutes = {
                        reminderMinutesBefore = it
                        reminderModified = true
                    }
                )
            }
        }
    }

    TransactionEditorDialogs(
        tx = tx,
        categories = categories,
        selectedCategory = selectedCategory,
        status = status,
        paymentMethod = paymentMethod,
        creditCards = creditCards,
        selectedCard = selectedCard,
        projects = projects,
        selectedProject = selectedProject,
        events = events,
        selectedEvent = selectedEvent,
        tasks = tasks,
        selectedTask = selectedTask,
        eventCostType = eventCostType,
        dueDate = dueDate,
        showCatDialog = showCatDialog,
        showStatusDialog = showStatusDialog,
        showPayDialog = showPayDialog,
        showCardDialog = showCardDialog,
        showProjDialog = showProjDialog,
        showEventDialog = showEventDialog,
        showTaskDialog = showTaskDialog,
        showEventCostDialog = showEventCostDialog,
        showDatePicker = showDatePicker,
        showDeleteConfirm = showDeleteConfirm,
        showDiscardConfirm = showDiscardConfirm,
        onSelectCategory = { categoryId = it },
        onDismissCat = { showCatDialog = false },
        onSelectStatus = { status = it },
        onDismissStatus = { showStatusDialog = false },
        onSelectPayment = {
            paymentMethod = it
            paymentMethodError = null
        },
        onDismissPay = { showPayDialog = false },
        onSelectCard = { creditCardId = it },
        onDismissCard = { showCardDialog = false },
        onSelectProject = { projectId = it },
        onDismissProj = { showProjDialog = false },
        onSelectEvent = {
            eventId = it
            if (it == null) eventCostType = null
        },
        onDismissEvent = { showEventDialog = false },
        onSelectTask = { taskId = it },
        onDismissTask = { showTaskDialog = false },
        onSelectEventCostType = { eventCostType = it },
        onDismissEventCost = { showEventCostDialog = false },
        onSelectDate = { dueDate = it },
        onDismissDate = { showDatePicker = false },
        onConfirmDelete = { id ->
            showDeleteConfirm = false
            onDelete(id)
        },
        onDismissDelete = { showDeleteConfirm = false },
        onConfirmDiscard = {
            showDiscardConfirm = false
            onDismiss()
        },
        onContinueEditing = { showDiscardConfirm = false }
    )
}
