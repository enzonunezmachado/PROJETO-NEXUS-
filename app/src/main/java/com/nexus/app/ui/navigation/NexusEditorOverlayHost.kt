package com.nexus.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.ui.AgendaFilterState
import com.nexus.app.ui.NexusViewModel
import com.nexus.app.ui.screens.editors.AppointmentEditorSheet
import com.nexus.app.ui.screens.editors.ProjectEditorSheet
import com.nexus.app.ui.screens.editors.QuickAddChooserSheet
import com.nexus.app.ui.screens.editors.TaskEditorSheet
import com.nexus.app.ui.screens.events.EventEditorSheet
import com.nexus.app.ui.screens.finance.editors.BudgetEditorDialog
import com.nexus.app.ui.screens.finance.editors.CreditCardEditorSheet
import com.nexus.app.ui.screens.finance.editors.DeclaredBalanceDialog
import com.nexus.app.ui.screens.finance.editors.FinancialGoalEditorDialog
import com.nexus.app.ui.screens.finance.editors.InstallmentPurchaseEditorSheet
import com.nexus.app.ui.screens.finance.editors.LoanEditorSheet
import com.nexus.app.ui.screens.finance.editors.LoanPaymentDialog
import com.nexus.app.ui.screens.finance.editors.RecurringRuleEditorSheet
import com.nexus.app.ui.screens.finance.editors.TransactionEditorSheet
import com.nexus.app.ui.screens.planning.PersonalGoalEditorSheet
import kotlinx.coroutines.flow.flowOf

