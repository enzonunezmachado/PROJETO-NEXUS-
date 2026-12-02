package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.backup.BackupManager
import com.nexus.app.data.backup.BackupValidationResult
import com.nexus.app.data.backup.MergeSummary
import com.nexus.app.data.backup.NexusBackupPayload
import com.nexus.app.data.backup.RestoreSummary
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.data.inbox.InboxIngestionPort
import com.nexus.app.data.ingestion.RoomStructuredInputGateway
import com.nexus.app.data.ingestion.StructuredBatchPreview
import com.nexus.app.data.ingestion.StructuredBatchResult
import com.nexus.app.data.ingestion.StructuredInputEnvelope
import com.nexus.app.data.ingestion.StructuredInputProcessor
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DailyQuoteSelection
import com.nexus.app.domain.model.DashboardBlockConfig
import com.nexus.app.domain.model.DashboardBlockType
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.DatabaseTableCounts
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FactoryResetExternalState
import com.nexus.app.domain.model.FactoryResetSummary
import com.nexus.app.domain.model.FinanceSummary
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GlobalSearchResults
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskDistributionSummary
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import com.nexus.app.notifications.NexusNotificationScheduler
import com.nexus.app.widgets.AllWidgetSnapshots
import com.nexus.app.widgets.FinanceWidgetSnapshot
import com.nexus.app.widgets.MyDayWidgetSnapshot
import com.nexus.app.widgets.MyTasksWidgetSnapshot
import com.nexus.app.widgets.NexusSummaryWidgetSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.YearMonth

