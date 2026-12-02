package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTimePickerDialog
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.LocalTime

internal data class TaskEditorInitialState(
    val title: String,
    val description: String,
    val notes: String,
    val projectId: String?,
    val categoryId: String?,
    val eventId: String?,
    val goalId: String?,
    val priority: TaskPriority,
    val status: TaskStatus,
    val dueDate: LocalDate?,
    val hasDueTime: Boolean,
    val dueTime: LocalTime,
    val subtasks: List<Triple<String?, String, Boolean>>,
    val reminderMinutes: Int?,
    val recFrequency: TaskRecurrenceFrequency?,
    val customIntervalText: String,
    val weekdaysMask: Int,
    val recStartDate: LocalDate,
    val recEndDate: LocalDate?,
    val maxOccurrencesText: String,
    val recEndMode: String,
    val hasActiveRecurrence: Boolean
)

internal fun buildTaskEditorInitialState(
    task: TaskEntity?,
    activeRecurrence: TaskRecurrenceEntity?,
    existingTask: TaskWithDetails?,
    initialEventId: String?,
    existingReminder: ReminderEntity?
): TaskEditorInitialState {
    val initialDueDate = task?.dueAt?.let { DateTimeUtils.toLocalDate(it) }
    val initialDueTime = if (task?.dueAt != null && task.hasDueTime) {
        DateTimeUtils.epochToLocalTime(task.dueAt)
    } else {
        LocalTime.of(9, 0)
    }
    val initialRecStartDate = RecurrenceEngine.parseLocalDateOrNull(activeRecurrence?.startDateIso)
        ?: initialDueDate
        ?: DateTimeUtils.todayLocalDate()
    val initialRecEndDate = RecurrenceEngine.parseLocalDateOrNull(activeRecurrence?.endDateIso)
    val initialRecEndMode = when {
        initialRecEndDate != null -> "DATE"
        activeRecurrence?.maxOccurrences != null && activeRecurrence.maxOccurrences > 0 -> "COUNT"
        else -> "NONE"
    }
    return TaskEditorInitialState(
        title = task?.title ?: "",
        description = task?.description ?: "",
        notes = task?.notes ?: "",
        projectId = task?.projectId,
        categoryId = task?.categoryId,
        eventId = task?.eventId ?: initialEventId,
        goalId = task?.goalId,
        priority = task?.priority ?: TaskPriority.NORMAL,
        status = task?.status ?: TaskStatus.NOT_STARTED,
        dueDate = initialDueDate,
        hasDueTime = task?.hasDueTime ?: false,
        dueTime = initialDueTime,
        subtasks = existingTask?.subtasks?.map { Triple(it.id as String?, it.title, it.isCompleted) }.orEmpty(),
        reminderMinutes = ReminderRules.resolveEditorReminderMinutes(existingReminder),
        recFrequency = activeRecurrence?.frequency,
        customIntervalText = (activeRecurrence?.customIntervalDays?.coerceAtLeast(1) ?: 2).toString(),
        weekdaysMask = activeRecurrence?.weekdaysMask ?: 0,
        recStartDate = initialRecStartDate,
        recEndDate = initialRecEndDate,
        maxOccurrencesText = activeRecurrence?.maxOccurrences?.takeIf { it > 0 }?.toString() ?: "",
        recEndMode = initialRecEndMode,
        hasActiveRecurrence = activeRecurrence != null
    )
}

internal fun hasTaskChecklistStructureChanged(
    initialSubtasks: List<Triple<String?, String, Boolean>>,
    draftSubtasks: List<Triple<String?, String, Boolean>>,
    newSubtaskText: String
): Boolean {
    val initSignature = initialSubtasks.map { it.second.trim() }
    val currentSignature = draftSubtasks.map { it.second.trim() } +
        listOfNotNull(newSubtaskText.trim().takeIf { it.isNotEmpty() })
    return currentSignature != initSignature
}

internal fun hasTaskChecklistDraftChanges(
    initialSubtasks: List<Triple<String?, String, Boolean>>,
    draftSubtasks: List<Triple<String?, String, Boolean>>,
    newSubtaskText: String
): Boolean = draftSubtasks != initialSubtasks || newSubtaskText.isNotBlank()

@Composable
internal fun TaskLinkedExpensesCard(
    linkedTransactions: List<TransactionEntity>,
    totalExpenseCents: Long,
    onRegisterExpenseClick: () -> Unit,
    onOpenTransaction: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (linkedTransactions.isEmpty()) "Gastos da tarefa"
                    else "Gasto: ${DateTimeUtils.formatBrl(totalExpenseCents)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = if (linkedTransactions.isEmpty()) {
                        "Opcional — vincule despesas feitas para esta tarefa."
                    } else {
                        "${linkedTransactions.size} lançamento(s) vinculado(s)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
            NexusSecondaryButton(
                text = "Registrar gasto",
                leadingIcon = Icons.Outlined.ReceiptLong,
                onClick = onRegisterExpenseClick
            )
        }
        if (linkedTransactions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            linkedTransactions.forEach { linkedTx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onOpenTransaction(linkedTx.id) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = linkedTx.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${linkedTx.paymentMethod.label} · ${linkedTx.status.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = DateTimeUtils.formatBrl(linkedTx.amountCents),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.info
                    )
                }
            }
        }
    }
}