@Composable
internal fun NexusEditorOverlayHost(
    activeEditor: ActiveEditor,
    viewModel: NexusViewModel,
    settings: SettingsEntity,
    routineSettings: RoutineAssistantSettingsEntity,
    agendaFilter: AgendaFilterState,
    categories: List<CategoryEntity>,
    allTasks: List<TaskWithDetails>,
    allProjects: List<ProjectWithProgress>,
    allEvents: List<EventWithDetails>,
    allTransactions: List<TransactionWithDetails>,
    allPersonalGoals: List<PersonalGoalWithDetails>,
    cardsWithStatements: List<CardWithStatements>,
    taskRecurrences: List<TaskRecurrenceEntity>,
    reminders: List<ReminderEntity>,
    loadedAppointment: AppointmentEntity?,
    loadedAppointmentRecurrence: TaskRecurrenceEntity?,
    loadedEventFallback: EventEntity?,
    loadedEventRecurrence: TaskRecurrenceEntity?,
    onSetActiveEditor: (ActiveEditor) -> Unit,
    onDirtyStateChange: (Boolean) -> Unit,
    onOpenTaskEditor: (String?, String?) -> Unit,
    onOpenAppointmentEditor: (String?) -> Unit,
    onOpenEventEditor: (String?) -> Unit,
    onOpenTransactionDetail: (String) -> Unit,
    onOpenCrmLeads: () -> Unit = {}
) {
    val closeEditor = { onSetActiveEditor(ActiveEditor.None) }

    when (val editor = activeEditor) {
        ActiveEditor.None -> Unit
        ActiveEditor.QuickAddChooser -> QuickAddChooserSheet(
            onDismiss = closeEditor,
            onSelectNewTask = { onOpenTaskEditor(null, null) },
            onSelectNewAppointment = { onOpenAppointmentEditor(null) },
            onSelectNewProject = { onSetActiveEditor(ActiveEditor.ProjectEditor(null)) },
            onSelectNewEvent = { onOpenEventEditor(null) },
            onSelectNewTransaction = {
                onSetActiveEditor(ActiveEditor.TransactionEditor(null, initialType = TransactionType.EXPENSE))
            },
            onSelectNewGoal = { onSetActiveEditor(ActiveEditor.PersonalGoalEditor(null)) },
            onSelectCrmLeads = {
                closeEditor()
                onOpenCrmLeads()
            }
        )
        is ActiveEditor.TaskEditor -> {
            val existing = editor.taskId?.let { id -> allTasks.firstOrNull { it.task.id == id } }
            val existingReminder = editor.taskId?.let { id ->
                reminders.firstOrNull {
                    it.sourceType == ReminderSourceType.TASK &&
                        it.sourceId == id &&
                        it.category == ReminderCategory.SCHEDULE
                }
            }
            TaskEditorSheet(
                existingTask = existing,
                initialEventId = editor.initialEventId,
                existingReminder = existingReminder,
                defaultReminderMinutes = routineSettings.defaultTaskReminderMinutes,
                projects = allProjects,
                categories = categories,
                events = allEvents,
                goals = allPersonalGoals,
                onDismiss = closeEditor,
                onSave = { id, title, desc, projId, catId, evId, goalId, prio, st, dueAt, hasTime, notes, subs, reminderMins, recDraft, editScope ->
                    viewModel.saveTask(
                        id = id, title = title, description = desc, projectId = projId,
                        categoryId = catId, eventId = evId, goalId = goalId, priority = prio,
                        status = st, dueAt = dueAt, hasDueTime = hasTime, notes = notes,
                        subtaskDrafts = subs, reminderMinutesBefore = reminderMins,
                        recurrenceDraft = recDraft, recurringEditScope = editScope,
                        onSaved = { closeEditor() }
                    )
                },
                onToggleComplete = viewModel::toggleTaskCompletion,
                onOpenEvent = onOpenEventEditor,
                onRegisterExpense = { id, title, desc, projId, catId, evId, goalId, prio, st, dueAt, hasTime, notes, subs, reminderMins, recDraft, editScope ->
                    viewModel.saveTask(
                        id = id, title = title, description = desc, projectId = projId,
                        categoryId = catId, eventId = evId, goalId = goalId, priority = prio,
                        status = st, dueAt = dueAt, hasDueTime = hasTime, notes = notes,
                        subtaskDrafts = subs, reminderMinutesBefore = reminderMins,
                        recurrenceDraft = recDraft, recurringEditScope = editScope,
                        onSaved = { savedTaskId ->
                            onSetActiveEditor(
                                ActiveEditor.TransactionEditor(
                                    transactionId = null,
                                    initialType = TransactionType.EXPENSE,
                                    initialEventId = evId,
                                    initialTaskId = savedTaskId,
                                    initialDescription = title.trim(),
                                    initialCategoryId = viewModel.suggestExpenseCategoryIdForTask(catId),
                                    requireExplicitPaymentMethod = true
                                )
                            )
                        }
                    )
                },
                onOpenTransaction = { txId ->
                    closeEditor()
                    onOpenTransactionDetail(txId)
                },
                onDelete = { taskId, deleteScope ->
                    viewModel.deleteTask(taskId, scope = deleteScope) { closeEditor() }
                },
                onDirtyStateChange = onDirtyStateChange
            )
        }
        is ActiveEditor.AppointmentEditor -> {
            val apptIdForChecklist = loadedAppointment?.id ?: editor.appointmentId
            val appointmentChecklist by remember(apptIdForChecklist) {
                apptIdForChecklist?.let { viewModel.observeAppointmentChecklist(it) } ?: flowOf(emptyList())
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            val existingReminder = editor.appointmentId?.let { id ->
                reminders.firstOrNull {
                    it.sourceType == ReminderSourceType.APPOINTMENT &&
                        it.sourceId == id &&
                        it.category == ReminderCategory.SCHEDULE
                }
            }
            val activeAppointmentRecurrence = loadedAppointmentRecurrence
                ?: loadedAppointment?.recurrenceId?.let { recId ->
                    taskRecurrences.firstOrNull { it.id == recId }
                }
            AppointmentEditorSheet(
                existingAppointment = loadedAppointment,
                existingRecurrence = activeAppointmentRecurrence,
                existingChecklistItems = appointmentChecklist,
                categories = categories,
                events = allEvents,
                initialDate = agendaFilter.selectedDate,
                existingReminder = existingReminder,
                defaultReminderMinutes = routineSettings.defaultAppointmentReminderMinutes,
                onDismiss = closeEditor,
                onSave = { id, title, desc, catId, evId, startAt, endAt, isAllDay, location, link, reminderMins, recDraft, editScope, checklistDrafts ->
                    viewModel.saveAppointment(
                        id = id, title = title, description = desc, categoryId = catId,
                        eventId = evId, startAt = startAt, endAt = endAt, isAllDay = isAllDay,
                        location = location, link = link, reminderMinutesBefore = reminderMins,
                        recurrenceDraft = recDraft, recurringEditScope = editScope,
                        checklistDrafts = checklistDrafts, onSaved = { closeEditor() }
                    )
                },
                onDelete = { apptId, deleteScope ->
                    viewModel.deleteAppointment(apptId, scope = deleteScope) { closeEditor() }
                },
                onError = viewModel::logUiError,
                onDirtyStateChange = onDirtyStateChange
            )
        }
        is ActiveEditor.ProjectEditor -> {
            val existing = editor.projectId?.let { id -> allProjects.firstOrNull { it.project.id == id } }
            ProjectEditorSheet(
                existingProject = existing,
                goals = allPersonalGoals,
                countLinkedTasks = viewModel::countTasksInProject,
                onDismiss = closeEditor,
                onSave = { id, name, desc, deadline, status, prio, goalId ->
                    viewModel.saveProject(
                        id = id, name = name, description = desc, deadlineAt = deadline,
                        status = status, priority = prio, goalId = goalId, onSaved = { closeEditor() }
                    )
                },
                onDelete = { projectId ->
                    viewModel.deleteProject(projectId) { closeEditor() }
                },
                onDirtyStateChange = onDirtyStateChange
            )
        }
        is ActiveEditor.EventEditor -> {
            val existing = editor.eventId?.let { id ->
                allEvents.firstOrNull { it.event.id == id }
                    ?: loadedEventFallback?.takeIf { it.id == id }?.let { ev ->
                        EventWithDetails(
                            event = ev,
                            category = ev.categoryId?.let { cId -> categories.firstOrNull { it.id == cId } },
                            creditCard = ev.creditCardId?.let { cardId ->
                                cardsWithStatements.firstOrNull { it.card.id == cardId }?.card
                            },
                            linkedTasks = emptyList(),
                            linkedTransactions = emptyList()
                        )
                    }
            }
            val activeEventRecurrence = loadedEventRecurrence
                ?: existing?.event?.recurrenceId?.let { recId ->
                    taskRecurrences.firstOrNull { it.id == recId }
                }
            val existingReminder = editor.eventId?.let { id ->
                reminders.firstOrNull {
                    it.sourceType == ReminderSourceType.EVENT &&
                        it.sourceId == id &&
                        it.category == ReminderCategory.SCHEDULE
                }
            }
            val eventIdForChecklist = existing?.event?.id ?: editor.eventId
            val eventChecklist by remember(eventIdForChecklist) {
                eventIdForChecklist?.let { viewModel.observeEventChecklist(it) } ?: flowOf(emptyList())
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            EventEditorSheet(
                existingEvent = existing,
                existingRecurrence = activeEventRecurrence,
                existingChecklistItems = eventChecklist,
                categories = categories,
                creditCards = cardsWithStatements.map { it.card },
                existingReminder = existingReminder,
                defaultReminderMinutes = routineSettings.defaultEventReminderMinutes,
                countLinkedAppointments = viewModel::countAppointmentsForEvent,
                onDismiss = closeEditor,
                onSave = { id, name, desc, catId, startAt, endAt, allDay, officialUrl, ticketUrl, locName, addr, city, st, notes, evStatus, tStatus, tPrice, tQty, tFees, tPurchaseDate, tDueDate, payMethod, cardId, instCount, reminderMins, recDraft, editScope, checklistDrafts ->
                    viewModel.saveEvent(
                        id = id, name = name, description = desc, categoryId = catId,
                        startAt = startAt, endAt = endAt, isAllDay = allDay,
                        officialLink = officialUrl, ticketLink = ticketUrl,
                        locationName = locName, address = addr, city = city, state = st,
                        notes = notes, eventStatus = evStatus, ticketStatus = tStatus,
                        ticketPriceCents = tPrice, ticketQuantity = tQty, ticketFeesCents = tFees,
                        ticketPurchaseDate = tPurchaseDate, ticketDueDate = tDueDate,
                        paymentMethod = payMethod, creditCardId = cardId,
                        installmentsCount = instCount, reminderMinutesBefore = reminderMins,
                        recurrenceDraft = recDraft, recurringEditScope = editScope,
                        checklistDrafts = checklistDrafts, onSaved = { closeEditor() }
                    )
                },
                onDelete = { eventId, deleteScope ->
                    viewModel.deleteEvent(eventId, scope = deleteScope) { closeEditor() }
                },
                onAddLinkedTask = { evId -> onOpenTaskEditor(null, evId) },
                onOpenTask = { taskId -> onOpenTaskEditor(taskId, null) },
                onAddAdditionalExpense = { evId ->
                    onSetActiveEditor(
                        ActiveEditor.TransactionEditor(
                            transactionId = null,
                            initialType = TransactionType.EXPENSE,
                            initialEventId = evId
                        )
                    )
                },
                onOpenTransaction = { txId ->
                    closeEditor()
                    onOpenTransactionDetail(txId)
                },
                onError = viewModel::logUiError,
                onDirtyStateChange = onDirtyStateChange
            )
        }
        is ActiveEditor.TransactionEditor -> {
            val existing = editor.transactionId?.let { id ->
                allTransactions.firstOrNull { it.transaction.id == id }
            }
            val existingReminder = editor.transactionId?.let { id ->
                reminders.firstOrNull {
                    it.sourceType == ReminderSourceType.TRANSACTION &&
                        it.sourceId == id &&
                        it.category == ReminderCategory.FINANCIAL
                }
            }
            TransactionEditorSheet(
                existing = existing,
                initialType = editor.initialType,
                initialEventId = editor.initialEventId,
                initialTaskId = editor.initialTaskId,
                initialDescription = editor.initialDescription,
                initialCategoryId = editor.initialCategoryId,
                requireExplicitPaymentMethod = editor.requireExplicitPaymentMethod,
                existingReminder = existingReminder,
                defaultReminderMinutes = routineSettings.defaultFinanceReminderMinutes,
                categories = categories,
                projects = allProjects,
                events = allEvents,
                tasks = allTasks,
                creditCards = cardsWithStatements.map { it.card },
                existingTransactions = allTransactions.map { it.transaction },
                onDismiss = closeEditor,
                onSave = { id, type, desc, amount, catId, st, payMethod, occurredAt, dueAt, settledAt, projId, evId, taskId, evCostType, cardId, notes, reminderMins ->
                    viewModel.saveTransaction(
                        id = id, type = type, description = desc, amountCents = amount,
                        categoryId = catId, status = st, paymentMethod = payMethod,
                        occurredAt = occurredAt, dueAt = dueAt, settledAt = settledAt,
                        projectId = projId, eventId = evId, taskId = taskId,
                        eventCostType = evCostType, creditCardId = cardId, notes = notes,
                        reminderMinutesBefore = reminderMins, onSaved = { closeEditor() }
                    )
                },
                onDelete = { txId -> viewModel.deleteTransaction(txId) { closeEditor() } },
                onDirtyStateChange = onDirtyStateChange
            )
        }
        is ActiveEditor.CreditCardEditor -> CreditCardEditorSheet(
            existing = editor.card,
            onDismiss = closeEditor,
            onSave = { id, name, inst, totalLimit, availLimit, closing, due, notes ->
                viewModel.saveCreditCard(
                    id = id, name = name, institution = inst,
                    totalLimitCents = totalLimit, availableLimitCents = availLimit,
                    closingDay = closing, dueDay = due, notes = notes, onSaved = closeEditor
                )
            },
            onDelete = { cardId ->
                viewModel.deleteCreditCard(cardId)
                closeEditor()
            },
            onDirtyStateChange = onDirtyStateChange
        )
        ActiveEditor.InstallmentEditor -> InstallmentPurchaseEditorSheet(
            creditCards = cardsWithStatements.map { it.card },
            categories = categories,
            onDismiss = closeEditor,
            onSave = { desc, totalCents, count, firstDue, cardId, catId, notes ->
                viewModel.createInstallmentPurchase(
                    description = desc, totalAmountCents = totalCents,
                    installmentsCount = count, firstDueDate = firstDue,
                    creditCardId = cardId, categoryId = catId, notes = notes, onSaved = closeEditor
                )
            },
            onDirtyStateChange = onDirtyStateChange
        )
        ActiveEditor.RecurringEditor -> RecurringRuleEditorSheet(
            categories = categories,
            creditCards = cardsWithStatements.map { it.card },
            onDismiss = closeEditor,
            onSave = { title, type, amount, catId, payMethod, cardId, freq, customDays, startDate, maxOcc, notes ->
                viewModel.saveRecurringRule(
                    title = title, type = type, amountCents = amount, categoryId = catId,
                    paymentMethod = payMethod, creditCardId = cardId, frequency = freq,
                    customIntervalDays = customDays, startDate = startDate,
                    maxOccurrences = maxOcc, notes = notes, onSaved = closeEditor
                )
            },
            onDirtyStateChange = onDirtyStateChange
        )
        is ActiveEditor.LoanEditor -> LoanEditorSheet(
            existing = editor.loan,
            onDismiss = closeEditor,
            onSave = { id, creditor, orig, contr, totalInst, instAmount, paidInst, nextDue, remBal, finalDate, notes ->
                viewModel.saveLoan(
                    id = id, creditor = creditor, originalAmountCents = orig,
                    contractedAmountCents = contr, installmentsTotal = totalInst,
                    installmentAmountCents = instAmount, paidInstallments = paidInst,
                    nextDueAt = nextDue, remainingBalanceCents = remBal,
                    finalDateAt = finalDate, notes = notes, onSaved = closeEditor
                )
            },
            onDirtyStateChange = onDirtyStateChange
        )
        is ActiveEditor.LoanPayment -> LoanPaymentDialog(
            loan = editor.loan,
            onDismiss = closeEditor,
            onConfirm = { newBalance ->
                viewModel.registerLoanInstallmentPaid(editor.loan, newBalance)
                closeEditor()
            },
            onDirtyStateChange = onDirtyStateChange
        )
        ActiveEditor.DeclaredBalance -> DeclaredBalanceDialog(
            currentBalanceCents = settings.declaredBalanceCents,
            onDismiss = closeEditor,
            onSave = { newBalance ->
                viewModel.updateDeclaredBalance(newBalance)
                closeEditor()
            },
            onDirtyStateChange = onDirtyStateChange
        )
        is ActiveEditor.BudgetEditor -> BudgetEditorDialog(
            categories = categories,
            initialCategoryId = editor.categoryId,
            initialLimitCents = editor.limitCents,
            onDismiss = closeEditor,
            onSave = { catId, limitCents ->
                viewModel.saveBudget(catId, limitCents, onSaved = closeEditor)
            },
            onDirtyStateChange = onDirtyStateChange
        )
        is ActiveEditor.FinancialGoalEditor -> FinancialGoalEditorDialog(
            existing = editor.goal,
            onDismiss = closeEditor,
            onSave = { id, name, target, current, deadlineAt, notes ->
                viewModel.saveFinancialGoal(
                    id = id, name = name, targetAmountCents = target,
                    currentAmountCents = current, deadlineAt = deadlineAt,
                    categoryId = editor.goal?.categoryId, notes = notes, onSaved = closeEditor
                )
            },
            onDirtyStateChange = onDirtyStateChange
        )
        is ActiveEditor.PersonalGoalEditor -> {
            val existingGoal = editor.goalId?.let { id ->
                allPersonalGoals.firstOrNull { it.goal.id == id }?.goal
            }
            PersonalGoalEditorSheet(
                existing = existingGoal,
                categories = categories,
                onDismiss = closeEditor,
                onSave = { id, title, desc, catId, targetAt, status, mode, manualPct, notes ->
                    viewModel.savePersonalGoal(
                        id = id, title = title, description = desc, categoryId = catId,
                        targetDateAt = targetAt, status = status, progressMode = mode,
                        manualProgressPercent = manualPct, notes = notes, onSaved = { closeEditor() }
                    )
                },
                onDirtyStateChange = onDirtyStateChange
            )
        }
    }
}
