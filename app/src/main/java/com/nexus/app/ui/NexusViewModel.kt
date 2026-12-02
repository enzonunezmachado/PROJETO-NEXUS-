package com.nexus.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.backup.BackupImportMode
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.inbox.InboxConfig
import com.nexus.app.data.inbox.InboxConnectionTestResult
import com.nexus.app.data.inbox.InboxPendingCheckResult
import com.nexus.app.data.inbox.InboxRepository
import com.nexus.app.data.inbox.InboxUpdateLogEntry
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketHistoryRepository
import com.nexus.app.data.market.MarketQuoteRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DashboardBlockConfig
import com.nexus.app.domain.model.DashboardBlockType
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.DatabaseTableCounts
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinanceSummary
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GlobalSearchResults
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.GoalStatusFilter
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketHistoryRange
import com.nexus.app.domain.model.MarketHistoryUiState
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class NexusViewModel(
    private val repository: NexusRepository,
    private val aiService: NexusAiService? = null,
    private val marketQuoteRepository: MarketQuoteRepository? = null,
    private val marketHistoryRepository: MarketHistoryRepository? = null,
    private val marketWatchlistRepository: MarketWatchlistRepository? = null,
    private val marketAlertRepository: MarketAlertRepository? = null,
    private val inboxRepository: InboxRepository? = null
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _goalsFilter = MutableStateFlow(GoalsFilterState())
    val goalsFilter: StateFlow<GoalsFilterState> = _goalsFilter.asStateFlow()

    private val _tasksFilter = MutableStateFlow(TasksFilterState())
    val tasksFilter: StateFlow<TasksFilterState> = _tasksFilter.asStateFlow()

    private val _agendaFilter = MutableStateFlow(AgendaFilterState())
    val agendaFilter: StateFlow<AgendaFilterState> = _agendaFilter.asStateFlow()

    private val _financeFilter = MutableStateFlow(FinanceFilterState())
    val financeFilter: StateFlow<FinanceFilterState> = _financeFilter.asStateFlow()

    private val _globalSearchQuery = MutableStateFlow("")
    val globalSearchQuery: StateFlow<String> = _globalSearchQuery.asStateFlow()

    val inboxConfig: StateFlow<InboxConfig> = inboxRepository?.config ?: MutableStateFlow(InboxConfig())
    val inboxHasToken: StateFlow<Boolean> = inboxRepository?.hasSavedToken ?: MutableStateFlow(false)
    val inboxIsBusy: StateFlow<Boolean> = inboxRepository?.isBusy ?: MutableStateFlow(false)
    val inboxPendingCheck: StateFlow<InboxPendingCheckResult?> = inboxRepository?.pendingCheck ?: MutableStateFlow(null)
    val inboxLastConnectionTest: StateFlow<InboxConnectionTestResult?> = inboxRepository?.lastConnectionTest ?: MutableStateFlow(null)
    val inboxLastUpdateLog: StateFlow<InboxUpdateLogEntry?> = inboxRepository?.lastUpdateLog ?: MutableStateFlow(null)

    val usdBrlQuoteState: StateFlow<MarketQuoteUiState> = marketQuoteRepository?.usdBrlState ?: MutableStateFlow(MarketQuoteUiState())
    val marketQuoteStates: StateFlow<Map<String, MarketQuoteUiState>> = marketQuoteRepository?.quoteStates ?: MutableStateFlow(emptyMap())
    val marketHistoryStates: StateFlow<Map<String, Map<MarketHistoryRange, MarketHistoryUiState>>> = marketHistoryRepository?.historyStates ?: MutableStateFlow(emptyMap())
    val marketFavoriteCodes: StateFlow<List<String>> = marketWatchlistRepository?.favoriteCodes ?: MutableStateFlow(emptyList())
    val marketAlerts: StateFlow<List<MarketPriceAlert>> = marketAlertRepository?.alerts ?: MutableStateFlow(emptyList())

    private val streams = NexusViewModelStreams(
        repository = repository,
        scope = viewModelScope,
        goalsFilter = _goalsFilter.asStateFlow(),
        tasksFilter = _tasksFilter.asStateFlow(),
        agendaFilter = _agendaFilter.asStateFlow(),
        financeFilter = _financeFilter.asStateFlow(),
        globalSearchQuery = _globalSearchQuery.asStateFlow()
    )

    private val backupCoordinator = NexusViewModelBackupAndInboxCoordinator(
        repository = repository,
        marketQuoteRepository = marketQuoteRepository,
        marketHistoryRepository = marketHistoryRepository,
        marketWatchlistRepository = marketWatchlistRepository,
        marketAlertRepository = marketAlertRepository,
        inboxRepository = inboxRepository,
        scope = viewModelScope,
        emitMessage = ::emitMessage
    )

    private val marketAndRoutineCoordinator = NexusViewModelMarketAndRoutineCoordinator(
        repository = repository,
        aiService = aiService,
        marketQuoteRepository = marketQuoteRepository,
        marketHistoryRepository = marketHistoryRepository,
        marketWatchlistRepository = marketWatchlistRepository,
        marketAlertRepository = marketAlertRepository,
        marketQuoteStates = marketQuoteStates,
        scope = viewModelScope,
        emitMessage = ::emitMessage
    )

    private val crudCoordinator = NexusViewModelCrudAndGoalsCoordinator(
        repository = repository,
        financeFilter = _financeFilter.asStateFlow(),
        personalizationSettings = streams.personalizationSettings,
        scope = viewModelScope,
        emitMessage = ::emitMessage
    )

    init {
        // Garante geracao idempotente de recorrencias e frase do dia ao iniciar sem nunca duplicar
        viewModelScope.launch {
            repository.generateAllUpcomingRecurringOccurrences()
            repository.refreshDailyQuoteIfNeeded()
        }
    }

    val settings: StateFlow<SettingsEntity> = streams.settings
    val categories: StateFlow<List<CategoryEntity>> = streams.categories
    val dashboard: StateFlow<DashboardSnapshot> = streams.dashboard
    val allTasks: StateFlow<List<TaskWithDetails>> = streams.allTasks
    val allProjects: StateFlow<List<ProjectWithProgress>> = streams.allProjects
    val allEvents: StateFlow<List<EventWithDetails>> = streams.allEvents
    val taskRecurrences: StateFlow<List<TaskRecurrenceEntity>> = streams.taskRecurrences
    val allTransactions: StateFlow<List<TransactionWithDetails>> = streams.allTransactions
    val financeSummary: StateFlow<FinanceSummary> = streams.financeSummary
    val cardsWithStatements: StateFlow<List<CardWithStatements>> = streams.cardsWithStatements
    val installmentPurchases: StateFlow<List<InstallmentPurchaseWithItems>> = streams.installmentPurchases
    val recurringRules: StateFlow<List<RecurringRuleEntity>> = streams.recurringRules
    val loans: StateFlow<List<LoanEntity>> = streams.loans
    val budgets: StateFlow<List<BudgetProgress>> = streams.budgets
    val financialGoals: StateFlow<List<FinancialGoalEntity>> = streams.financialGoals
    val auditHistory: StateFlow<List<AuditHistoryEntity>> = streams.auditHistory
    val inboxUpdateLogs: StateFlow<List<InboxUpdateLogEntry>> = streams.inboxUpdateLogs
    val routineSettings: StateFlow<RoutineAssistantSettingsEntity> = streams.routineSettings
    val reminders: StateFlow<List<ReminderEntity>> = streams.reminders
    val briefingHistory: StateFlow<List<BriefingHistoryEntity>> = streams.briefingHistory
    val dailyBriefing: StateFlow<DailyBriefingSnapshot> = streams.dailyBriefing
    val nightReview: StateFlow<NightReviewSnapshot> = streams.nightReview
    val personalizationSettings: StateFlow<PersonalizationSettingsEntity> = streams.personalizationSettings
    val quotes: StateFlow<List<QuoteEntity>> = streams.quotes
    val allPersonalGoals: StateFlow<List<PersonalGoalWithDetails>> = streams.allPersonalGoals
    val filteredPersonalGoals: StateFlow<List<PersonalGoalWithDetails>> = streams.filteredPersonalGoals
    val filteredTasks: StateFlow<List<TaskWithDetails>> = streams.filteredTasks
    val virtualRecurringEvents: StateFlow<List<EventWithDetails>> = streams.virtualRecurringEvents
    val agendaOccurrences: StateFlow<List<AgendaOccurrence>> = streams.agendaOccurrences
    val financeDashboardData: StateFlow<MonthlyFinanceDashboardData> = streams.financeDashboardData
    val filteredTransactions: StateFlow<List<TransactionWithDetails>> = streams.filteredTransactions
    val globalSearchResults: StateFlow<GlobalSearchResults> = streams.globalSearchResults
    val tableCounts: StateFlow<DatabaseTableCounts> = streams.tableCounts
    val errorLogs: StateFlow<List<ErrorLogEntity>> = streams.errorLogs
    val allScheduleChecklists: StateFlow<List<ScheduleChecklistItemEntity>> = streams.allScheduleChecklists
    val backupState: StateFlow<BackupUiState> = backupCoordinator.backupState
    val factoryResetState: StateFlow<FactoryResetUiState> = backupCoordinator.factoryResetState

    // --- Filtros ---

    fun setTasksTabMode(mode: TasksTabMode) { _tasksFilter.value = _tasksFilter.value.copy(tabMode = mode) }
    fun setTasksStatusFilter(status: TaskStatus?) { _tasksFilter.value = _tasksFilter.value.copy(statusFilter = status) }
    fun setTasksPriorityFilter(priority: TaskPriority?) { _tasksFilter.value = _tasksFilter.value.copy(priorityFilter = priority) }
    fun setTasksProjectFilter(projectId: String?) { _tasksFilter.value = _tasksFilter.value.copy(projectFilterId = projectId) }
    fun setKanbanIncludeHistory(include: Boolean) { _tasksFilter.value = _tasksFilter.value.copy(kanbanIncludeHistory = include) }
    fun setTasksSearchQuery(query: String) { _tasksFilter.value = _tasksFilter.value.copy(searchQuery = query) }
    fun clearTasksFilters() {
        _tasksFilter.value = _tasksFilter.value.copy(statusFilter = null, priorityFilter = null, projectFilterId = null, kanbanIncludeHistory = false, searchQuery = "")
    }

    fun setAgendaViewMode(mode: AgendaViewMode) { _agendaFilter.value = _agendaFilter.value.copy(viewMode = mode) }
    fun setAgendaSelectedDate(date: LocalDate) { _agendaFilter.value = _agendaFilter.value.copy(selectedDate = date) }
    fun setAgendaKindFilter(kind: AgendaOccurrenceKind?) {
        val currentCatId = _agendaFilter.value.categoryFilterId
        val validCategoryIds = AgendaEngine.contextualCategoriesForKind(categories.value, kind).map { it.id }.toSet()
        _agendaFilter.value = _agendaFilter.value.copy(kindFilter = kind, categoryFilterId = currentCatId?.takeIf { it in validCategoryIds })
    }
    fun setAgendaCategoryFilter(categoryId: String?) { _agendaFilter.value = _agendaFilter.value.copy(categoryFilterId = categoryId) }
    fun setAgendaSearchQuery(query: String) { _agendaFilter.value = _agendaFilter.value.copy(searchQuery = query) }
    fun setAgendaShowPaid(showPaid: Boolean) { _agendaFilter.value = _agendaFilter.value.copy(showPaid = showPaid) }
    fun clearAgendaFilters() {
        _agendaFilter.value = _agendaFilter.value.copy(kindFilter = null, categoryFilterId = null, searchQuery = "", showPaid = false)
    }

    fun setFinanceTabMode(mode: FinanceTabMode) { _financeFilter.value = _financeFilter.value.copy(tabMode = mode) }
    fun setFinanceSelectedMonth(month: YearMonth) { _financeFilter.value = _financeFilter.value.copy(selectedMonth = month) }
    fun setFinanceTypeFilter(type: TransactionType?) { _financeFilter.value = _financeFilter.value.copy(typeFilter = type) }
    fun setFinanceStatusFilter(status: FinancialStatus?) { _financeFilter.value = _financeFilter.value.copy(statusFilter = status) }
    fun setFinanceCategoryFilter(categoryId: String?) { _financeFilter.value = _financeFilter.value.copy(selectedCategoryFilterId = categoryId) }
    fun setFinancePaymentMethodFilter(method: PaymentMethod?) { _financeFilter.value = _financeFilter.value.copy(paymentMethodFilter = method) }
    fun setFinanceSearchQuery(query: String) { _financeFilter.value = _financeFilter.value.copy(searchQuery = query) }
    fun clearFinanceFilters() {
        _financeFilter.value = _financeFilter.value.copy(typeFilter = null, statusFilter = null, selectedCategoryFilterId = null, paymentMethodFilter = null, searchQuery = "")
    }

    fun setGlobalSearchQuery(query: String) { _globalSearchQuery.value = query }
    fun setGoalsStatusFilter(filter: GoalStatusFilter) { _goalsFilter.value = _goalsFilter.value.copy(statusFilter = filter) }
    fun setGoalsCategoryFilter(categoryId: String?) { _goalsFilter.value = _goalsFilter.value.copy(categoryFilterId = categoryId) }
    fun setGoalsSearchQuery(query: String) { _goalsFilter.value = _goalsFilter.value.copy(searchQuery = query) }

    // --- Tarefas e Projetos ---

    fun saveTask(
        id: String? = null, title: String, description: String = "", projectId: String? = null,
        categoryId: String? = null, eventId: String? = null, goalId: String? = null,
        priority: TaskPriority = TaskPriority.NORMAL, status: TaskStatus = TaskStatus.NOT_STARTED,
        dueAt: Long? = null, hasDueTime: Boolean = false, notes: String = "",
        subtaskDrafts: List<Triple<String?, String, Boolean>>? = null, reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        onSaved: (String) -> Unit = {}
    ) = crudCoordinator.saveTask(
        id, title, description, projectId, categoryId, eventId, goalId, priority, status,
        dueAt, hasDueTime, notes, subtaskDrafts, reminderMinutesBefore, recurrenceDraft, recurringEditScope, onSaved
    )

    fun openOrMaterializeRecurringOccurrence(recurrenceId: String, occurrenceDateIso: String, onReady: (String) -> Unit) =
        crudCoordinator.openOrMaterializeRecurringOccurrence(recurrenceId, occurrenceDateIso, onReady)
    fun toggleTaskCompletion(taskId: String) = crudCoordinator.toggleTaskCompletion(taskId)
    fun updateTaskStatus(taskId: String, status: TaskStatus) = crudCoordinator.updateTaskStatus(taskId, status)
    fun deleteTask(taskId: String, scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY, onDeleted: () -> Unit = {}) =
        crudCoordinator.deleteTask(taskId, scope, onDeleted)
    fun toggleSubtask(subtask: SubtaskEntity) = crudCoordinator.toggleSubtask(subtask)
    fun saveProject(
        id: String? = null, name: String, description: String = "", deadlineAt: Long? = null,
        status: ProjectStatus = ProjectStatus.ACTIVE, priority: TaskPriority = TaskPriority.NORMAL,
        goalId: String? = null, onSaved: (String) -> Unit = {}
    ) = crudCoordinator.saveProject(id, name, description, deadlineAt, status, priority, goalId, onSaved)
    suspend fun countTasksInProject(projectId: String): Int = repository.countTasksInProject(projectId)
    fun deleteProject(projectId: String, onDeleted: () -> Unit = {}) = crudCoordinator.deleteProject(projectId, onDeleted)
    fun suggestExpenseCategoryIdForTask(taskCategoryId: String?): String? = AgendaEngine.suggestExpenseCategoryId(taskCategoryId, categories.value)
    suspend fun countAppointmentsForEvent(eventId: String): Int = repository.countAppointmentsForEvent(eventId)
    suspend fun getTaskRecurrenceById(id: String): TaskRecurrenceEntity? = repository.getTaskRecurrenceById(id)
    suspend fun getAppointmentById(id: String): AppointmentEntity? = repository.getAppointmentById(id)
    suspend fun getEventById(id: String): EventEntity? = repository.getEventById(id)

    // --- Compromissos e Checklists ---

    fun observeAppointmentChecklist(appointmentId: String): Flow<List<ScheduleChecklistItemEntity>> = repository.observeAppointmentChecklist(appointmentId)
    fun observeEventChecklist(eventId: String): Flow<List<ScheduleChecklistItemEntity>> = repository.observeEventChecklist(eventId)
    fun addScheduleChecklistItem(appointmentId: String? = null, eventId: String? = null, title: String) =
        crudCoordinator.addScheduleChecklistItem(appointmentId, eventId, title)
    fun toggleScheduleChecklistItem(item: ScheduleChecklistItemEntity) = crudCoordinator.toggleScheduleChecklistItem(item)
    fun updateScheduleChecklistItemTitle(itemId: String, title: String) = crudCoordinator.updateScheduleChecklistItemTitle(itemId, title)
    fun deleteScheduleChecklistItem(itemId: String) = crudCoordinator.deleteScheduleChecklistItem(itemId)
    fun moveScheduleChecklistItem(itemId: String, directionDelta: Int) = crudCoordinator.moveScheduleChecklistItem(itemId, directionDelta)
    fun openOrMaterializeRecurringAppointmentOccurrence(recurrenceId: String, occurrenceDateIso: String, onReady: (String) -> Unit) =
        crudCoordinator.openOrMaterializeRecurringAppointmentOccurrence(recurrenceId, occurrenceDateIso, onReady)
    fun saveAppointment(
        id: String? = null, title: String, description: String = "", categoryId: String? = null, eventId: String? = null,
        startAt: Long, endAt: Long, isAllDay: Boolean = false, location: String = "", link: String = "",
        reminderMinutesBefore: Int? = null, recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null, onSaved: (String) -> Unit = {}
    ) = crudCoordinator.saveAppointment(
        id, title, description, categoryId, eventId, startAt, endAt, isAllDay, location, link,
        reminderMinutesBefore, recurrenceDraft, recurringEditScope, checklistDrafts, onSaved
    )
    fun deleteAppointment(appointmentId: String, scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY, onDeleted: () -> Unit = {}) =
        crudCoordinator.deleteAppointment(appointmentId, scope, onDeleted)

    // --- Eventos ---

    fun openOrMaterializeRecurringEventOccurrence(recurrenceId: String, occurrenceDateIso: String, onReady: (String) -> Unit) =
        crudCoordinator.openOrMaterializeRecurringEventOccurrence(recurrenceId, occurrenceDateIso, onReady)
    fun saveEvent(
        id: String? = null, name: String, description: String = "", categoryId: String? = null,
        startAt: Long, endAt: Long, isAllDay: Boolean = false, officialLink: String = "", ticketLink: String = "",
        locationName: String = "", address: String = "", city: String = "", state: String = "", notes: String = "",
        eventStatus: EventLifecycleStatus = EventLifecycleStatus.PLANNED, ticketStatus: TicketStatus = TicketStatus.FREE,
        ticketPriceCents: Long = 0L, ticketQuantity: Int = 1, ticketFeesCents: Long = 0L,
        ticketPurchaseDate: Long? = null, ticketDueDate: Long? = null, paymentMethod: PaymentMethod = PaymentMethod.PIX,
        creditCardId: String? = null, installmentsCount: Int = 1, reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null, onSaved: (String) -> Unit = {}
    ) = crudCoordinator.saveEvent(
        id, name, description, categoryId, startAt, endAt, isAllDay, officialLink, ticketLink,
        locationName, address, city, state, notes, eventStatus, ticketStatus, ticketPriceCents, ticketQuantity,
        ticketFeesCents, ticketPurchaseDate, ticketDueDate, paymentMethod, creditCardId, installmentsCount,
        reminderMinutesBefore, recurrenceDraft, recurringEditScope, checklistDrafts, onSaved
    )
    fun updateEventCover(eventId: String, coverUri: String?, coverTintMonochrome: Boolean = true) =
        crudCoordinator.updateEventCover(eventId, coverUri, coverTintMonochrome)
    fun deleteEvent(eventId: String, scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY, onDeleted: () -> Unit = {}) =
        crudCoordinator.deleteEvent(eventId, scope, onDeleted)

    // --- Financeiro ---

    fun updateDeclaredBalance(balanceCents: Long) = crudCoordinator.updateDeclaredBalance(balanceCents)
    fun saveTransaction(
        id: String? = null, type: TransactionType, description: String, amountCents: Long,
        categoryId: String? = null, status: FinancialStatus = FinancialStatus.PENDING,
        paymentMethod: PaymentMethod = PaymentMethod.PIX, occurredAt: Long = DateTimeUtils.nowEpochMillis(),
        dueAt: Long? = null, settledAt: Long? = null, projectId: String? = null, eventId: String? = null,
        taskId: String? = null, eventCostType: EventCostType? = null, creditCardId: String? = null,
        notes: String = "", reminderMinutesBefore: Int? = null, onSaved: (String) -> Unit = {}
    ) = crudCoordinator.saveTransaction(
        id, type, description, amountCents, categoryId, status, paymentMethod, occurredAt,
        dueAt, settledAt, projectId, eventId, taskId, eventCostType, creditCardId, notes, reminderMinutesBefore, onSaved
    )
    fun settleTransaction(transactionId: String) = crudCoordinator.settleTransaction(transactionId)
    fun deleteTransaction(transactionId: String, onDeleted: () -> Unit = {}) = crudCoordinator.deleteTransaction(transactionId, onDeleted)
    fun saveCreditCard(
        id: String? = null, name: String, institution: String = "", totalLimitCents: Long,
        availableLimitCents: Long, closingDay: Int, dueDay: Int, colorHex: String = "#9A9A9A",
        notes: String = "", onSaved: () -> Unit = {}
    ) = crudCoordinator.saveCreditCard(id, name, institution, totalLimitCents, availableLimitCents, closingDay, dueDay, colorHex, notes, onSaved)
    fun deleteCreditCard(cardId: String) = crudCoordinator.deleteCreditCard(cardId)
    fun payCreditCardStatement(statementId: String) = crudCoordinator.payCreditCardStatement(statementId)
    fun closeCreditCardStatement(statementId: String) = crudCoordinator.closeCreditCardStatement(statementId)
    fun createInstallmentPurchase(
        description: String, totalAmountCents: Long, installmentsCount: Int, firstDueDate: LocalDate,
        creditCardId: String?, categoryId: String?, projectId: String? = null, eventId: String? = null,
        notes: String = "", onSaved: () -> Unit = {}
    ) = crudCoordinator.createInstallmentPurchase(description, totalAmountCents, installmentsCount, firstDueDate, creditCardId, categoryId, projectId, eventId, notes, onSaved)
    fun settleAllRemainingInstallments(purchaseId: String) = crudCoordinator.settleAllRemainingInstallments(purchaseId)
    fun deleteInstallmentPurchase(purchaseId: String) = crudCoordinator.deleteInstallmentPurchase(purchaseId)
    fun saveRecurringRule(
        title: String, type: TransactionType, amountCents: Long, categoryId: String?,
        paymentMethod: PaymentMethod, creditCardId: String?, frequency: RecurrenceFrequency,
        customIntervalDays: Int = 30, startDate: LocalDate, endDate: LocalDate? = null,
        maxOccurrences: Int? = null, notes: String = "", onSaved: () -> Unit = {}
    ) = crudCoordinator.saveRecurringRule(title, type, amountCents, categoryId, paymentMethod, creditCardId, frequency, customIntervalDays, startDate, endDate, maxOccurrences, notes, onSaved)
    fun toggleRecurringRuleActive(rule: RecurringRuleEntity) = crudCoordinator.toggleRecurringRuleActive(rule)
    fun deleteRecurringRule(ruleId: String) = crudCoordinator.deleteRecurringRule(ruleId)
    fun saveLoan(
        id: String? = null, creditor: String, originalAmountCents: Long, contractedAmountCents: Long,
        installmentsTotal: Int, installmentAmountCents: Long, paidInstallments: Int,
        nextDueAt: Long?, remainingBalanceCents: Long, finalDateAt: Long?, notes: String = "", onSaved: () -> Unit = {}
    ) = crudCoordinator.saveLoan(id, creditor, originalAmountCents, contractedAmountCents, installmentsTotal, installmentAmountCents, paidInstallments, nextDueAt, remainingBalanceCents, finalDateAt, notes, onSaved)
    fun registerLoanInstallmentPaid(loan: LoanEntity, newRemainingBalanceCents: Long) = crudCoordinator.registerLoanInstallmentPaid(loan, newRemainingBalanceCents)
    fun deleteLoan(loanId: String) = crudCoordinator.deleteLoan(loanId)
    fun saveBudget(categoryId: String, limitCents: Long, onSaved: () -> Unit = {}) = crudCoordinator.saveBudget(categoryId, limitCents, onSaved)
    fun deleteBudget(budgetId: String) = crudCoordinator.deleteBudget(budgetId)
    fun copyBudgetsFromPreviousMonth() = crudCoordinator.copyBudgetsFromPreviousMonth()
    fun saveFinancialGoal(
        id: String? = null, name: String, targetAmountCents: Long, currentAmountCents: Long,
        deadlineAt: Long?, categoryId: String? = null, notes: String = "", onSaved: () -> Unit = {}
    ) = crudCoordinator.saveFinancialGoal(id, name, targetAmountCents, currentAmountCents, deadlineAt, categoryId, notes, onSaved)
    fun updateFinancialGoalAmount(goal: FinancialGoalEntity, newCurrentCents: Long) = crudCoordinator.updateFinancialGoalAmount(goal, newCurrentCents)
    fun deleteFinancialGoal(goalId: String) = crudCoordinator.deleteFinancialGoal(goalId)

    // --- Configuracoes, Categorias, Rotina, Backup, Personalizacao, Mercado, Inbox ---

    fun saveSettings(userName: String, darkTheme: Boolean) = crudCoordinator.saveSettings(userName, darkTheme)
    fun saveCategory(id: String? = null, name: String, colorHex: String, scope: CategoryScope = CategoryScope.GENERAL) = crudCoordinator.saveCategory(id, name, colorHex, scope)
    fun deleteCategory(categoryId: String) = crudCoordinator.deleteCategory(categoryId)

    fun saveRoutineSettings(settings: RoutineAssistantSettingsEntity) = marketAndRoutineCoordinator.saveRoutineSettings(settings)
    fun postponeTaskToTomorrow(taskId: String) = marketAndRoutineCoordinator.postponeTaskToTomorrow(taskId)
    fun postponeTransactionToTomorrow(transactionId: String) = marketAndRoutineCoordinator.postponeTransactionToTomorrow(transactionId)
    fun markBriefingReviewed(type: BriefingType) = marketAndRoutineCoordinator.markBriefingReviewed(type)
    fun snoozeReminder(reminderId: String, minutes: Int = 15) = marketAndRoutineCoordinator.snoozeReminder(reminderId, minutes)
    fun dismissReminder(reminderId: String) = marketAndRoutineCoordinator.dismissReminder(reminderId)
    fun cancelReminder(reminderId: String) = marketAndRoutineCoordinator.cancelReminder(reminderId)
    fun sendTestNotification() = marketAndRoutineCoordinator.sendTestNotification()
    fun rescheduleAllReminders() = marketAndRoutineCoordinator.rescheduleAllReminders()

    suspend fun generateBackupJson(): Result<String> = backupCoordinator.generateBackupJson()
    suspend fun generateFinancialCsv(): Result<String> = backupCoordinator.generateFinancialCsv()
    fun notifyBackupExported() = backupCoordinator.notifyBackupExported()
    fun notifyCsvExported() = backupCoordinator.notifyCsvExported()
    fun setBackupImportMode(mode: BackupImportMode) = backupCoordinator.setBackupImportMode(mode)
    fun inspectBackupJson(rawJson: String, mode: BackupImportMode = backupState.value.selectedMode) = backupCoordinator.inspectBackupJson(rawJson, mode)
    fun confirmRestoreBackup() = backupCoordinator.confirmRestoreBackup()
    fun confirmMergeBackup() = backupCoordinator.confirmMergeBackup()
    fun dismissBackupDialogs() = backupCoordinator.dismissBackupDialogs()
    fun clearErrorLogs() = backupCoordinator.clearErrorLogs()
    fun logUiError(source: String, throwable: Throwable) = backupCoordinator.logUiError(source, throwable)

    fun saveGreetingAndPresentation(
        greetingEnabled: Boolean, greetingTemplate: String, dateFormatPattern: NexusDateFormat,
        showDailyQuoteOnDashboard: Boolean, compactDashboardMode: Boolean, showMetricSummaryOnDashboard: Boolean
    ) = crudCoordinator.saveGreetingAndPresentation(greetingEnabled, greetingTemplate, dateFormatPattern, showDailyQuoteOnDashboard, compactDashboardMode, showMetricSummaryOnDashboard)
    fun saveDashboardBlocks(blocks: List<DashboardBlockConfig>) = crudCoordinator.saveDashboardBlocks(blocks)
    fun toggleDashboardBlock(type: DashboardBlockType, enabled: Boolean) = crudCoordinator.toggleDashboardBlock(type, enabled)
    fun moveDashboardBlock(type: DashboardBlockType, delta: Int) = crudCoordinator.moveDashboardBlock(type, delta)
    fun updateDashboardBlockConfig(updated: DashboardBlockConfig) = crudCoordinator.updateDashboardBlockConfig(updated)
    fun resetDashboardToDefault() = crudCoordinator.resetDashboardToDefault()
    fun refreshDailyQuote() = crudCoordinator.refreshDailyQuote()
    fun saveQuote(id: String? = null, text: String, author: String = "", isActive: Boolean = true, onSaved: () -> Unit = {}) =
        crudCoordinator.saveQuote(id, text, author, isActive, onSaved)
    fun toggleQuoteActive(quoteId: String) = crudCoordinator.toggleQuoteActive(quoteId)
    fun deleteQuote(quoteId: String) = crudCoordinator.deleteQuote(quoteId)
    fun importQuotesFromText(rawContent: String) = crudCoordinator.importQuotesFromText(rawContent)
    suspend fun exportQuotesJson(): Result<String> = repository.exportQuotesJson()
    fun notifyQuotesExported() = crudCoordinator.notifyQuotesExported()

    fun savePersonalGoal(
        id: String? = null, title: String, description: String = "", categoryId: String? = null,
        targetDateAt: Long? = null, status: GoalStatus = GoalStatus.ACTIVE,
        progressMode: GoalProgressMode = GoalProgressMode.AUTO, manualProgressPercent: Int = 0,
        notes: String = "", onSaved: (String) -> Unit = {}
    ) = crudCoordinator.savePersonalGoal(id, title, description, categoryId, targetDateAt, status, progressMode, manualProgressPercent, notes, onSaved)
    fun updatePersonalGoalStatus(goalId: String, status: GoalStatus) = crudCoordinator.updatePersonalGoalStatus(goalId, status)
    fun addGoalProgressLog(goalId: String, progressPercent: Int, note: String) = crudCoordinator.addGoalProgressLog(goalId, progressPercent, note)
    fun deletePersonalGoal(goalId: String, onDeleted: () -> Unit = {}) = crudCoordinator.deletePersonalGoal(goalId, onDeleted)
    fun saveMilestone(id: String? = null, goalId: String, title: String, description: String = "", dueAt: Long? = null, onSaved: () -> Unit = {}) =
        crudCoordinator.saveMilestone(id, goalId, title, description, dueAt, onSaved)
    fun toggleMilestoneCompleted(milestone: GoalMilestoneEntity) = crudCoordinator.toggleMilestoneCompleted(milestone)
    fun deleteMilestone(milestoneId: String) = crudCoordinator.deleteMilestone(milestoneId)
    fun linkTaskToGoal(taskId: String, goalId: String?) = crudCoordinator.linkTaskToGoal(taskId, goalId)
    fun linkProjectToGoal(projectId: String, goalId: String?) = crudCoordinator.linkProjectToGoal(projectId, goalId)

    fun refreshUsdBrlQuote(manual: Boolean = true) = marketAndRoutineCoordinator.refreshUsdBrlQuote(manual)
    fun refreshMarketAsset(assetCode: String, manual: Boolean = true) = marketAndRoutineCoordinator.refreshMarketAsset(assetCode, manual)
    fun refreshAllMarketQuotes(manual: Boolean = true) = marketAndRoutineCoordinator.refreshAllMarketQuotes(manual)
    fun loadMarketHistory(assetCode: String, range: MarketHistoryRange, manual: Boolean = false) = marketAndRoutineCoordinator.loadMarketHistory(assetCode, range, manual)
    fun toggleMarketFavorite(assetCode: String) = marketAndRoutineCoordinator.toggleMarketFavorite(assetCode)
    fun createMarketAlert(assetCode: String, condition: MarketAlertCondition, targetPrice: Double, isActive: Boolean) =
        marketAndRoutineCoordinator.createMarketAlert(assetCode, condition, targetPrice, isActive)
    fun updateMarketAlert(alertId: String, assetCode: String, condition: MarketAlertCondition, targetPrice: Double, isActive: Boolean) =
        marketAndRoutineCoordinator.updateMarketAlert(alertId, assetCode, condition, targetPrice, isActive)
    fun toggleMarketAlertActive(alertId: String, assetCode: String, active: Boolean) =
        marketAndRoutineCoordinator.toggleMarketAlertActive(alertId, assetCode, active)
    fun deleteMarketAlert(alertId: String) = marketAndRoutineCoordinator.deleteMarketAlert(alertId)

    fun saveInboxConfig(owner: String, repo: String, branch: String, pathPrefix: String, autoCheckEnabled: Boolean, newTokenInput: String?) =
        backupCoordinator.saveInboxConfig(owner, repo, branch, pathPrefix, autoCheckEnabled, newTokenInput)
    fun clearInboxToken() = backupCoordinator.clearInboxToken()
    fun testInboxConnection(pendingTokenOverride: String? = null) = backupCoordinator.testInboxConnection(pendingTokenOverride)
    fun checkInboxNow() = backupCoordinator.checkInboxNow()
    fun confirmInboxImport() = backupCoordinator.confirmInboxImport()
    fun discardInboxPreview() = backupCoordinator.discardInboxPreview()
    fun dismissInboxLastSummary() = backupCoordinator.dismissInboxLastSummary()

    fun triggerFactoryReset() = backupCoordinator.triggerFactoryReset()
    fun dismissFactoryResetFeedback() = backupCoordinator.dismissFactoryResetFeedback()

    fun applySmartInputPlan(plan: SmartInputPlan) = marketAndRoutineCoordinator.applySmartInputPlan(plan)

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    class Factory(
        private val repository: NexusRepository,
        private val aiService: NexusAiService? = null,
        private val marketQuoteRepository: MarketQuoteRepository? = null,
        private val marketHistoryRepository: MarketHistoryRepository? = null,
        private val marketWatchlistRepository: MarketWatchlistRepository? = null,
        private val marketAlertRepository: MarketAlertRepository? = null,
        private val inboxRepository: InboxRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NexusViewModel(
                repository = repository,
                aiService = aiService,
                marketQuoteRepository = marketQuoteRepository,
                marketHistoryRepository = marketHistoryRepository,
                marketWatchlistRepository = marketWatchlistRepository,
                marketAlertRepository = marketAlertRepository,
                inboxRepository = inboxRepository
            ) as T
        }
    }
}
