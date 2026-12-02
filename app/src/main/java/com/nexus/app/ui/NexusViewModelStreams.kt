package com.nexus.app.ui

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.inbox.InboxSummaryFormatter
import com.nexus.app.data.inbox.InboxUpdateLogEntry
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.DatabaseTableCounts
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinanceSummary
import com.nexus.app.domain.model.GlobalSearchResults
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.GoalStatusFilter
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import com.nexus.app.domain.rules.TaskRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
internal class NexusViewModelStreams(
    private val repository: NexusRepository,
    private val scope: CoroutineScope,
    goalsFilter: StateFlow<GoalsFilterState>,
    tasksFilter: StateFlow<TasksFilterState>,
    agendaFilter: StateFlow<AgendaFilterState>,
    financeFilter: StateFlow<FinanceFilterState>,
    globalSearchQuery: StateFlow<String>
) {
    private val subscribed = SharingStarted.WhileSubscribed(5_000)

    val settings: StateFlow<SettingsEntity> = repository.observeSettings()
        .stateIn(
            scope,
            subscribed,
            SettingsEntity(
                userName = "Enzo",
                darkTheme = true,
                declaredBalanceCents = 0L,
                createdAt = 0L,
                updatedAt = 0L
            )
        )

    val categories: StateFlow<List<CategoryEntity>> = repository.observeCategories()
        .stateIn(scope, subscribed, emptyList())

    val dashboard: StateFlow<DashboardSnapshot> = repository.observeDashboard()
        .stateIn(scope, subscribed, DashboardSnapshot())

    val allTasks: StateFlow<List<TaskWithDetails>> = repository.observeTasksWithDetails()
        .stateIn(scope, subscribed, emptyList())

    val allProjects: StateFlow<List<ProjectWithProgress>> = repository.observeProjectsWithProgress()
        .stateIn(scope, subscribed, emptyList())

    val allEvents: StateFlow<List<EventWithDetails>> = repository.observeEventsWithDetails()
        .stateIn(scope, subscribed, emptyList())

    val taskRecurrences: StateFlow<List<TaskRecurrenceEntity>> = repository.observeTaskRecurrences()
        .stateIn(scope, subscribed, emptyList())

    val allTransactions: StateFlow<List<TransactionWithDetails>> = repository.observeTransactionsWithDetails()
        .stateIn(scope, subscribed, emptyList())

    val financeSummary: StateFlow<FinanceSummary> = repository.observeFinanceSummary()
        .stateIn(scope, subscribed, FinanceSummary())

    val cardsWithStatements: StateFlow<List<CardWithStatements>> = repository.observeCardsWithStatements()
        .stateIn(scope, subscribed, emptyList())

    val installmentPurchases: StateFlow<List<InstallmentPurchaseWithItems>> =
        repository.observeInstallmentPurchases()
            .stateIn(scope, subscribed, emptyList())

    val recurringRules: StateFlow<List<RecurringRuleEntity>> = repository.observeRecurringRules()
        .stateIn(scope, subscribed, emptyList())

    val loans: StateFlow<List<LoanEntity>> = repository.observeLoans()
        .stateIn(scope, subscribed, emptyList())

    val budgets: StateFlow<List<BudgetProgress>> = repository.observeBudgetProgress()
        .stateIn(scope, subscribed, emptyList())

    val financialGoals: StateFlow<List<FinancialGoalEntity>> = repository.observeFinancialGoals()
        .stateIn(scope, subscribed, emptyList())

    val auditHistory: StateFlow<List<AuditHistoryEntity>> = repository.observeAuditHistory()
        .stateIn(scope, subscribed, emptyList())

    val inboxUpdateLogs: StateFlow<List<InboxUpdateLogEntry>> = repository.observeInboxImportLogs()
        .map { entries -> entries.mapNotNull { InboxSummaryFormatter.decodeAuditEntry(it) } }
        .stateIn(scope, subscribed, emptyList())

    val routineSettings: StateFlow<RoutineAssistantSettingsEntity> = repository.observeRoutineSettings()
        .stateIn(scope, subscribed, RoutineAssistantSettingsEntity(createdAt = 0L, updatedAt = 0L))

    val reminders: StateFlow<List<ReminderEntity>> = repository.observeReminders()
        .stateIn(scope, subscribed, emptyList())

    val briefingHistory: StateFlow<List<BriefingHistoryEntity>> = repository.observeBriefingHistory()
        .stateIn(scope, subscribed, emptyList())

    val dailyBriefing: StateFlow<DailyBriefingSnapshot> = repository.observeDailyBriefingSnapshot()
        .stateIn(scope, subscribed, DailyBriefingSnapshot())

    val nightReview: StateFlow<NightReviewSnapshot> = repository.observeNightReviewSnapshot()
        .stateIn(scope, subscribed, NightReviewSnapshot())

    val personalizationSettings: StateFlow<PersonalizationSettingsEntity> =
        repository.observePersonalizationSettings()
            .stateIn(
                scope,
                subscribed,
                PersonalizationSettingsEntity(
                    dashboardBlocksJson = NexusRepository.serializeDashboardBlocks(
                        NexusRepository.defaultDashboardBlocks()
                    ),
                    createdAt = 0L,
                    updatedAt = 0L
                )
            )

    val quotes: StateFlow<List<QuoteEntity>> = repository.observeQuotes()
        .stateIn(scope, subscribed, emptyList())

    val allPersonalGoals: StateFlow<List<PersonalGoalWithDetails>> =
        repository.observePersonalGoalsWithDetails()
            .stateIn(scope, subscribed, emptyList())

    val filteredPersonalGoals: StateFlow<List<PersonalGoalWithDetails>> =
        combine(allPersonalGoals, goalsFilter) { goals, filter ->
            filterPersonalGoals(goals, filter)
        }.stateIn(scope, subscribed, emptyList())

    val filteredTasks: StateFlow<List<TaskWithDetails>> =
        combine(allTasks, tasksFilter) { tasks, filter ->
            filterTasks(tasks, filter)
        }.stateIn(scope, subscribed, emptyList())

    val virtualRecurringEvents: StateFlow<List<EventWithDetails>> =
        repository.observeVirtualRecurringEvents()
            .stateIn(scope, subscribed, emptyList())

    val agendaOccurrences: StateFlow<List<AgendaOccurrence>> =
        repository.observeAgendaOccurrences(
            filtersFlow = agendaFilter.map { filter ->
                AgendaFilters(
                    kindFilter = filter.kindFilter,
                    categoryId = filter.categoryFilterId,
                    searchQuery = filter.searchQuery,
                    showPaid = filter.showPaid
                )
            }
        ).stateIn(scope, subscribed, emptyList())

    val financeDashboardData: StateFlow<MonthlyFinanceDashboardData> =
        repository.observeMonthlyFinanceDashboard(
            financeFilter.map { it.selectedMonth }.distinctUntilChanged()
        ).stateIn(scope, subscribed, MonthlyFinanceDashboardData())

    val filteredTransactions: StateFlow<List<TransactionWithDetails>> =
        combine(allTransactions, financeFilter) { list, filter ->
            filterTransactions(list, filter)
        }.stateIn(scope, subscribed, emptyList())

    val globalSearchResults: StateFlow<GlobalSearchResults> =
        globalSearchQuery
            .flatMapLatest { query -> repository.observeGlobalSearch(query) }
            .stateIn(scope, subscribed, GlobalSearchResults())

    val tableCounts: StateFlow<DatabaseTableCounts> = repository.observeDatabaseTableCounts()
        .stateIn(scope, subscribed, DatabaseTableCounts())

    val errorLogs: StateFlow<List<ErrorLogEntity>> = repository.observeLatestErrorLogs()
        .stateIn(scope, subscribed, emptyList())

    val allScheduleChecklists: StateFlow<List<ScheduleChecklistItemEntity>> =
        repository.observeAllScheduleChecklists()
            .stateIn(scope, subscribed, emptyList())
}

