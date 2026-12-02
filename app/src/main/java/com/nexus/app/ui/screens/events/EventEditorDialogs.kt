package com.nexus.app.ui.screens.events

import androidx.compose.runtime.Composable
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTimePickerDialog
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.screens.editors.RecurringScopeConfirmDialogs
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun EventEditorDialogs(
    existingEvent: EventWithDetails?,
    categories: List<CategoryEntity>,
    selectedCategoryId: String?,
    onSelectCategoryId: (String?) -> Unit,
    showCategoryDialog: Boolean,
    onDismissCategoryDialog: () -> Unit,
    eventStatus: EventLifecycleStatus,
    onSelectEventStatus: (EventLifecycleStatus) -> Unit,
    showLifecycleDialog: Boolean,
    onDismissLifecycleDialog: () -> Unit,
    ticketStatus: TicketStatus,
    onSelectTicketStatus: (TicketStatus) -> Unit,
    showTicketStatusDialog: Boolean,
    onDismissTicketStatusDialog: () -> Unit,
    paymentMethod: PaymentMethod,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    showPaymentDialog: Boolean,
    onDismissPaymentDialog: () -> Unit,
    creditCards: List<CreditCardEntity>,
    creditCardId: String?,
    onSelectCreditCardId: (String?) -> Unit,
    showCardDialog: Boolean,
    onDismissCardDialog: () -> Unit,
    pickTarget: String?,
    onClearPickTarget: () -> Unit,
    startDate: LocalDate,
    onStartDateSelected: (LocalDate) -> Unit,
    endDate: LocalDate,
    onEndDateSelected: (LocalDate) -> Unit,
    startTime: LocalTime,
    onStartTimeSelected: (LocalTime) -> Unit,
    endTime: LocalTime,
    onEndTimeSelected: (LocalTime) -> Unit,
    ticketDueDate: LocalDate?,
    onTicketDueDateSelected: (LocalDate) -> Unit,
    showRecStartDatePicker: Boolean,
    onDismissRecStartDatePicker: () -> Unit,
    recurrenceStartDate: LocalDate,
    onRecurrenceStartDateSelected: (LocalDate) -> Unit,
    showRecEndDatePicker: Boolean,
    onDismissRecEndDatePicker: () -> Unit,
    recurrenceEndDate: LocalDate?,
    onRecurrenceEndDateSelected: (LocalDate) -> Unit,
    hasActiveRecurrence: Boolean,
    recurrenceFrequency: TaskRecurrenceFrequency?,
    linkedAppointmentsCount: Int,
    showDeleteConfirm: Boolean,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: (RecurringEditScope) -> Unit,
    pendingScopeSaveAction: ((RecurringEditScope) -> Unit)?,
    onClearPendingScopeSave: () -> Unit,
    pendingRuleChangeConfirmAction: (() -> Unit)?,
    onClearPendingRuleChange: () -> Unit,
    showDiscardConfirm: Boolean,
    onDismissDiscardConfirm: () -> Unit,
    onConfirmDiscard: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val ev = existingEvent?.event

    if (showCategoryDialog) {
        val options: List<CategoryEntity?> = listOf(null) + categories
        val selected = categories.firstOrNull { it.id == selectedCategoryId }
        NexusSelectionDialog(
            title = "Categoria do evento",
            options = options,
            selected = selected,
            labelOf = { it?.name ?: "Sem categoria" },
            dotColorOf = { cat -> cat?.let { parseHexColorOrDefault(it.colorHex, palette.highlight) } },
            onSelect = { onSelectCategoryId(it?.id) },
            onDismiss = onDismissCategoryDialog
        )
    }

    if (showLifecycleDialog) {
        NexusSelectionDialog(
            title = "Situação do evento",
            options = EventLifecycleStatus.entries.toList(),
            selected = eventStatus,
            labelOf = { it.label },
            onSelect = onSelectEventStatus,
            onDismiss = onDismissLifecycleDialog
        )
    }

    if (showTicketStatusDialog) {
        NexusSelectionDialog(
            title = "Situação do ingresso",
            options = TicketStatus.entries.toList(),
            selected = ticketStatus,
            labelOf = { it.label },
            onSelect = onSelectTicketStatus,
            onDismiss = onDismissTicketStatusDialog
        )
    }

    if (showPaymentDialog) {
        NexusSelectionDialog(
            title = "Forma de pagamento",
            options = PaymentMethod.entries.toList(),
            selected = paymentMethod,
            labelOf = { it.label },
            onSelect = onSelectPaymentMethod,
            onDismiss = onDismissPaymentDialog
        )
    }

    if (showCardDialog) {
        val options: List<CreditCardEntity?> = listOf(null) + creditCards
        val selected = creditCards.firstOrNull { it.id == creditCardId }
        NexusSelectionDialog(
            title = "Cartão de crédito",
            options = options,
            selected = selected,
            labelOf = { it?.name ?: "Nenhum" },
            onSelect = { onSelectCreditCardId(it?.id) },
            onDismiss = onDismissCardDialog
        )
    }

    when (pickTarget) {
        "startDate" -> NexusDatePickerDialog(
            initialDate = startDate,
            onDateSelected = onStartDateSelected,
            onDismiss = onClearPickTarget
        )
        "endDate" -> NexusDatePickerDialog(
            initialDate = endDate,
            onDateSelected = onEndDateSelected,
            onDismiss = onClearPickTarget
        )
        "startTime" -> NexusTimePickerDialog(
            initialTime = startTime,
            onTimeSelected = onStartTimeSelected,
            onDismiss = onClearPickTarget
        )
        "endTime" -> NexusTimePickerDialog(
            initialTime = endTime,
            onTimeSelected = onEndTimeSelected,
            onDismiss = onClearPickTarget
        )
        "ticketDueDate" -> NexusDatePickerDialog(
            initialDate = ticketDueDate ?: startDate,
            onDateSelected = onTicketDueDateSelected,
            onDismiss = onClearPickTarget
        )
    }

    if (showRecStartDatePicker) {
        NexusDatePickerDialog(
            initialDate = recurrenceStartDate,
            onDateSelected = onRecurrenceStartDateSelected,
            onDismiss = onDismissRecStartDatePicker
        )
    }

    if (showRecEndDatePicker) {
        NexusDatePickerDialog(
            initialDate = recurrenceEndDate ?: recurrenceStartDate.plusMonths(1),
            onDateSelected = onRecurrenceEndDateSelected,
            onDismiss = onDismissRecEndDatePicker
        )
    }

    val linkedTasksCount = existingEvent?.linkedTasks?.size ?: 0
    val linkedTxCount = existingEvent?.linkedTransactions?.size ?: 0
    val singleDeleteMessage = ev?.let {
        buildString {
            append("O evento \"${it.name}\" será excluído")
            val children = buildList {
                if (linkedTasksCount > 0) add("$linkedTasksCount tarefa(s)")
                if (linkedAppointmentsCount > 0) add("$linkedAppointmentsCount compromisso(s)")
                if (linkedTxCount > 0) add("$linkedTxCount lançamento(s) extra(s)")
            }
            if (children.isNotEmpty()) {
                append(" e ${children.joinToString(", ")} vinculados serão mantidos sem vínculo.")
            } else {
                append(" e eventuais registros vinculados serão mantidos sem vínculo.")
            }
        }
    }.orEmpty()
    val recurringDeleteMessage = ev?.let {
        "\"${it.name}\" faz parte de uma série recorrente. Você pode remover apenas esta ocorrência ou encerrar toda a série (ocorrências já comparecidas ou com ingresso quitado são preservadas sem vínculo)."
    }.orEmpty()

    RecurringScopeConfirmDialogs(
        entityTitle = ev?.name,
        hasActiveRecurrence = hasActiveRecurrence,
        recurrenceFrequency = recurrenceFrequency,
        deleteTitle = "Excluir evento?",
        deleteRecurringTitle = "Excluir evento recorrente?",
        deleteSingleMessage = singleDeleteMessage,
        deleteRecurringMessage = recurringDeleteMessage,
        updateRecurringTitle = "Atualizar evento recorrente",
        showDeleteConfirm = showDeleteConfirm,
        onDismissDeleteConfirm = onDismissDeleteConfirm,
        onConfirmDelete = onConfirmDelete,
        pendingScopeSaveAction = pendingScopeSaveAction,
        onClearPendingScopeSave = onClearPendingScopeSave,
        pendingRuleChangeConfirmAction = pendingRuleChangeConfirmAction,
        onClearPendingRuleChange = onClearPendingRuleChange
    )

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = onConfirmDiscard,
            onContinueEditing = onDismissDiscardConfirm
        )
    }
}
