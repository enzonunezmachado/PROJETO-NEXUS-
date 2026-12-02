package com.nexus.app.ui.screens.finance.editors

import androidx.compose.runtime.Composable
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
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

internal data class TransactionEditorInitialState(
    val type: TransactionType,
    val description: String,
    val amountInput: String,
    val categoryId: String?,
    val status: FinancialStatus,
    val paymentMethod: PaymentMethod?,
    val dueDate: LocalDate,
    val projectId: String?,
    val eventId: String?,
    val taskId: String?,
    val eventCostType: EventCostType?,
    val creditCardId: String?,
    val notes: String,
    val reminderMinutes: Int?
)

internal fun buildTransactionEditorInitialState(
    tx: TransactionEntity?,
    initialType: TransactionType,
    initialEventId: String?,
    initialTaskId: String?,
    initialDescription: String?,
    initialCategoryId: String?,
    requireExplicitPaymentMethod: Boolean,
    existingReminder: ReminderEntity?
): TransactionEditorInitialState {
    val today = DateTimeUtils.todayLocalDate()
    return TransactionEditorInitialState(
        type = tx?.type ?: initialType,
        description = tx?.description ?: initialDescription.orEmpty(),
        amountInput = tx?.let { DateTimeUtils.centsToInputString(it.amountCents) } ?: "",
        categoryId = tx?.categoryId ?: initialCategoryId,
        status = tx?.status ?: FinancialStatus.PENDING,
        paymentMethod = tx?.paymentMethod ?: if (requireExplicitPaymentMethod) null else PaymentMethod.PIX,
        dueDate = tx?.dueAt?.let { DateTimeUtils.toLocalDate(it) } ?: today,
        projectId = tx?.projectId,
        eventId = tx?.eventId ?: initialEventId,
        taskId = tx?.taskId ?: initialTaskId,
        eventCostType = tx?.eventCostType,
        creditCardId = tx?.creditCardId,
        notes = tx?.notes ?: "",
        reminderMinutes = ReminderRules.resolveEditorReminderMinutes(existingReminder)
    )
}

@Composable
internal fun TransactionEditorDialogs(
    tx: TransactionEntity?,
    categories: List<CategoryEntity>,
    selectedCategory: CategoryEntity?,
    status: FinancialStatus,
    paymentMethod: PaymentMethod?,
    creditCards: List<CreditCardEntity>,
    selectedCard: CreditCardEntity?,
    projects: List<ProjectWithProgress>,
    selectedProject: ProjectWithProgress?,
    events: List<EventWithDetails>,
    selectedEvent: EventWithDetails?,
    tasks: List<TaskWithDetails>,
    selectedTask: TaskWithDetails?,
    eventCostType: EventCostType?,
    dueDate: LocalDate,
    showCatDialog: Boolean,
    showStatusDialog: Boolean,
    showPayDialog: Boolean,
    showCardDialog: Boolean,
    showProjDialog: Boolean,
    showEventDialog: Boolean,
    showTaskDialog: Boolean,
    showEventCostDialog: Boolean,
    showDatePicker: Boolean,
    showDeleteConfirm: Boolean,
    showDiscardConfirm: Boolean,
    onSelectCategory: (String?) -> Unit,
    onDismissCat: () -> Unit,
    onSelectStatus: (FinancialStatus) -> Unit,
    onDismissStatus: () -> Unit,
    onSelectPayment: (PaymentMethod) -> Unit,
    onDismissPay: () -> Unit,
    onSelectCard: (String?) -> Unit,
    onDismissCard: () -> Unit,
    onSelectProject: (String?) -> Unit,
    onDismissProj: () -> Unit,
    onSelectEvent: (String?) -> Unit,
    onDismissEvent: () -> Unit,
    onSelectTask: (String?) -> Unit,
    onDismissTask: () -> Unit,
    onSelectEventCostType: (EventCostType?) -> Unit,
    onDismissEventCost: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onDismissDate: () -> Unit,
    onConfirmDelete: (String) -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onContinueEditing: () -> Unit
) {
    val palette = LocalNexusPalette.current

    if (showCatDialog) {
        NexusSelectionDialog<CategoryEntity?>(
            title = "Selecionar categoria",
            options = listOf(null) + categories,
            selected = selectedCategory,
            labelOf = { it?.name ?: "Sem categoria" },
            dotColorOf = { cat -> cat?.let { parseHexColorOrDefault(it.colorHex, palette.textSecondary) } },
            onSelect = { onSelectCategory(it?.id) },
            onDismiss = onDismissCat
        )
    }

    if (showStatusDialog) {
        NexusSelectionDialog(
            title = "Situação do lançamento",
            options = FinancialStatus.entries.toList(),
            selected = status,
            labelOf = { it.label },
            onSelect = onSelectStatus,
            onDismiss = onDismissStatus
        )
    }

    if (showPayDialog) {
        NexusSelectionDialog(
            title = "Forma de pagamento",
            options = PaymentMethod.entries.toList(),
            selected = paymentMethod,
            labelOf = { it.label },
            onSelect = onSelectPayment,
            onDismiss = onDismissPay
        )
    }

    if (showCardDialog) {
        NexusSelectionDialog<CreditCardEntity?>(
            title = "Cartão de crédito",
            options = listOf(null) + creditCards,
            selected = selectedCard,
            labelOf = { it?.name ?: "Nenhum" },
            onSelect = { onSelectCard(it?.id) },
            onDismiss = onDismissCard
        )
    }

    if (showProjDialog) {
        NexusSelectionDialog<ProjectWithProgress?>(
            title = "Projeto vinculado",
            options = listOf(null) + projects,
            selected = selectedProject,
            labelOf = { it?.project?.name ?: "Sem projeto" },
            onSelect = { onSelectProject(it?.project?.id) },
            onDismiss = onDismissProj
        )
    }

    if (showEventDialog) {
        NexusSelectionDialog<EventWithDetails?>(
            title = "Evento vinculado",
            options = listOf(null) + events,
            selected = selectedEvent,
            labelOf = { it?.event?.name ?: "Sem evento" },
            onSelect = { onSelectEvent(it?.event?.id) },
            onDismiss = onDismissEvent
        )
    }

    if (showTaskDialog) {
        NexusSelectionDialog<TaskWithDetails?>(
            title = "Tarefa vinculada",
            options = listOf(null) + tasks,
            selected = selectedTask,
            labelOf = { it?.task?.title ?: "Sem tarefa vinculada" },
            onSelect = { onSelectTask(it?.task?.id) },
            onDismiss = onDismissTask
        )
    }

    if (showEventCostDialog) {
        NexusSelectionDialog<EventCostType?>(
            title = "Tipo de custo no evento",
            options = listOf(null) + EventCostType.entries,
            selected = eventCostType,
            labelOf = { it?.label ?: "Não especificado" },
            onSelect = onSelectEventCostType,
            onDismiss = onDismissEventCost
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = dueDate,
            onDateSelected = onSelectDate,
            onDismiss = onDismissDate
        )
    }

    if (showDeleteConfirm && tx != null) {
        ConfirmDangerDialog(
            title = "Excluir lançamento?",
            message = "Remover \"${tx.description}\" (${DateTimeUtils.formatBrl(tx.amountCents)})?",
            onConfirm = { onConfirmDelete(tx.id) },
            onDismiss = onDismissDelete
        )
    }

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = onConfirmDiscard,
            onContinueEditing = onContinueEditing
        )
    }
}