private fun filterPersonalGoals(
    goals: List<PersonalGoalWithDetails>,
    filter: GoalsFilterState
): List<PersonalGoalWithDetails> {
    val query = filter.searchQuery.trim().lowercase()
    return goals.filter { item ->
        val g = item.goal
        val matchesStatus = when (filter.statusFilter) {
            GoalStatusFilter.ACTIVE -> g.status == GoalStatus.ACTIVE
            GoalStatusFilter.OVERDUE -> item.isOverdue
            GoalStatusFilter.PAUSED -> g.status == GoalStatus.PAUSED
            GoalStatusFilter.COMPLETED -> g.status == GoalStatus.COMPLETED
            GoalStatusFilter.ALL -> true
        }
        val matchesCategory = filter.categoryFilterId == null || g.categoryId == filter.categoryFilterId
        val matchesQuery = query.isEmpty() ||
            g.title.lowercase().contains(query) ||
            g.description.lowercase().contains(query) ||
            g.notes.lowercase().contains(query)
        matchesStatus && matchesCategory && matchesQuery
    }
}

private fun filterTasks(
    tasks: List<TaskWithDetails>,
    filter: TasksFilterState
): List<TaskWithDetails> {
    val now = DateTimeUtils.nowEpochMillis()
    val today = DateTimeUtils.todayLocalDate()
    val upcomingHorizon = today.plusDays(30)
    val query = filter.searchQuery.trim().lowercase()

    return tasks.filter { item ->
        val t = item.task
        val dueDate = t.dueAt?.let { DateTimeUtils.toLocalDate(it) }
        val matchesTab = when (filter.tabMode) {
            TasksTabMode.TODAY -> t.status != TaskStatus.CANCELLED && dueDate == today
            TasksTabMode.UPCOMING ->
                !t.status.isTerminal &&
                    dueDate != null &&
                    dueDate.isAfter(today) &&
                    !dueDate.isAfter(upcomingHorizon)
            TasksTabMode.OVERDUE -> NexusRepository.isTaskOverdue(t, now, today)
            TasksTabMode.ALL, TasksTabMode.PROJECTS -> true
            TasksTabMode.KANBAN -> TaskRules.isIncludedInKanban(t, filter.kanbanIncludeHistory, now)
            TasksTabMode.COMPLETED -> t.status == TaskStatus.COMPLETED
        }
        val matchesStatus = filter.statusFilter == null || t.status == filter.statusFilter
        val matchesPriority = filter.priorityFilter == null || t.priority == filter.priorityFilter
        val matchesProject = filter.projectFilterId == null || t.projectId == filter.projectFilterId
        val matchesQuery = query.isEmpty() ||
            t.title.lowercase().contains(query) ||
            t.description.lowercase().contains(query) ||
            t.notes.lowercase().contains(query)

        matchesTab && matchesStatus && matchesPriority && matchesProject && matchesQuery
    }
}

private fun filterTransactions(
    list: List<TransactionWithDetails>,
    filter: FinanceFilterState
): List<TransactionWithDetails> {
    val query = filter.searchQuery.trim().lowercase()
    return list.filter { item ->
        val tx = item.transaction
        val matchesType = filter.typeFilter == null || tx.type == filter.typeFilter
        val matchesStatus = filter.statusFilter == null || tx.status == filter.statusFilter
        val matchesCategory = filter.selectedCategoryFilterId == null ||
            filter.selectedCategoryFilterId == FinanceRules.OTHERS_CATEGORY_ID ||
            tx.categoryId == filter.selectedCategoryFilterId
        val matchesMethod = filter.paymentMethodFilter == null || tx.paymentMethod == filter.paymentMethodFilter
        val matchesQuery = query.isEmpty() ||
            tx.description.lowercase().contains(query) ||
            tx.notes.lowercase().contains(query) ||
            (item.category?.name?.lowercase()?.contains(query) == true) ||
            (item.event?.name?.lowercase()?.contains(query) == true) ||
            (item.project?.name?.lowercase()?.contains(query) == true)
        matchesType && matchesStatus && matchesCategory && matchesMethod && matchesQuery
    }
}