@Composable
internal fun TaskScopeConfirmDialogs(
    task: TaskEntity?,
    hasActiveRecurrence: Boolean,
    linkedTransactionsCount: Int,
    recurrenceFrequency: TaskRecurrenceFrequency?,
    showDeleteConfirm: Boolean,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: (RecurringEditScope) -> Unit,
    pendingScopeSaveAction: ((RecurringEditScope) -> Unit)?,
    onClearPendingScopeSave: () -> Unit,
    pendingRuleChangeConfirmAction: (() -> Unit)?,
    onClearPendingRuleChange: () -> Unit
) {
    val deleteSingleMessage = if (task != null && linkedTransactionsCount > 0) {
        "A tarefa \"${task.title}\" e suas subtarefas serão removidas permanentemente. Os $linkedTransactionsCount lançamento(s) financeiro(s) vinculado(s) serão mantidos sem vínculo."
    } else if (task != null) {
        "A tarefa \"${task.title}\" e suas subtarefas serão removidas permanentemente."
    } else {
        ""
    }
    val deleteRecurringMessage = if (task != null && linkedTransactionsCount > 0) {
        "\"${task.title}\" faz parte de uma série recorrente. Você pode remover só esta ocorrência ou toda a série (os $linkedTransactionsCount lançamento(s) vinculado(s) serão mantidos sem vínculo)."
    } else if (task != null) {
        "\"${task.title}\" faz parte de uma série recorrente. Deseja remover apenas esta ocorrência ou encerrar toda a série?"
    } else {
        ""
    }
    RecurringScopeConfirmDialogs(
        entityTitle = task?.title,
        hasActiveRecurrence = hasActiveRecurrence,
        recurrenceFrequency = recurrenceFrequency,
        deleteTitle = "Excluir tarefa?",
        deleteRecurringTitle = "Excluir tarefa recorrente?",
        deleteSingleMessage = deleteSingleMessage,
        deleteRecurringMessage = deleteRecurringMessage,
        updateRecurringTitle = "Atualizar tarefa recorrente",
        showDeleteConfirm = showDeleteConfirm,
        onDismissDeleteConfirm = onDismissDeleteConfirm,
        onConfirmDelete = onConfirmDelete,
        pendingScopeSaveAction = pendingScopeSaveAction,
        onClearPendingScopeSave = onClearPendingScopeSave,
        pendingRuleChangeConfirmAction = pendingRuleChangeConfirmAction,
        onClearPendingRuleChange = onClearPendingRuleChange
    )
}

