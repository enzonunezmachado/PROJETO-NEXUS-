package com.nexus.app.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.domain.attention.HomeAttentionSignals
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import com.nexus.app.ui.AgendaFilterState
import com.nexus.app.ui.FinanceFilterState
import com.nexus.app.ui.NexusViewModel
import com.nexus.app.ui.TasksFilterState
import com.nexus.app.ui.TasksTabMode
import com.nexus.app.ui.screens.TasksAndProjectsScreen
import com.nexus.app.ui.screens.agenda.AgendaScreen
import com.nexus.app.ui.screens.events.EventsScreen
import com.nexus.app.ui.screens.finance.FinanceHubScreen
import com.nexus.app.ui.screens.finance.FinanceHubSegment
import com.nexus.app.ui.screens.home.HomeScreen

@Composable
internal fun NexusMainTabHost(
    currentTab: MainTab,
    financeHubSegment: FinanceHubSegment,
    viewModel: NexusViewModel,
    dashboard: DashboardSnapshot,
    dailyBriefing: DailyBriefingSnapshot,
    allTasks: List<TaskWithDetails>,
    filteredTasks: List<TaskWithDetails>,
    tasksFilter: TasksFilterState,
    allProjects: List<ProjectWithProgress>,
    allEvents: List<EventWithDetails>,
    virtualRecurringEvents: List<EventWithDetails>,
    categories: List<CategoryEntity>,
    agendaOccurrences: List<AgendaOccurrence>,
    agendaFilter: AgendaFilterState,
    allScheduleChecklists: List<ScheduleChecklistItemEntity>,
    financeDashboardData: MonthlyFinanceDashboardData,
    usdBrlQuoteState: MarketQuoteUiState,
    marketQuoteStates: Map<String, MarketQuoteUiState>,
    marketFavoriteCodes: List<String>,
    marketAlerts: List<MarketPriceAlert>,
    allTransactions: List<TransactionWithDetails>,
    filteredTransactions: List<TransactionWithDetails>,
    financeFilter: FinanceFilterState,
    cardsWithStatements: List<CardWithStatements>,
    installmentPurchases: List<InstallmentPurchaseWithItems>,
    recurringRules: List<RecurringRuleEntity>,
    financialGoals: List<FinancialGoalEntity>,
    loans: List<LoanEntity>,
    onSelectTab: (MainTab) -> Unit,
    onSelectFinanceSegment: (FinanceHubSegment) -> Unit,
    navigateToSubRoute: (SubRoute) -> Unit,
    onOpenTaskDetail: (String) -> Unit,
    onOpenEventDetail: (String) -> Unit,
    onOpenTransactionDetail: (String) -> Unit,
    onOpenTaskEditor: (String?, String?) -> Unit,
    onOpenAppointmentEditor: (String?) -> Unit,
    onOpenEventEditor: (String?) -> Unit,
    onOpenFinanceCards: () -> Unit,
    onOpenEditor: (ActiveEditor) -> Unit,
    homeSignals: HomeAttentionSignals = HomeAttentionSignals(),
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = currentTab,
        transitionSpec = {
            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
        },
        label = "MainTabTransition"
    ) { tab ->
        when (tab) {
            MainTab.HOME -> HomeScreen(
                snapshot = dashboard,
                dailyBriefing = dailyBriefing,
                onOpenRoutineAssistant = { navigateToSubRoute(SubRoute.RoutineAssistant(0)) },
                onOpenCustomizeDashboard = { navigateToSubRoute(SubRoute.DashboardCustomization) },
                onOpenQuoteLibrary = { navigateToSubRoute(SubRoute.QuoteLibrary) },
                onOpenPlanning = { goalId -> navigateToSubRoute(SubRoute.Planning(goalId)) },
                onOpenTasks = { onSelectTab(MainTab.TASKS) },
                onOpenTasksOverdue = {
                    viewModel.setTasksTabMode(TasksTabMode.OVERDUE)
                    onSelectTab(MainTab.TASKS)
                },
                onOpenTask = onOpenTaskDetail,
                onToggleTaskComplete = viewModel::toggleTaskCompletion,
                onOpenAgenda = { onSelectTab(MainTab.AGENDA) },
                onOpenAppointment = onOpenAppointmentEditor,
                onOpenEvent = onOpenEventDetail,
                onOpenFinance = {
                    onSelectFinanceSegment(FinanceHubSegment.PERSONAL)
                    onSelectTab(MainTab.FINANCE)
                },
                onOpenFinanceCards = {
                    onSelectFinanceSegment(FinanceHubSegment.PERSONAL)
                    onOpenFinanceCards()
                },
                onOpenTransaction = onOpenTransactionDetail,
                onQuickAdd = { onOpenEditor(ActiveEditor.QuickAddChooser) },
                usdBrlQuoteState = usdBrlQuoteState,
                marketQuoteStates = marketQuoteStates,
                marketFavoriteCodes = marketFavoriteCodes,
                onOpenMarket = {
                    onSelectFinanceSegment(FinanceHubSegment.MARKET)
                    onSelectTab(MainTab.FINANCE)
                },
                onOpenMarketTickerConfig = {
                    navigateToSubRoute(SubRoute.MarketTickerConfig)
                },
                onOpenCrmLeads = {
                    navigateToSubRoute(SubRoute.CrmLeads)
                },
                onOpenWorkout = {
                    navigateToSubRoute(SubRoute.Workout)
                },
                onOpenNightReview = {
                    navigateToSubRoute(SubRoute.RoutineAssistant(1))
                },
                onPostponeTaskToTomorrow = viewModel::postponeTaskToTomorrow,
                onOpenEvents = { onSelectTab(MainTab.EVENTS) },
                homeSignals = homeSignals,
                modifier = modifier
            )
            MainTab.AGENDA -> AgendaScreen(
                occurrences = agendaOccurrences,
                categories = categories,
                filter = agendaFilter,
                onViewModeChange = viewModel::setAgendaViewMode,
                onDateChange = viewModel::setAgendaSelectedDate,
                onKindFilterChange = viewModel::setAgendaKindFilter,
                onCategoryFilterChange = viewModel::setAgendaCategoryFilter,
                onShowPaidChange = viewModel::setAgendaShowPaid,
                onClearFilters = viewModel::clearAgendaFilters,
                onOpenAppointment = onOpenAppointmentEditor,
                onOpenTask = onOpenTaskDetail,
                onOpenEvent = onOpenEventDetail,
                onOpenTransaction = onOpenTransactionDetail,
                onOpenCards = onOpenFinanceCards,
                onOpenProject = { onOpenEditor(ActiveEditor.ProjectEditor(it)) },
                onCreateAppointment = { onOpenAppointmentEditor(null) },
                onOpenVirtualRecurringTask = { recId, dateIso ->
                    viewModel.openOrMaterializeRecurringOccurrence(recId, dateIso) { materializedTaskId ->
                        onOpenTaskDetail(materializedTaskId)
                    }
                },
                onOpenVirtualRecurringAppointment = { recId, dateIso ->
                    viewModel.openOrMaterializeRecurringAppointmentOccurrence(recId, dateIso) { materializedApptId ->
                        onOpenAppointmentEditor(materializedApptId)
                    }
                },
                onOpenVirtualRecurringEvent = { recId, dateIso ->
                    viewModel.openOrMaterializeRecurringEventOccurrence(recId, dateIso) { materializedEventId ->
                        onOpenEventDetail(materializedEventId)
                    }
                },
                scheduleChecklists = allScheduleChecklists,
                onToggleScheduleChecklistItem = viewModel::toggleScheduleChecklistItem,
                onToggleTaskComplete = viewModel::toggleTaskCompletion,
                onMaterializeRecurringForChecklist = { occ ->
                    val recId = occ.recurrenceId
                    val dateIso = occ.seriesOccurrenceDateIso ?: occ.occurrenceDateIso
                    if (recId != null) {
                        when (occ.sourceType) {
                            AgendaSourceType.APPOINTMENT ->
                                viewModel.openOrMaterializeRecurringAppointmentOccurrence(recId, dateIso) {}
                            AgendaSourceType.EVENT ->
                                viewModel.openOrMaterializeRecurringEventOccurrence(recId, dateIso) {}
                            else -> Unit
                        }
                    }
                },
                modifier = modifier
            )
            MainTab.TASKS -> TasksAndProjectsScreen(
                tasks = filteredTasks,
                allTasks = allTasks,
                projects = allProjects,
                filter = tasksFilter,
                onTabChange = viewModel::setTasksTabMode,
                onStatusFilterChange = viewModel::setTasksStatusFilter,
                onPriorityFilterChange = viewModel::setTasksPriorityFilter,
                onProjectFilterChange = viewModel::setTasksProjectFilter,
                onKanbanIncludeHistoryChange = viewModel::setKanbanIncludeHistory,
                onClearFilters = viewModel::clearTasksFilters,
                onOpenTask = onOpenTaskDetail,
                onToggleTaskComplete = viewModel::toggleTaskCompletion,
                onUpdateTaskStatus = viewModel::updateTaskStatus,
                onOpenProject = { onOpenEditor(ActiveEditor.ProjectEditor(it)) },
                onCreateTask = { onOpenTaskEditor(null, null) },
                onCreateProject = { onOpenEditor(ActiveEditor.ProjectEditor(null)) },
                onOpenPlanning = { navigateToSubRoute(SubRoute.Planning(null)) },
                modifier = modifier
            )
            MainTab.FINANCE -> FinanceHubScreen(
                selectedSegment = financeHubSegment,
                onSegmentChange = onSelectFinanceSegment,
                dashboardData = financeDashboardData,
                usdBrlQuoteState = usdBrlQuoteState,
                marketQuoteStates = marketQuoteStates,
                marketFavoriteCodes = marketFavoriteCodes,
                marketAlerts = marketAlerts,
                onRefreshUsdBrl = { viewModel.refreshUsdBrlQuote(manual = true) },
                onRefreshMarketAsset = { code -> viewModel.refreshMarketAsset(code, manual = true) },
                onRefreshAllMarketQuotes = { viewModel.refreshAllMarketQuotes(manual = true) },
                onAutoRefreshMarketQuotes = { viewModel.refreshAllMarketQuotes(manual = false) },
                onToggleMarketFavorite = viewModel::toggleMarketFavorite,
                onCreateMarketAlert = viewModel::createMarketAlert,
                onUpdateMarketAlert = viewModel::updateMarketAlert,
                onToggleMarketAlertActive = viewModel::toggleMarketAlertActive,
                onDeleteMarketAlert = viewModel::deleteMarketAlert,
                onOpenMarketAsset = { code -> navigateToSubRoute(SubRoute.MarketAssetDetail(code)) },
                allTransactions = allTransactions,
                transactions = filteredTransactions,
                categories = categories,
                filter = financeFilter,
                cardsWithStatements = cardsWithStatements,
                installmentPurchases = installmentPurchases,
                recurringRules = recurringRules,
                financialGoals = financialGoals,
                loans = loans,
                onTabChange = viewModel::setFinanceTabMode,
                onMonthChange = viewModel::setFinanceSelectedMonth,
                onTypeFilterChange = viewModel::setFinanceTypeFilter,
                onStatusFilterChange = viewModel::setFinanceStatusFilter,
                onCategoryFilterChange = viewModel::setFinanceCategoryFilter,
                onPaymentMethodFilterChange = viewModel::setFinancePaymentMethodFilter,
                onClearFilters = viewModel::clearFinanceFilters,
                onEditDeclaredBalance = { onOpenEditor(ActiveEditor.DeclaredBalance) },
                onCreateTransaction = { t ->
                    onOpenEditor(ActiveEditor.TransactionEditor(null, initialType = t))
                },
                onOpenTransaction = onOpenTransactionDetail,
                onToggleSettleTransaction = viewModel::settleTransaction,
                onCreateCard = { onOpenEditor(ActiveEditor.CreditCardEditor(null)) },
                onEditCard = { card -> onOpenEditor(ActiveEditor.CreditCardEditor(card)) },
                onCloseStatement = viewModel::closeCreditCardStatement,
                onPayStatement = viewModel::payCreditCardStatement,
                onCreateInstallment = { onOpenEditor(ActiveEditor.InstallmentEditor) },
                onSettleRemainingInstallments = viewModel::settleAllRemainingInstallments,
                onDeleteInstallmentPurchase = viewModel::deleteInstallmentPurchase,
                onCreateRecurring = { onOpenEditor(ActiveEditor.RecurringEditor) },
                onToggleRecurringActive = viewModel::toggleRecurringRuleActive,
                onDeleteRecurringRule = viewModel::deleteRecurringRule,
                onCreateBudget = { onOpenEditor(ActiveEditor.BudgetEditor()) },
                onEditBudget = { bp ->
                    onOpenEditor(
                        ActiveEditor.BudgetEditor(
                            categoryId = bp.budget.categoryId,
                            limitCents = bp.budget.limitCents
                        )
                    )
                },
                onCopyPreviousMonthBudgets = viewModel::copyBudgetsFromPreviousMonth,
                onDeleteBudget = viewModel::deleteBudget,
                onCreateGoal = { onOpenEditor(ActiveEditor.FinancialGoalEditor(null)) },
                onEditGoal = { goal -> onOpenEditor(ActiveEditor.FinancialGoalEditor(goal)) },
                onUpdateGoalAmount = viewModel::updateFinancialGoalAmount,
                onDeleteGoal = viewModel::deleteFinancialGoal,
                onCreateLoan = { onOpenEditor(ActiveEditor.LoanEditor(null)) },
                onEditLoan = { loan -> onOpenEditor(ActiveEditor.LoanEditor(loan)) },
                onPayLoanInstallment = { loan -> onOpenEditor(ActiveEditor.LoanPayment(loan)) },
                onDeleteLoan = viewModel::deleteLoan,
                onGenerateCsv = viewModel::generateFinancialCsv,
                onCsvExported = viewModel::notifyCsvExported,
                onLogError = viewModel::logUiError,
                onOpenMarketTickerConfig = {
                    navigateToSubRoute(SubRoute.MarketTickerConfig)
                },
                modifier = modifier
            )
            MainTab.EVENTS -> EventsScreen(
                events = allEvents,
                virtualRecurringEvents = virtualRecurringEvents,
                onOpenEvent = onOpenEventDetail,
                onCreateEvent = { onOpenEventEditor(null) },
                modifier = modifier
            )
        }
    }
}