class NexusRepository(
    database: NexusDatabase,
    backupManager: BackupManager,
    notificationScheduler: NexusNotificationScheduler? = null,
    onDataChanged: (suspend () -> Unit)? = null
) : InboxIngestionPort {

    private val core = RepositoryCore(database, notificationScheduler, onDataChanged)
    private val queries = RepositoryQueryObservers(database, core)
    private val dashboardAndSearch = RepositoryDashboardAndSearchObservers(database, queries)
    private val routineAndBriefing = RepositoryRoutineAndBriefingObservers(database, core, queries)
    private val syncPrimitives = RepositorySyncPrimitives(database, core)
    private val reminderCoordinator = RepositoryReminderCoordinator(database, core, syncPrimitives)

    private val settingsAndProjects = RepositorySettingsAndProjectsDelegate(database, core)
    private val personalizationAndGoals = RepositoryPersonalizationAndGoalsDelegate(database, core)
    private val tasks = RepositoryTasksDelegate(database, core, syncPrimitives)
    private val appointments = RepositoryAppointmentsDelegate(database, core, syncPrimitives, reminderCoordinator)
    private val events = RepositoryEventsDelegate(database, core, syncPrimitives, reminderCoordinator)
    private val scheduleChecklists = RepositoryScheduleChecklistDelegate(
        database = database,
        core = core,
        materializeAppointment = appointments::openOrMaterializeRecurringAppointmentOccurrence,
        materializeEvent = events::openOrMaterializeRecurringEventOccurrence
    )
    private val transactionsAndCards = RepositoryTransactionsAndCardsDelegate(database, core, syncPrimitives)
    private val recurringFinanceAndBudgets = RepositoryRecurringFinanceAndBudgetsDelegate(database, core, syncPrimitives)
    private val backupAndIngestion = RepositoryBackupAndIngestionDelegate(
        database = database,
        core = core,
        backupManager = backupManager,
        reminderCoordinator = reminderCoordinator,
        structuredInputProcessor = StructuredInputProcessor(RoomStructuredInputGateway(database))
    )
    private val routineActions = RepositoryRoutineActionsDelegate(
        database = database,
        core = core,
        syncPrimitives = syncPrimitives,
        reminderCoordinator = reminderCoordinator,
        generateAllUpcomingRecurringOccurrences = recurringFinanceAndBudgets::generateAllUpcomingRecurringOccurrences
    )
    private val widgets = RepositoryWidgetsDelegate(database, core, syncPrimitives)

    // --- Consultas reativas e leituras ---

    fun observeSettings(): Flow<SettingsEntity> = queries.observeSettings()
    fun observePersonalizationSettings(): Flow<PersonalizationSettingsEntity> = queries.observePersonalizationSettings()
    fun observeQuotes(): Flow<List<QuoteEntity>> = queries.observeQuotes()
    fun observePersonalGoalsWithDetails(): Flow<List<PersonalGoalWithDetails>> = queries.observePersonalGoalsWithDetails()
    fun observeCategories(): Flow<List<CategoryEntity>> = queries.observeCategories()
    fun observeProjectsWithProgress(): Flow<List<ProjectWithProgress>> = queries.observeProjectsWithProgress()
    fun observeTasksWithDetails(): Flow<List<TaskWithDetails>> = queries.observeTasksWithDetails()
    fun observeTaskRecurrences(): Flow<List<TaskRecurrenceEntity>> = queries.observeTaskRecurrences()
    suspend fun getTaskRecurrenceById(id: String): TaskRecurrenceEntity? = queries.getTaskRecurrenceById(id)
    suspend fun getEventById(id: String): EventEntity? = queries.getEventById(id)
    fun observeTransactionsWithDetails(): Flow<List<TransactionWithDetails>> = queries.observeTransactionsWithDetails()
    fun observeEventsWithDetails(): Flow<List<EventWithDetails>> = queries.observeEventsWithDetails()
    fun observeCardsWithStatements(): Flow<List<CardWithStatements>> = queries.observeCardsWithStatements()
    fun observeInstallmentPurchases(): Flow<List<InstallmentPurchaseWithItems>> = queries.observeInstallmentPurchases()
    fun observeRecurringRules(): Flow<List<RecurringRuleEntity>> = queries.observeRecurringRules()
    fun observeLoans(): Flow<List<LoanEntity>> = queries.observeLoans()
    fun observeBudgetProgress(yearMonth: String = currentYearMonth()): Flow<List<BudgetProgress>> =
        queries.observeBudgetProgress(yearMonth)
    fun observeFinancialGoals(): Flow<List<FinancialGoalEntity>> = queries.observeFinancialGoals()
    fun observeAuditHistory(): Flow<List<AuditHistoryEntity>> = queries.observeAuditHistory()
    fun observeInboxImportLogs(): Flow<List<AuditHistoryEntity>> = queries.observeInboxImportLogs()
    fun observeMonthlyFinanceDashboard(monthFlow: Flow<YearMonth>): Flow<MonthlyFinanceDashboardData> =
        queries.observeMonthlyFinanceDashboard(monthFlow)
    fun observeFinanceSummary(): Flow<FinanceSummary> = queries.observeFinanceSummary()
    fun observeAgendaSources(): Flow<AgendaSources> = queries.observeAgendaSources()
    fun observeAgendaOccurrences(
        filtersFlow: Flow<AgendaFilters>,
        windowFlow: Flow<DateRange?> = flowOf(null)
    ): Flow<List<AgendaOccurrence>> = queries.observeAgendaOccurrences(filtersFlow, windowFlow)
    fun observeVirtualRecurringEvents(): Flow<List<EventWithDetails>> = queries.observeVirtualRecurringEvents()
    fun observeDashboard(): Flow<DashboardSnapshot> = dashboardAndSearch.observeDashboard()
    fun observeGlobalSearch(query: String): Flow<GlobalSearchResults> = dashboardAndSearch.observeGlobalSearch(query)
    fun observeDatabaseTableCounts(): Flow<DatabaseTableCounts> = dashboardAndSearch.observeDatabaseTableCounts()
    fun observeLatestErrorLogs(): Flow<List<ErrorLogEntity>> = dashboardAndSearch.observeLatestErrorLogs()
    fun observeRoutineSettings(): Flow<RoutineAssistantSettingsEntity> = routineAndBriefing.observeRoutineSettings()
    fun observeReminders(): Flow<List<ReminderEntity>> = routineAndBriefing.observeReminders()
    fun observeBriefingHistory(): Flow<List<BriefingHistoryEntity>> = routineAndBriefing.observeBriefingHistory()
    fun observeDailyBriefingSnapshot(): Flow<DailyBriefingSnapshot> = routineAndBriefing.observeDailyBriefingSnapshot()
    fun observeNightReviewSnapshot(): Flow<NightReviewSnapshot> = routineAndBriefing.observeNightReviewSnapshot()

    // --- Configuracoes, Categorias e Projetos ---

    suspend fun saveSettings(
        userName: String,
        darkTheme: Boolean,
        declaredBalanceCents: Long? = null
    ): Result<Unit> = settingsAndProjects.saveSettings(userName, darkTheme, declaredBalanceCents)

    suspend fun updateDeclaredBalance(balanceCents: Long): Result<Unit> =
        settingsAndProjects.updateDeclaredBalance(balanceCents)

    suspend fun saveCategory(
        id: String? = null,
        name: String,
        colorHex: String,
        scope: CategoryScope = CategoryScope.GENERAL
    ): Result<Unit> = settingsAndProjects.saveCategory(id, name, colorHex, scope)

    suspend fun deleteCategory(categoryId: String): Result<Unit> = settingsAndProjects.deleteCategory(categoryId)

    suspend fun saveProject(
        id: String? = null,
        name: String,
        description: String,
        deadlineAt: Long?,
        status: ProjectStatus,
        priority: TaskPriority,
        goalId: String? = null
    ): Result<String> = settingsAndProjects.saveProject(id, name, description, deadlineAt, status, priority, goalId)

    suspend fun countTasksInProject(projectId: String): Int = settingsAndProjects.countTasksInProject(projectId)

    suspend fun deleteProjectAndUnlinkTasks(projectId: String): Result<Unit> =
        settingsAndProjects.deleteProjectAndUnlinkTasks(projectId)

    // --- Tarefas e Recorrencias ---

    suspend fun saveTask(
        id: String? = null,
        title: String,
        description: String = "",
        projectId: String? = null,
        categoryId: String? = null,
        eventId: String? = null,
        goalId: String? = null,
        priority: TaskPriority = TaskPriority.NORMAL,
        status: TaskStatus = TaskStatus.NOT_STARTED,
        dueAt: Long? = null,
        hasDueTime: Boolean = false,
        notes: String = "",
        subtaskDrafts: List<Triple<String?, String, Boolean>>? = null,
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<String> = tasks.saveTask(
        id, title, description, projectId, categoryId, eventId, goalId,
        priority, status, dueAt, hasDueTime, notes, subtaskDrafts,
        reminderMinutesBefore, recurrenceDraft, recurringEditScope
    )

    suspend fun toggleTaskCompletion(taskId: String): Result<TaskStatus> = tasks.toggleTaskCompletion(taskId)
    suspend fun updateTaskStatus(taskId: String, status: TaskStatus): Result<Unit> = tasks.updateTaskStatus(taskId, status)
    suspend fun toggleSubtask(subtask: SubtaskEntity): Result<Unit> = tasks.toggleSubtask(subtask)
    suspend fun countTransactionsForTask(taskId: String): Int = tasks.countTransactionsForTask(taskId)
    suspend fun deleteTask(
        taskId: String,
        scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<Unit> = tasks.deleteTask(taskId, scope)
    suspend fun openOrMaterializeRecurringOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String
    ): Result<String> = tasks.openOrMaterializeRecurringOccurrence(recurrenceId, occurrenceDateIso)

    // --- Checklists de Agenda e Eventos ---

    fun observeAllScheduleChecklists(): Flow<List<ScheduleChecklistItemEntity>> =
        scheduleChecklists.observeAllScheduleChecklists()
    fun observeAppointmentChecklist(appointmentId: String): Flow<List<ScheduleChecklistItemEntity>> =
        scheduleChecklists.observeAppointmentChecklist(appointmentId)
    fun observeEventChecklist(eventId: String): Flow<List<ScheduleChecklistItemEntity>> =
        scheduleChecklists.observeEventChecklist(eventId)
    suspend fun addScheduleChecklistItem(
        appointmentId: String? = null,
        eventId: String? = null,
        title: String
    ): Result<String> = scheduleChecklists.addScheduleChecklistItem(appointmentId, eventId, title)
    suspend fun toggleScheduleChecklistItem(item: ScheduleChecklistItemEntity): Result<Unit> =
        scheduleChecklists.toggleScheduleChecklistItem(item)
    suspend fun updateScheduleChecklistItemTitle(itemId: String, title: String): Result<Unit> =
        scheduleChecklists.updateScheduleChecklistItemTitle(itemId, title)
    suspend fun deleteScheduleChecklistItem(itemId: String): Result<Unit> =
        scheduleChecklists.deleteScheduleChecklistItem(itemId)
    suspend fun moveScheduleChecklistItem(itemId: String, directionDelta: Int): Result<Unit> =
        scheduleChecklists.moveScheduleChecklistItem(itemId, directionDelta)

    // --- Compromissos ---

    suspend fun saveAppointment(
        id: String? = null,
        title: String,
        description: String = "",
        categoryId: String? = null,
        eventId: String? = null,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean = false,
        location: String = "",
        link: String = "",
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null
    ): Result<String> = appointments.saveAppointment(
        id, title, description, categoryId, eventId, startAt, endAt, isAllDay,
        location, link, reminderMinutesBefore, recurrenceDraft, recurringEditScope, checklistDrafts
    )

    suspend fun getAppointmentById(id: String): AppointmentEntity? = appointments.getAppointmentById(id)
    suspend fun openOrMaterializeRecurringAppointmentOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String
    ): Result<String> = appointments.openOrMaterializeRecurringAppointmentOccurrence(recurrenceId, occurrenceDateIso)
    suspend fun deleteAppointment(
        appointmentId: String,
        scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<Unit> = appointments.deleteAppointment(appointmentId, scope)

    // --- Eventos ---

    suspend fun saveEvent(
        id: String? = null,
        name: String,
        description: String = "",
        categoryId: String? = null,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean = false,
        officialLink: String = "",
        ticketLink: String = "",
        locationName: String = "",
        address: String = "",
        city: String = "",
        state: String = "",
        notes: String = "",
        eventStatus: EventLifecycleStatus = EventLifecycleStatus.PLANNED,
        ticketStatus: TicketStatus = TicketStatus.FREE,
        ticketPriceCents: Long = 0L,
        ticketQuantity: Int = 1,
        ticketFeesCents: Long = 0L,
        ticketPurchaseDate: Long? = null,
        ticketDueDate: Long? = null,
        paymentMethod: PaymentMethod = PaymentMethod.PIX,
        creditCardId: String? = null,
        installmentsCount: Int = 1,
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null
    ): Result<String> = events.saveEvent(
        id, name, description, categoryId, startAt, endAt, isAllDay, officialLink, ticketLink,
        locationName, address, city, state, notes, eventStatus, ticketStatus, ticketPriceCents,
        ticketQuantity, ticketFeesCents, ticketPurchaseDate, ticketDueDate, paymentMethod,
        creditCardId, installmentsCount, reminderMinutesBefore, recurrenceDraft, recurringEditScope, checklistDrafts
    )

    suspend fun openOrMaterializeRecurringEventOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String
    ): Result<String> = events.openOrMaterializeRecurringEventOccurrence(recurrenceId, occurrenceDateIso)
    suspend fun countAppointmentsForEvent(eventId: String): Int = events.countAppointmentsForEvent(eventId)
    suspend fun updateEventCover(
        eventId: String,
        coverUri: String?,
        coverTintMonochrome: Boolean = true
    ): Result<Unit> = events.updateEventCover(eventId, coverUri, coverTintMonochrome)
    suspend fun deleteEvent(
        eventId: String,
        scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<Unit> = events.deleteEvent(eventId, scope)

    // --- Financeiro, Cartoes, Recorrencias, Emprestimos e Orcamentos ---

    suspend fun saveTransaction(
        id: String? = null,
        type: TransactionType,
        description: String,
        amountCents: Long,
        categoryId: String? = null,
        status: FinancialStatus = FinancialStatus.PENDING,
        paymentMethod: PaymentMethod = PaymentMethod.PIX,
        occurredAt: Long = DateTimeUtils.nowEpochMillis(),
        dueAt: Long? = null,
        settledAt: Long? = null,
        projectId: String? = null,
        eventId: String? = null,
        taskId: String? = null,
        eventCostType: EventCostType? = null,
        creditCardId: String? = null,
        notes: String = "",
        reminderMinutesBefore: Int? = null
    ): Result<String> = transactionsAndCards.saveTransaction(
        id, type, description, amountCents, categoryId, status, paymentMethod,
        occurredAt, dueAt, settledAt, projectId, eventId, taskId,
        eventCostType, creditCardId, notes, reminderMinutesBefore
    )

    suspend fun settleTransaction(transactionId: String): Result<Unit> = transactionsAndCards.settleTransaction(transactionId)
    suspend fun deleteTransaction(transactionId: String): Result<Unit> = transactionsAndCards.deleteTransaction(transactionId)

    suspend fun saveCreditCard(
        id: String? = null,
        name: String,
        institution: String = "",
        totalLimitCents: Long,
        availableLimitCents: Long,
        closingDay: Int,
        dueDay: Int,
        colorHex: String = "#9A9A9A",
        notes: String = ""
    ): Result<String> = transactionsAndCards.saveCreditCard(
        id, name, institution, totalLimitCents, availableLimitCents, closingDay, dueDay, colorHex, notes
    )

    suspend fun deleteCreditCard(cardId: String): Result<Unit> = transactionsAndCards.deleteCreditCard(cardId)
    suspend fun payCreditCardStatement(statementId: String): Result<Unit> =
        transactionsAndCards.payCreditCardStatement(statementId)
    suspend fun closeCreditCardStatement(statementId: String): Result<Unit> =
        transactionsAndCards.closeCreditCardStatement(statementId)

    suspend fun createInstallmentPurchase(
        description: String,
        totalAmountCents: Long,
        installmentsCount: Int,
        firstDueDate: LocalDate,
        creditCardId: String?,
        categoryId: String?,
        projectId: String? = null,
        eventId: String? = null,
        notes: String = ""
    ): Result<String> = transactionsAndCards.createInstallmentPurchase(
        description, totalAmountCents, installmentsCount, firstDueDate,
        creditCardId, categoryId, projectId, eventId, notes
    )

    suspend fun settleAllRemainingInstallments(purchaseId: String): Result<Unit> =
        transactionsAndCards.settleAllRemainingInstallments(purchaseId)
    suspend fun deleteInstallmentPurchase(purchaseId: String): Result<Unit> =
        transactionsAndCards.deleteInstallmentPurchase(purchaseId)

    suspend fun saveRecurringRule(
        title: String,
        type: TransactionType,
        amountCents: Long,
        categoryId: String?,
        paymentMethod: PaymentMethod,
        creditCardId: String?,
        frequency: RecurrenceFrequency,
        customIntervalDays: Int = 30,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        maxOccurrences: Int? = null,
        notes: String = ""
    ): Result<String> = recurringFinanceAndBudgets.saveRecurringRule(
        title, type, amountCents, categoryId, paymentMethod, creditCardId,
        frequency, customIntervalDays, startDate, endDate, maxOccurrences, notes
    )

    suspend fun generateAllUpcomingRecurringOccurrences(): Result<Unit> =
        recurringFinanceAndBudgets.generateAllUpcomingRecurringOccurrences()
    suspend fun toggleRecurringRuleActive(rule: RecurringRuleEntity): Result<Unit> =
        recurringFinanceAndBudgets.toggleRecurringRuleActive(rule)
    suspend fun deleteRecurringRule(ruleId: String): Result<Unit> =
        recurringFinanceAndBudgets.deleteRecurringRule(ruleId)

    suspend fun saveLoan(
        id: String? = null,
        creditor: String,
        originalAmountCents: Long,
        contractedAmountCents: Long,
        installmentsTotal: Int,
        installmentAmountCents: Long,
        paidInstallments: Int,
        nextDueAt: Long?,
        remainingBalanceCents: Long,
        finalDateAt: Long?,
        notes: String = ""
    ): Result<String> = recurringFinanceAndBudgets.saveLoan(
        id, creditor, originalAmountCents, contractedAmountCents, installmentsTotal,
        installmentAmountCents, paidInstallments, nextDueAt, remainingBalanceCents, finalDateAt, notes
    )

    suspend fun registerLoanInstallmentPaid(loan: LoanEntity, newRemainingBalanceCents: Long): Result<Unit> =
        recurringFinanceAndBudgets.registerLoanInstallmentPaid(loan, newRemainingBalanceCents)
    suspend fun deleteLoan(loanId: String): Result<Unit> = recurringFinanceAndBudgets.deleteLoan(loanId)
    suspend fun saveBudget(categoryId: String, yearMonth: String, limitCents: Long): Result<Unit> =
        recurringFinanceAndBudgets.saveBudget(categoryId, yearMonth, limitCents)
    suspend fun deleteBudget(budgetId: String): Result<Unit> = recurringFinanceAndBudgets.deleteBudget(budgetId)
    suspend fun copyBudgetsFromPreviousMonth(targetMonth: YearMonth): Result<Int> =
        recurringFinanceAndBudgets.copyBudgetsFromPreviousMonth(targetMonth)

    suspend fun saveFinancialGoal(
        id: String? = null,
        name: String,
        targetAmountCents: Long,
        currentAmountCents: Long,
        deadlineAt: Long?,
        categoryId: String? = null,
        notes: String = ""
    ): Result<String> = recurringFinanceAndBudgets.saveFinancialGoal(
        id, name, targetAmountCents, currentAmountCents, deadlineAt, categoryId, notes
    )

    suspend fun updateFinancialGoalAmount(goal: FinancialGoalEntity, newCurrentCents: Long): Result<Unit> =
        recurringFinanceAndBudgets.updateFinancialGoalAmount(goal, newCurrentCents)
    suspend fun deleteFinancialGoal(goalId: String): Result<Unit> =
        recurringFinanceAndBudgets.deleteFinancialGoal(goalId)

    // --- Backup, CSV, Entrada Estruturada e Diagnostico ---

    suspend fun exportBackupJson(): Result<String> = backupAndIngestion.exportBackupJson()
    suspend fun exportFinancialCsv(): Result<String> = backupAndIngestion.exportFinancialCsv()
    fun validateBackupJson(rawJson: String): BackupValidationResult = backupAndIngestion.validateBackupJson(rawJson)
    suspend fun restoreBackupAtomically(payload: NexusBackupPayload): Result<RestoreSummary> =
        backupAndIngestion.restoreBackupAtomically(payload)
    fun validateBackupForMerge(payload: NexusBackupPayload): String? = backupAndIngestion.validateBackupForMerge(payload)
    suspend fun previewBackupMerge(payload: NexusBackupPayload): Result<MergeSummary> =
        backupAndIngestion.previewBackupMerge(payload)
    suspend fun mergeBackupAtomically(payload: NexusBackupPayload): Result<MergeSummary> =
        backupAndIngestion.mergeBackupAtomically(payload)
    suspend fun restoreFactoryDatabase(
        onClearExternalStateInsideTx: suspend () -> FactoryResetExternalState = { FactoryResetExternalState() }
    ): Result<FactoryResetSummary> = backupAndIngestion.restoreFactoryDatabase(onClearExternalStateInsideTx)
    suspend fun previewStructuredInputJson(rawJson: String): Result<StructuredBatchPreview> =
        backupAndIngestion.previewStructuredInputJson(rawJson)
    suspend fun previewStructuredInputEnvelope(envelope: StructuredInputEnvelope): Result<StructuredBatchPreview> =
        backupAndIngestion.previewStructuredInputEnvelope(envelope)
    suspend fun processStructuredInputJson(rawJson: String, atomicBatch: Boolean = false): Result<StructuredBatchResult> =
        backupAndIngestion.processStructuredInputJson(rawJson, atomicBatch)
    suspend fun processStructuredInputEnvelope(
        envelope: StructuredInputEnvelope,
        atomicBatch: Boolean = false
    ): Result<StructuredBatchResult> = backupAndIngestion.processStructuredInputEnvelope(envelope, atomicBatch)
    override suspend fun previewInboxEnvelope(envelope: StructuredInputEnvelope): Result<StructuredBatchPreview> =
        previewStructuredInputEnvelope(envelope)
    override suspend fun applyInboxEnvelope(envelope: StructuredInputEnvelope): Result<StructuredBatchResult> =
        processStructuredInputEnvelope(envelope, atomicBatch = false)
    override suspend fun recordInboxImportLog(batchId: String, serializedSummaryJson: String): Result<Unit> =
        backupAndIngestion.recordInboxImportLog(batchId, serializedSummaryJson)
    suspend fun logError(source: String, throwable: Throwable) = core.logError(source, throwable)
    suspend fun clearErrorLogs(): Result<Unit> = core.clearErrorLogs()

    // --- Rotina, Notificacoes e Widgets ---

    suspend fun saveRoutineSettings(settings: RoutineAssistantSettingsEntity): Result<Unit> =
        routineActions.saveRoutineSettings(settings)
    suspend fun postponeTaskToTomorrow(taskId: String): Result<Unit> = routineActions.postponeTaskToTomorrow(taskId)
    suspend fun postponeTransactionToTomorrow(transactionId: String): Result<Unit> =
        routineActions.postponeTransactionToTomorrow(transactionId)
    suspend fun markBriefingReviewed(type: BriefingType): Result<Unit> = routineActions.markBriefingReviewed(type)
    suspend fun snoozeReminder(reminderId: String, minutes: Int = 15): Result<Unit> =
        routineActions.snoozeReminder(reminderId, minutes)
    suspend fun dismissReminder(reminderId: String): Result<Unit> = routineActions.dismissReminder(reminderId)
    suspend fun cancelReminder(reminderId: String): Result<Unit> = routineActions.cancelReminder(reminderId)
    suspend fun completeTaskFromNotification(taskId: String) = routineActions.completeTaskFromNotification(taskId)
    suspend fun settleTransactionFromNotification(transactionId: String) =
        routineActions.settleTransactionFromNotification(transactionId)
    suspend fun handleAlarmFired(reminderId: String) = routineActions.handleAlarmFired(reminderId)
    suspend fun rescheduleAllReminders(): Result<Unit> = routineActions.rescheduleAllReminders()
    suspend fun sendTestNotification(): Result<Boolean> = routineActions.sendTestNotification()
    suspend fun syncPeriodicOfflineSafety() = routineActions.syncPeriodicOfflineSafety()
    suspend fun canCompleteTaskFromWidget(taskId: String): Boolean = widgets.canCompleteTaskFromWidget(taskId)
    suspend fun completeTaskFromWidget(taskId: String): Result<Unit> = widgets.completeTaskFromWidget(taskId)
    suspend fun loadAllWidgetSnapshots(): Result<AllWidgetSnapshots> = widgets.loadAllWidgetSnapshots()

    // --- Personalizacao, Frases Locais e Objetivos Pessoais ---

    suspend fun saveGreetingAndPresentation(
        greetingEnabled: Boolean,
        greetingTemplate: String,
        dateFormatPattern: NexusDateFormat,
        showDailyQuoteOnDashboard: Boolean,
        compactDashboardMode: Boolean,
        showMetricSummaryOnDashboard: Boolean
    ): Result<Unit> = personalizationAndGoals.saveGreetingAndPresentation(
        greetingEnabled, greetingTemplate, dateFormatPattern,
        showDailyQuoteOnDashboard, compactDashboardMode, showMetricSummaryOnDashboard
    )

    suspend fun saveDashboardBlocks(blocks: List<DashboardBlockConfig>): Result<Unit> =
        personalizationAndGoals.saveDashboardBlocks(blocks)
    suspend fun resetDashboardToDefault(): Result<Unit> = personalizationAndGoals.resetDashboardToDefault()
    suspend fun refreshDailyQuoteIfNeeded(today: LocalDate = DateTimeUtils.todayLocalDate()): Result<DailyQuoteSelection> =
        personalizationAndGoals.refreshDailyQuoteIfNeeded(today)
    suspend fun saveQuote(
        id: String? = null,
        text: String,
        author: String = "",
        isActive: Boolean = true
    ): Result<String> = personalizationAndGoals.saveQuote(id, text, author, isActive)
    suspend fun toggleQuoteActive(quoteId: String): Result<Unit> = personalizationAndGoals.toggleQuoteActive(quoteId)
    suspend fun deleteQuote(quoteId: String): Result<Unit> = personalizationAndGoals.deleteQuote(quoteId)
    suspend fun importQuotesFromText(rawContent: String): Result<Int> =
        personalizationAndGoals.importQuotesFromText(rawContent)
    suspend fun exportQuotesJson(): Result<String> = personalizationAndGoals.exportQuotesJson()

    suspend fun savePersonalGoal(
        id: String? = null,
        title: String,
        description: String = "",
        categoryId: String? = null,
        targetDateAt: Long? = null,
        status: GoalStatus = GoalStatus.ACTIVE,
        progressMode: GoalProgressMode = GoalProgressMode.AUTO,
        manualProgressPercent: Int = 0,
        notes: String = ""
    ): Result<String> = personalizationAndGoals.savePersonalGoal(
        id, title, description, categoryId, targetDateAt, status, progressMode, manualProgressPercent, notes
    )

    suspend fun updatePersonalGoalStatus(goalId: String, status: GoalStatus): Result<Unit> =
        personalizationAndGoals.updatePersonalGoalStatus(goalId, status)
    suspend fun addGoalProgressLog(goalId: String, progressPercent: Int, note: String): Result<Unit> =
        personalizationAndGoals.addGoalProgressLog(goalId, progressPercent, note)
    suspend fun deletePersonalGoal(goalId: String): Result<Unit> =
        personalizationAndGoals.deletePersonalGoal(goalId)

    suspend fun saveMilestone(
        id: String? = null,
        goalId: String,
        title: String,
        description: String = "",
        dueAt: Long? = null
    ): Result<String> = personalizationAndGoals.saveMilestone(id, goalId, title, description, dueAt)

    suspend fun toggleMilestoneCompleted(milestone: GoalMilestoneEntity): Result<Unit> =
        personalizationAndGoals.toggleMilestoneCompleted(milestone)
    suspend fun deleteMilestone(milestoneId: String): Result<Unit> =
        personalizationAndGoals.deleteMilestone(milestoneId)
    suspend fun linkTaskToGoal(taskId: String, goalId: String?): Result<Unit> =
        personalizationAndGoals.linkTaskToGoal(taskId, goalId)
    suspend fun linkProjectToGoal(projectId: String, goalId: String?): Result<Unit> =
        personalizationAndGoals.linkProjectToGoal(projectId, goalId)

    companion object {
        const val AUDIT_ENTITY_INBOX_IMPORT_LOG = "INBOX_IMPORT_LOG"

        fun defaultDashboardBlocks(): List<DashboardBlockConfig> = defaultDashboardBlocksImpl()

        fun computeMonthlyTaskDistribution(
            tasks: List<TaskEntity>,
            targetMonth: YearMonth,
            nowEpoch: Long = DateTimeUtils.nowEpochMillis(),
            today: LocalDate = DateTimeUtils.todayLocalDate()
        ): TaskDistributionSummary = computeMonthlyTaskDistributionImpl(tasks, targetMonth, nowEpoch, today)

        fun parseDashboardBlocks(json: String): List<DashboardBlockConfig> = parseDashboardBlocksImpl(json)
        fun serializeDashboardBlocks(blocks: List<DashboardBlockConfig>): String = serializeDashboardBlocksImpl(blocks)
        fun toggleDashboardBlock(
            blocks: List<DashboardBlockConfig>,
            type: DashboardBlockType,
            enabled: Boolean
        ): List<DashboardBlockConfig> = toggleDashboardBlockImpl(blocks, type, enabled)

        fun moveDashboardBlock(
            blocks: List<DashboardBlockConfig>,
            type: DashboardBlockType,
            delta: Int
        ): List<DashboardBlockConfig> = moveDashboardBlockImpl(blocks, type, delta)

        fun updateDashboardBlockConfig(
            blocks: List<DashboardBlockConfig>,
            updated: DashboardBlockConfig
        ): List<DashboardBlockConfig> = updateDashboardBlockConfigImpl(blocks, updated)

        fun selectDailyQuote(
            quotes: List<QuoteEntity>,
            personalization: PersonalizationSettingsEntity?,
            todayIso: String
        ): Pair<DailyQuoteSelection, QuoteEntity?> = selectDailyQuoteImpl(quotes, personalization, todayIso)

        fun isGoalOverdue(
            goal: PersonalGoalEntity,
            startOfTodayEpoch: Long = DateTimeUtils.localDateToStartOfDayEpoch(DateTimeUtils.todayLocalDate())
        ): Boolean = isGoalOverdueImpl(goal, startOfTodayEpoch)

        fun computeGoalProgressPercent(
            goal: PersonalGoalEntity,
            milestones: List<GoalMilestoneEntity>,
            linkedTasks: List<TaskWithDetails>,
            linkedProjects: List<ProjectWithProgress>
        ): Int = computeGoalProgressPercentImpl(goal, milestones, linkedTasks, linkedProjects)

        fun parseImportedQuotes(rawContent: String): List<Pair<String, String>> =
            parseImportedQuotesImpl(rawContent)

        fun currentYearMonth(): String = YearMonth.now(DateTimeUtils.ZONE_SAO_PAULO).toString()
        fun yearMonthOfEpoch(epochMillis: Long): String =
            YearMonth.from(DateTimeUtils.epochToLocalDate(epochMillis)).toString()
        fun effectiveTransactionStatus(tx: TransactionEntity): TransactionEntity =
            FinanceRules.effectiveTransactionStatus(tx)
        fun effectiveStatementStatus(stmt: CreditCardStatementEntity): CreditCardStatementEntity =
            effectiveStatementStatusImpl(stmt)
        fun advanceDateByFrequency(date: LocalDate, frequency: RecurrenceFrequency, customDays: Int): LocalDate =
            advanceDateByFrequencyImpl(date, frequency, customDays)
        fun isTaskOverdue(
            task: TaskEntity,
            nowEpoch: Long = DateTimeUtils.nowEpochMillis(),
            today: LocalDate = DateTimeUtils.todayLocalDate()
        ): Boolean = AgendaEngine.isTaskOverdue(task, nowEpoch, today)
        fun computeAppointmentConflicts(appointments: List<AppointmentEntity>): Map<String, List<String>> =
            AgendaEngine.computeAppointmentConflicts(appointments)

        fun buildMyDayWidgetSnapshot(
            appointments: List<AppointmentEntity>,
            tasks: List<TaskEntity>,
            today: LocalDate = DateTimeUtils.todayLocalDate(),
            nowEpoch: Long = DateTimeUtils.nowEpochMillis(),
            taskRecurrences: List<TaskRecurrenceEntity> = emptyList(),
            recurrenceExceptions: List<RecurrenceExceptionEntity> = emptyList()
        ): MyDayWidgetSnapshot = buildMyDayWidgetSnapshotImpl(
            appointments, tasks, today, nowEpoch, taskRecurrences, recurrenceExceptions
        )

        fun buildMyTasksWidgetSnapshot(
            tasks: List<TaskEntity>,
            projects: List<ProjectEntity>,
            today: LocalDate = DateTimeUtils.todayLocalDate(),
            nowEpoch: Long = DateTimeUtils.nowEpochMillis()
        ): MyTasksWidgetSnapshot = buildMyTasksWidgetSnapshotImpl(tasks, projects, today, nowEpoch)

        fun buildFinanceWidgetSnapshot(
            declaredBalanceCents: Long,
            transactions: List<TransactionEntity>,
            statements: List<CreditCardStatementEntity>,
            cards: List<CreditCardEntity>,
            today: LocalDate = DateTimeUtils.todayLocalDate()
        ): FinanceWidgetSnapshot =
            buildFinanceWidgetSnapshotImpl(declaredBalanceCents, transactions, statements, cards, today)

        fun buildNexusSummaryWidgetSnapshot(
            appointments: List<AppointmentEntity>,
            tasks: List<TaskEntity>,
            projects: List<ProjectEntity>,
            categories: List<CategoryEntity>,
            events: List<EventEntity>,
            transactions: List<TransactionEntity>,
            statements: List<CreditCardStatementEntity>,
            cards: List<CreditCardEntity>,
            goals: List<FinancialGoalEntity>,
            today: LocalDate = DateTimeUtils.todayLocalDate(),
            nowEpoch: Long = DateTimeUtils.nowEpochMillis(),
            taskRecurrences: List<TaskRecurrenceEntity> = emptyList(),
            recurrenceExceptions: List<RecurrenceExceptionEntity> = emptyList()
        ): NexusSummaryWidgetSnapshot = buildNexusSummaryWidgetSnapshotImpl(
            appointments, tasks, projects, categories, events, transactions, statements,
            cards, goals, today, nowEpoch, taskRecurrences, recurrenceExceptions
        )

        internal fun defaultFactoryCategories(now: Long): List<CategoryEntity> = defaultFactoryCategoriesImpl(now)
    }
}
