package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.components.NexusCollapsibleSection
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    existingTask: TaskWithDetails?,
    initialEventId: String? = null,
    existingReminder: ReminderEntity? = null,
    defaultReminderMinutes: Int = 30,
    projects: List<ProjectWithProgress>,
    categories: List<CategoryEntity>,
    events: List<EventWithDetails>,
    goals: List<PersonalGoalWithDetails> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        description: String,
        projectId: String?,
        categoryId: String?,
        eventId: String?,
        goalId: String?,
        priority: TaskPriority,
        status: TaskStatus,
        dueAt: Long?,
        hasDueTime: Boolean,
        notes: String,
        subtaskDrafts: List<Triple<String?, String, Boolean>>,
        reminderMinutesBefore: Int?,
        recurrenceDraft: TaskRecurrenceDraft?,
        recurringEditScope: RecurringEditScope
    ) -> Unit,
    onToggleComplete: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onRegisterExpense: (
        taskId: String?,
        title: String,
        description: String,
        projectId: String?,
        categoryId: String?,
        eventId: String?,
        goalId: String?,
        priority: TaskPriority,
        status: TaskStatus,
        dueAt: Long?,
        hasDueTime: Boolean,
        notes: String,
        subtaskDrafts: List<Triple<String?, String, Boolean>>,
        reminderMinutesBefore: Int?,
        recurrenceDraft: TaskRecurrenceDraft?,
        recurringEditScope: RecurringEditScope
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onOpenTransaction: (String) -> Unit = {},
    onDelete: (String, RecurringEditScope) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val task = existingTask?.task
    val activeRecurrence = existingTask?.recurrence?.takeIf { it.isActive }
    val taskKey: String? = task?.id
    val activeRecurrenceId: String? = activeRecurrence?.id
    val activeRecurrenceUpdatedAt: Long? = activeRecurrence?.updatedAt
    val reminderKey: String? = existingReminder?.id
    val reminderMinutesKey: Int? = existingReminder?.minutesBefore
    val reminderStatusKey: Any? = existingReminder?.status

    val init = remember(
        taskKey,
        activeRecurrenceId,
        activeRecurrenceUpdatedAt,
        initialEventId,
        reminderKey,
        reminderMinutesKey,
        reminderStatusKey
    ) {
        buildTaskEditorInitialState(
            task = task,
            activeRecurrence = activeRecurrence,
            existingTask = existingTask,
            initialEventId = initialEventId,
            existingReminder = existingReminder
        )
    }

    var title by remember(taskKey) { mutableStateOf(init.title) }
    var description by remember(taskKey) { mutableStateOf(init.description) }
    var notes by remember(taskKey) { mutableStateOf(init.notes) }
    var projectId by remember(taskKey) { mutableStateOf(init.projectId) }
    var categoryId by remember(taskKey) { mutableStateOf(init.categoryId) }
    var eventId by remember(taskKey, initialEventId) { mutableStateOf(init.eventId) }
    var goalId by remember(taskKey) { mutableStateOf(init.goalId) }
    var priority by remember(taskKey) { mutableStateOf(init.priority) }
    var status by remember(taskKey) { mutableStateOf(init.status) }

    var dueDate by remember(taskKey) { mutableStateOf(init.dueDate) }
    var hasDueTime by remember(taskKey) { mutableStateOf(init.hasDueTime) }
    var dueTime by remember(taskKey) { mutableStateOf(init.dueTime) }

    var checklistInitialized by remember(taskKey) { mutableStateOf(false) }
    var initialChecklistSnapshot by remember(taskKey) {
        mutableStateOf(init.subtasks)
    }
    val draftSubtasks = remember(taskKey) {
        mutableStateListOf<Triple<String?, String, Boolean>>().apply {
            addAll(init.subtasks)
        }
    }
    var newSubtaskText by remember(taskKey) { mutableStateOf("") }

    LaunchedEffect(taskKey, existingTask?.subtasks) {
        val mapped = existingTask?.subtasks
            ?.sortedBy { it.sortOrder }
            ?.map { Triple<String?, String, Boolean>(it.id, it.title, it.isCompleted) }
            .orEmpty()
        val userEditedChecklist = hasTaskChecklistDraftChanges(
            initialSubtasks = initialChecklistSnapshot,
            draftSubtasks = draftSubtasks.toList(),
            newSubtaskText = newSubtaskText
        )
        if (!checklistInitialized || (!userEditedChecklist && mapped != initialChecklistSnapshot)) {
            initialChecklistSnapshot = mapped
            draftSubtasks.clear()
            draftSubtasks.addAll(mapped)
            checklistInitialized = true
        }
    }

    var recurrenceFrequency by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.recFrequency)
    }
    var customIntervalDaysText by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.customIntervalText)
    }
    var weekdaysMask by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.weekdaysMask)
    }
    var recurrenceStartDate by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.recStartDate)
    }
    var recurrenceStartCustomized by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.hasActiveRecurrence)
    }
    var recurrenceEndMode by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.recEndMode)
    }
    var recurrenceEndDate by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.recEndDate)
    }
    var maxOccurrencesText by remember(taskKey, activeRecurrenceId, activeRecurrenceUpdatedAt) {
        mutableStateOf(init.maxOccurrencesText)
    }
    var showMoreDetails by remember(taskKey, activeRecurrenceId) {
        mutableStateOf(init.hasActiveRecurrence)
    }
    var showClassificationSection by remember(taskKey, initialEventId) {
        mutableStateOf(
            task != null ||
                init.projectId != null ||
                init.categoryId != null ||
                init.eventId != null ||
                init.goalId != null ||
                init.priority != TaskPriority.NORMAL
        )
    }
    var showExtrasSection by remember(taskKey, activeRecurrenceId) {
        mutableStateOf(
            init.description.isNotBlank() ||
                init.notes.isNotBlank() ||
                init.subtasks.isNotEmpty() ||
                init.hasActiveRecurrence ||
                (existingTask?.linkedTransactions?.isNotEmpty() == true)
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showRecStartDatePicker by remember { mutableStateOf(false) }
    var showRecEndDatePicker by remember { mutableStateOf(false) }
    var showProjectDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showPriorityDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var showRecurrenceFreqDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showSaveForExpenseConfirm by remember { mutableStateOf(false) }
    var pendingScopeSaveAction by remember { mutableStateOf<((RecurringEditScope) -> Unit)?>(null) }
    var pendingRuleChangeConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var titleError by remember { mutableStateOf(false) }
    var reminderMinutesBefore by remember(taskKey, reminderKey) {
        mutableStateOf(init.reminderMinutes)
    }
    var reminderModified by remember(taskKey, reminderKey) { mutableStateOf(false) }

    val recurrenceRuleChanged = recurrenceFrequency != init.recFrequency ||
        (recurrenceFrequency == TaskRecurrenceFrequency.CUSTOM_DAYS &&
            customIntervalDaysText.trim() != init.customIntervalText) ||
        (recurrenceFrequency == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS &&
            weekdaysMask != init.weekdaysMask) ||
        (recurrenceFrequency != null && (
            recurrenceStartDate != init.recStartDate ||
                recurrenceEndMode != init.recEndMode ||
                (recurrenceEndMode == "DATE" && recurrenceEndDate != init.recEndDate) ||
                (recurrenceEndMode == "COUNT" && maxOccurrencesText.trim() != init.maxOccurrencesText)
            ))

    val checklistStructureChanged = hasTaskChecklistStructureChanged(
        initialSubtasks = initialChecklistSnapshot,
        draftSubtasks = draftSubtasks.toList(),
        newSubtaskText = newSubtaskText
    )

    val templateFieldsChanged = title != init.title ||
        description != init.description ||
        notes != init.notes ||
        projectId != init.projectId ||
        categoryId != init.categoryId ||
        eventId != init.eventId ||
        goalId != init.goalId ||
        priority != init.priority ||
        dueDate != init.dueDate ||
        hasDueTime != init.hasDueTime ||
        (hasDueTime && dueTime != init.dueTime) ||
        reminderModified ||
        checklistStructureChanged

    val hasUnsavedChanges = templateFieldsChanged ||
        status != init.status ||
        hasTaskChecklistDraftChanges(
            initialSubtasks = initialChecklistSnapshot,
            draftSubtasks = draftSubtasks.toList(),
            newSubtaskText = newSubtaskText
        ) ||
        recurrenceRuleChanged

    fun buildRecurrenceDraft(): TaskRecurrenceDraft? = buildTaskRecurrenceDraft(
        recurrenceFrequency = recurrenceFrequency,
        customIntervalDaysText = customIntervalDaysText,
        weekdaysMask = weekdaysMask,
        recurrenceStartDate = recurrenceStartDate,
        recurrenceEndMode = recurrenceEndMode,
        recurrenceEndDate = recurrenceEndDate,
        maxOccurrencesText = maxOccurrencesText
    )

    fun buildDueEpoch(): Long? = dueDate?.let { date ->
        val time = if (hasDueTime) dueTime else LocalTime.of(23, 59)
        DateTimeUtils.localDateTimeToEpoch(date, time)
    }

    fun buildFinalSubtasks(): List<Triple<String?, String, Boolean>> =
        buildFinalChecklistDrafts(draftSubtasks, newSubtaskText)

    fun dispatchSaveWithScopeHandling(executeSave: (RecurringEditScope) -> Unit) {
        if (activeRecurrence == null) {
            executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
        } else if (recurrenceRuleChanged) {
            pendingRuleChangeConfirmAction = { executeSave(RecurringEditScope.ENTIRE_SERIES) }
        } else if (templateFieldsChanged) {
            pendingScopeSaveAction = executeSave
        } else {
            executeSave(RecurringEditScope.THIS_OCCURRENCE_ONLY)
        }
    }

    fun submitWithScope(
        target: (
            String?, String, String, String?, String?, String?, String?,
            TaskPriority, TaskStatus, Long?, Boolean, String,
            List<Triple<String?, String, Boolean>>, Int?, TaskRecurrenceDraft?, RecurringEditScope
        ) -> Unit
    ) {
        val dueEpoch = buildDueEpoch()
        val finalSubtasks = buildFinalSubtasks()
        val recDraft = buildRecurrenceDraft()
        val reminderArg = if (reminderModified) (reminderMinutesBefore ?: defaultReminderMinutes) else null
        dispatchSaveWithScopeHandling { editScope ->
            target(
                task?.id, title, description, projectId, categoryId, eventId, goalId,
                priority, status, dueEpoch, hasDueTime, notes,
                finalSubtasks, reminderArg, recDraft, editScope
            )
        }
    }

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
        title = if (task == null) "Nova tarefa" else "Detalhes da tarefa",
        subtitle = task?.let {
            buildString {
                append("Criada em ${DateTimeUtils.formatDateTime(it.createdAt)}")
                it.completedAt?.let { done ->
                    append(" · Concluída em ${DateTimeUtils.formatDateTime(done)}")
                }
            }
        },
        onDismiss = requestDismiss,
        sheetState = sheetState,
        headerAction = if (task != null) {
            {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Excluir tarefa",
                        tint = palette.danger
                    )
                }
            }
        } else {
            null
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (task != null) {
                    NexusSecondaryButton(
                        text = if (task.status == TaskStatus.COMPLETED) "Reabrir" else "Concluir",
                        onClick = {
                            onToggleComplete(task.id)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                NexusPrimaryButton(
                    text = "Salvar",
                    onClick = {
                        if (title.isBlank()) {
                            titleError = true
                            return@NexusPrimaryButton
                        }
                        submitWithScope(onSave)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        NexusTextField(
            value = title,
            onValueChange = {
                title = it
                if (it.isNotBlank()) titleError = false
            },
            label = "Título *",
            errorText = if (titleError) "Informe o título da tarefa." else null,
            singleLine = true
        )

        TaskWhenAndReminderCard(
            dueDate = dueDate,
            hasDueTime = hasDueTime,
            dueTime = dueTime,
            reminderMinutesBefore = reminderMinutesBefore,
            onClearDate = {
                dueDate = null
                hasDueTime = false
            },
            onOpenDatePicker = { showDatePicker = true },
            onToggleDueTime = { checked ->
                hasDueTime = checked
                if (checked) showTimePicker = true
            },
            onOpenTimePicker = { showTimePicker = true },
            onSelectReminderMinutes = {
                reminderMinutesBefore = it
                reminderModified = true
            }
        )

        val classificationSummary = buildList {
            add(priority.label)
            if (status != TaskStatus.NOT_STARTED) add(status.label)
            projects.firstOrNull { it.project.id == projectId }?.project?.name?.let { add(it) }
            categories.firstOrNull { it.id == categoryId }?.name?.let { add(it) }
            events.firstOrNull { it.event.id == eventId }?.event?.name?.let { add(it) }
            goals.firstOrNull { it.goal.id == goalId }?.goal?.title?.let { add(it) }
        }.joinToString(" · ")

        NexusCollapsibleSection(
            title = "Classificação e vínculos",
            summary = classificationSummary,
            expanded = showClassificationSection,
            onToggle = { showClassificationSection = !showClassificationSection }
        ) {
            TaskClassificationFields(
                priority = priority,
                status = status,
                projects = projects,
                selectedProjectId = projectId,
                categories = categories,
                selectedCategoryId = categoryId,
                events = events,
                selectedEventId = eventId,
                goals = goals,
                selectedGoalId = goalId,
                onOpenPriorityDialog = { showPriorityDialog = true },
                onOpenStatusDialog = { showStatusDialog = true },
                onOpenProjectDialog = { showProjectDialog = true },
                onOpenCategoryDialog = { showCategoryDialog = true },
                onOpenEventDialog = { showEventDialog = true },
                onOpenEvent = onOpenEvent,
                onOpenGoalDialog = { showGoalDialog = true }
            )
        }

        val extrasSummary = buildList {
            if (draftSubtasks.isNotEmpty()) add("${draftSubtasks.size} subtarefa(s)")
            if (recurrenceFrequency != null) add("Recorrente")
            if (description.isNotBlank()) add("Com descrição")
            if (notes.isNotBlank()) add("Com notas")
            val expenseCount = existingTask?.linkedTransactions?.size ?: 0
            if (expenseCount > 0) add("$expenseCount despesa(s)")
        }.ifEmpty { listOf("Descrição, subtarefas, repetição, despesas e notas") }.joinToString(" · ")

        NexusCollapsibleSection(
            title = "Mais detalhes e checklist",
            summary = extrasSummary,
            expanded = showExtrasSection,
            onToggle = { showExtrasSection = !showExtrasSection }
        ) {
            NexusTextField(
                value = description,
                onValueChange = { description = it },
                label = "Descrição",
                singleLine = false,
                minLines = 2,
                maxLines = 4
            )

            TaskChecklistSectionCard(
                draftSubtasks = draftSubtasks,
                newSubtaskText = newSubtaskText,
                onNewSubtaskTextChange = { newSubtaskText = it }
            )

            TaskRecurrenceSectionCard(
                showMoreDetails = showMoreDetails,
                onToggleMoreDetails = { showMoreDetails = !showMoreDetails },
                recurrenceFrequency = recurrenceFrequency,
                showRecurrenceFreqDropdown = showRecurrenceFreqDialog,
                onToggleRecurrenceFreqDropdown = { showRecurrenceFreqDialog = it },
                onSelectRecurrenceFrequency = { freq ->
                    recurrenceFrequency = freq
                    if (freq != null) {
                        if (!recurrenceStartCustomized) {
                            recurrenceStartDate = dueDate ?: DateTimeUtils.todayLocalDate()
                        }
                        if (freq == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS && weekdaysMask == 0) {
                            val anchor = dueDate ?: recurrenceStartDate
                            weekdaysMask = RecurrenceEngine.weekdayBit(anchor.dayOfWeek)
                        }
                    }
                },
                customIntervalDaysText = customIntervalDaysText,
                onCustomIntervalChange = { customIntervalDaysText = it },
                weekdaysMask = weekdaysMask,
                onWeekdaysMaskChange = { weekdaysMask = it },
                recurrenceStartDate = recurrenceStartDate,
                onPickRecurrenceStartDate = { showRecStartDatePicker = true },
                recurrenceEndMode = recurrenceEndMode,
                onSelectRecurrenceEndMode = { modeKey ->
                    recurrenceEndMode = modeKey
                    if (modeKey == "DATE" && recurrenceEndDate == null) {
                        recurrenceEndDate = recurrenceStartDate.plusMonths(1)
                    } else if (modeKey == "COUNT" && maxOccurrencesText.isBlank()) {
                        maxOccurrencesText = "5"
                    }
                },
                recurrenceEndDate = recurrenceEndDate,
                onPickRecurrenceEndDate = { showRecEndDatePicker = true },
                maxOccurrencesText = maxOccurrencesText,
                onMaxOccurrencesChange = { maxOccurrencesText = it }
            )

            TaskLinkedExpensesCard(
                linkedTransactions = existingTask?.linkedTransactions.orEmpty(),
                totalExpenseCents = existingTask?.totalExpenseCents ?: 0L,
                onRegisterExpenseClick = {
                    if (title.isBlank()) {
                        titleError = true
                        return@TaskLinkedExpensesCard
                    }
                    if (task == null || hasUnsavedChanges) {
                        showSaveForExpenseConfirm = true
                        return@TaskLinkedExpensesCard
                    }
                    onRegisterExpense(
                        task.id, title, description, projectId, categoryId, eventId, goalId,
                        priority, status, buildDueEpoch(), hasDueTime, notes,
                        buildFinalSubtasks(), null, buildRecurrenceDraft(), RecurringEditScope.THIS_OCCURRENCE_ONLY
                    )
                },
                onOpenTransaction = onOpenTransaction
            )

            NexusTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Observações",
                singleLine = false,
                minLines = 2,
                maxLines = 4
            )
        }
    }

    TaskEditorDialogs(
        task = task,
        hasActiveRecurrence = activeRecurrence != null,
        linkedTransactionsCount = existingTask?.linkedTransactions?.size ?: 0,
        recurrenceFrequency = recurrenceFrequency,
        projects = projects,
        selectedProjectId = projectId,
        onSelectProjectId = { projectId = it },
        showProjectDialog = showProjectDialog,
        onDismissProjectDialog = { showProjectDialog = false },
        categories = categories,
        selectedCategoryId = categoryId,
        onSelectCategoryId = { categoryId = it },
        showCategoryDialog = showCategoryDialog,
        onDismissCategoryDialog = { showCategoryDialog = false },
        events = events,
        selectedEventId = eventId,
        onSelectEventId = { eventId = it },
        showEventDialog = showEventDialog,
        onDismissEventDialog = { showEventDialog = false },
        goals = goals,
        selectedGoalId = goalId,
        onSelectGoalId = { goalId = it },
        showGoalDialog = showGoalDialog,
        onDismissGoalDialog = { showGoalDialog = false },
        priority = priority,
        onSelectPriority = { priority = it },
        showPriorityDialog = showPriorityDialog,
        onDismissPriorityDialog = { showPriorityDialog = false },
        status = status,
        onSelectStatus = { status = it },
        showStatusDialog = showStatusDialog,
        onDismissStatusDialog = { showStatusDialog = false },
        showDatePicker = showDatePicker,
        onDismissDatePicker = { showDatePicker = false },
        dueDate = dueDate,
        onDueDateSelected = { picked ->
            dueDate = picked
            if (!recurrenceStartCustomized) {
                recurrenceStartDate = picked
            }
        },
        showTimePicker = showTimePicker,
        onDismissTimePicker = { showTimePicker = false },
        dueTime = dueTime,
        onDueTimeSelected = { dueTime = it },
        showRecStartDatePicker = showRecStartDatePicker,
        onDismissRecStartDatePicker = { showRecStartDatePicker = false },
        recurrenceStartDate = recurrenceStartDate,
        onRecurrenceStartDateSelected = { picked ->
            recurrenceStartDate = picked
            recurrenceStartCustomized = true
        },
        showRecEndDatePicker = showRecEndDatePicker,
        onDismissRecEndDatePicker = { showRecEndDatePicker = false },
        recurrenceEndDate = recurrenceEndDate,
        onRecurrenceEndDateSelected = { picked ->
            recurrenceEndDate = if (picked.isBefore(recurrenceStartDate)) recurrenceStartDate else picked
        },
        showDeleteConfirm = showDeleteConfirm,
        onDismissDeleteConfirm = { showDeleteConfirm = false },
        onConfirmDelete = { deleteScope ->
            showDeleteConfirm = false
            task?.let { onDelete(it.id, deleteScope) }
        },
        pendingScopeSaveAction = pendingScopeSaveAction,
        onClearPendingScopeSave = { pendingScopeSaveAction = null },
        pendingRuleChangeConfirmAction = pendingRuleChangeConfirmAction,
        onClearPendingRuleChange = { pendingRuleChangeConfirmAction = null },
        showDiscardConfirm = showDiscardConfirm,
        onDismissDiscardConfirm = { showDiscardConfirm = false },
        onConfirmDiscard = {
            showDiscardConfirm = false
            onDismiss()
        },
        showSaveForExpenseConfirm = showSaveForExpenseConfirm,
        onDismissSaveForExpenseConfirm = { showSaveForExpenseConfirm = false },
        onConfirmSaveForExpense = {
            showSaveForExpenseConfirm = false
            submitWithScope(onRegisterExpense)
        }
    )
}