@Composable
internal fun TaskEditorDialogs(
    task: TaskEntity?,
    hasActiveRecurrence: Boolean,
    linkedTransactionsCount: Int,
    recurrenceFrequency: TaskRecurrenceFrequency?,
    projects: List<ProjectWithProgress>,
    selectedProjectId: String?,
    onSelectProjectId: (String?) -> Unit,
    showProjectDialog: Boolean,
    onDismissProjectDialog: () -> Unit,
    categories: List<CategoryEntity>,
    selectedCategoryId: String?,
    onSelectCategoryId: (String?) -> Unit,
    showCategoryDialog: Boolean,
    onDismissCategoryDialog: () -> Unit,
    events: List<EventWithDetails>,
    selectedEventId: String?,
    onSelectEventId: (String?) -> Unit,
    showEventDialog: Boolean,
    onDismissEventDialog: () -> Unit,
    goals: List<PersonalGoalWithDetails>,
    selectedGoalId: String?,
    onSelectGoalId: (String?) -> Unit,
    showGoalDialog: Boolean,
    onDismissGoalDialog: () -> Unit,
    priority: TaskPriority,
    onSelectPriority: (TaskPriority) -> Unit,
    showPriorityDialog: Boolean,
    onDismissPriorityDialog: () -> Unit,
    status: TaskStatus,
    onSelectStatus: (TaskStatus) -> Unit,
    showStatusDialog: Boolean,
    onDismissStatusDialog: () -> Unit,
    showDatePicker: Boolean,
    onDismissDatePicker: () -> Unit,
    dueDate: LocalDate?,
    onDueDateSelected: (LocalDate) -> Unit,
    showTimePicker: Boolean,
    onDismissTimePicker: () -> Unit,
    dueTime: LocalTime,
    onDueTimeSelected: (LocalTime) -> Unit,
    showRecStartDatePicker: Boolean,
    onDismissRecStartDatePicker: () -> Unit,
    recurrenceStartDate: LocalDate,
    onRecurrenceStartDateSelected: (LocalDate) -> Unit,
    showRecEndDatePicker: Boolean,
    onDismissRecEndDatePicker: () -> Unit,
    recurrenceEndDate: LocalDate?,
    onRecurrenceEndDateSelected: (LocalDate) -> Unit,
    showDeleteConfirm: Boolean,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: (RecurringEditScope) -> Unit,
    pendingScopeSaveAction: ((RecurringEditScope) -> Unit)?,
    onClearPendingScopeSave: () -> Unit,
    pendingRuleChangeConfirmAction: (() -> Unit)?,
    onClearPendingRuleChange: () -> Unit,
    showDiscardConfirm: Boolean,
    onDismissDiscardConfirm: () -> Unit,
    onConfirmDiscard: () -> Unit,
    showSaveForExpenseConfirm: Boolean,
    onDismissSaveForExpenseConfirm: () -> Unit,
    onConfirmSaveForExpense: () -> Unit
) {
    val palette = LocalNexusPalette.current

    if (showPriorityDialog) {
        NexusSelectionDialog(
            title = "Prioridade",
            options = TaskPriority.entries,
            selected = priority,
            labelOf = { it.label },
            onSelect = onSelectPriority,
            onDismiss = onDismissPriorityDialog
        )
    }

    if (showStatusDialog) {
        NexusSelectionDialog(
            title = "Status da tarefa",
            options = TaskStatus.entries,
            selected = status,
            labelOf = { it.label },
            onSelect = onSelectStatus,
            onDismiss = onDismissStatusDialog
        )
    }

    if (showProjectDialog) {
        NexusSelectionDialog(
            title = "Projeto",
            options = listOf<String?>(null) + projects.map { it.project.id },
            selected = selectedProjectId,
            labelOf = { id -> projects.firstOrNull { it.project.id == id }?.project?.name ?: "Sem projeto" },
            onSelect = onSelectProjectId,
            onDismiss = onDismissProjectDialog
        )
    }

    if (showCategoryDialog) {
        NexusSelectionDialog(
            title = "Categoria",
            options = listOf<String?>(null) + categories.map { it.id },
            selected = selectedCategoryId,
            labelOf = { id -> categories.firstOrNull { it.id == id }?.name ?: "Sem categoria" },
            dotColorOf = { id ->
                categories.firstOrNull { it.id == id }?.colorHex?.let {
                    parseHexColorOrDefault(it, palette.highlight)
                }
            },
            onSelect = onSelectCategoryId,
            onDismiss = onDismissCategoryDialog
        )
    }

    if (showEventDialog) {
        NexusSelectionDialog(
            title = "Vincular evento",
            options = listOf<String?>(null) + events.map { it.event.id },
            selected = selectedEventId,
            labelOf = { id -> events.firstOrNull { it.event.id == id }?.event?.name ?: "Sem evento" },
            onSelect = onSelectEventId,
            onDismiss = onDismissEventDialog
        )
    }

    if (showGoalDialog) {
        NexusSelectionDialog(
            title = "Vincular objetivo pessoal",
            options = listOf<String?>(null) + goals.map { it.goal.id },
            selected = selectedGoalId,
            labelOf = { id -> goals.firstOrNull { it.goal.id == id }?.goal?.title ?: "Sem objetivo pessoal" },
            onSelect = onSelectGoalId,
            onDismiss = onDismissGoalDialog
        )
    }

    if (showDatePicker) {
        NexusDatePickerDialog(
            initialDate = dueDate ?: DateTimeUtils.todayLocalDate(),
            onDateSelected = onDueDateSelected,
            onDismiss = onDismissDatePicker
        )
    }

    if (showTimePicker) {
        NexusTimePickerDialog(
            initialTime = dueTime,
            onTimeSelected = onDueTimeSelected,
            onDismiss = onDismissTimePicker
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

    TaskScopeConfirmDialogs(
        task = task,
        hasActiveRecurrence = hasActiveRecurrence,
        linkedTransactionsCount = linkedTransactionsCount,
        recurrenceFrequency = recurrenceFrequency,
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

    if (showSaveForExpenseConfirm) {
        NexusDialog(
            title = "Salvar tarefa para vincular gasto?",
            onDismiss = onDismissSaveForExpenseConfirm,
            icon = Icons.Outlined.ReceiptLong,
            iconTint = palette.highlight,
            dismissLabel = "Continuar editando",
            confirmLabel = "Salvar e registrar gasto",
            onConfirm = onConfirmSaveForExpense
        ) {
            Text(
                text = if (task == null) {
                    "Para registrar uma despesa vinculada, a nova tarefa será salva primeiro."
                } else {
                    "Há alterações não salvas nesta tarefa. Deseja salvar a tarefa antes de abrir o lançamento?"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
    }
}
