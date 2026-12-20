package com.nexus.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.inbox.InboxConfig
import com.nexus.app.data.inbox.InboxConnectionTestResult
import com.nexus.app.data.inbox.InboxPendingCheckResult
import com.nexus.app.data.inbox.InboxUpdateLogEntry
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.DatabaseTableCounts
import com.nexus.app.domain.model.GlobalSearchResults
import com.nexus.app.domain.model.MarketHistoryRange
import com.nexus.app.domain.model.MarketHistoryUiState
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.ui.BackupUiState
import com.nexus.app.ui.FactoryResetUiState
import com.nexus.app.ui.GoalsFilterState
import com.nexus.app.ui.NexusViewModel
import com.nexus.app.ui.screens.DashboardCustomizationScreen
import com.nexus.app.ui.screens.MarketTickerConfigScreen
import com.nexus.app.ui.screens.NexusInboxScreen
import com.nexus.app.ui.screens.QuoteLibraryScreen
import com.nexus.app.ui.screens.crm.NotyrCrmScreen
import com.nexus.app.ui.screens.finance.FinanceHubSegment
import com.nexus.app.ui.screens.market.MarketAssetDetailScreen
import com.nexus.app.ui.screens.more.BackupScreen
import com.nexus.app.ui.screens.more.DiagnosticsScreen
import com.nexus.app.ui.screens.more.GlobalSearchScreen
import com.nexus.app.ui.screens.more.MoreScreen
import com.nexus.app.ui.screens.more.SettingsScreen
import com.nexus.app.ui.screens.more.WidgetsHubScreen
import com.nexus.app.ui.screens.planning.PlanningGoalsScreen
import com.nexus.app.ui.screens.routine.RoutineAssistantScreen

@Composable
internal fun NexusSubRouteHost(
    activeRoute: SubRoute,
    viewModel: NexusViewModel,
    settings: SettingsEntity,
    personalizationSettings: PersonalizationSettingsEntity,
    routineSettings: RoutineAssistantSettingsEntity,
    categories: List<CategoryEntity>,
    dashboard: DashboardSnapshot,
    allTasks: List<TaskWithDetails>,
    allProjects: List<ProjectWithProgress>,
    allPersonalGoals: List<PersonalGoalWithDetails>,
    filteredPersonalGoals: List<PersonalGoalWithDetails>,
    goalsFilter: GoalsFilterState,
    quotes: List<QuoteEntity>,
    reminders: List<ReminderEntity>,
    briefingHistory: List<BriefingHistoryEntity>,
    dailyBriefing: DailyBriefingSnapshot,
    nightReview: NightReviewSnapshot,
    globalSearchQuery: String,
    globalSearchResults: GlobalSearchResults,
    tableCounts: DatabaseTableCounts,
    errorLogs: List<ErrorLogEntity>,
    auditHistory: List<AuditHistoryEntity>,
    backupState: BackupUiState,
    factoryResetState: FactoryResetUiState,
    usdBrlQuoteState: MarketQuoteUiState,
    marketQuoteStates: Map<String, MarketQuoteUiState>,
    marketHistoryStates: Map<String, Map<MarketHistoryRange, MarketHistoryUiState>>,
    marketFavoriteCodes: List<String>,
    marketAlerts: List<MarketPriceAlert>,
    inboxConfig: InboxConfig,
    inboxHasToken: Boolean,
    inboxIsBusy: Boolean,
    inboxPendingCheck: InboxPendingCheckResult?,
    inboxLastConnectionTest: InboxConnectionTestResult?,
    inboxLastUpdateLog: InboxUpdateLogEntry?,
    inboxUpdateLogs: List<InboxUpdateLogEntry>,
    navigateToSubRoute: (SubRoute) -> Unit,
    popSubRoute: () -> Unit,
    onSelectMainTab: (MainTab) -> Unit,
    onSelectFinanceSegment: (FinanceHubSegment) -> Unit,
    onOpenTaskEditor: (String?, String?) -> Unit,
    onOpenAppointmentEditor: (String?) -> Unit,
    onOpenEventDetail: (String) -> Unit,
    onOpenTransactionDetail: (String) -> Unit,
    onOpenFinanceCards: () -> Unit,
    onOpenEditor: (ActiveEditor) -> Unit,
    modifier: Modifier = Modifier
) {
    when (activeRoute) {
        SubRoute.None -> Unit
        SubRoute.MoreMenu -> MoreScreen(
            onOpenPlanning = { navigateToSubRoute(SubRoute.Planning(null)) },
            onOpenCustomizeDashboard = { navigateToSubRoute(SubRoute.DashboardCustomization) },
            onOpenQuoteLibrary = { navigateToSubRoute(SubRoute.QuoteLibrary) },
            onOpenRoutineAssistant = { navigateToSubRoute(SubRoute.RoutineAssistant(0)) },
            onOpenWidgets = { navigateToSubRoute(SubRoute.WidgetsHub) },
            onOpenSearch = { navigateToSubRoute(SubRoute.GlobalSearch) },
            onOpenSettings = { navigateToSubRoute(SubRoute.Settings) },
            onOpenBackup = { navigateToSubRoute(SubRoute.Backup) },
            onOpenInboxBridge = { navigateToSubRoute(SubRoute.InboxBridge) },
            onOpenCrmLeads = { navigateToSubRoute(SubRoute.CrmLeads) },
            onOpenDiagnostics = { navigateToSubRoute(SubRoute.Diagnostics) },
            onBack = popSubRoute,
            modifier = modifier
        )
        is SubRoute.Planning -> PlanningGoalsScreen(
            goals = filteredPersonalGoals,
            allGoals = allPersonalGoals,
            categories = categories,
            allTasks = allTasks,
            allProjects = allProjects,
            filter = goalsFilter,
            initialSelectedGoalId = activeRoute.initialGoalId,
            onBack = popSubRoute,
            onStatusFilterChange = viewModel::setGoalsStatusFilter,
            onCategoryFilterChange = viewModel::setGoalsCategoryFilter,
            onSearchQueryChange = viewModel::setGoalsSearchQuery,
            onSaveGoal = { id, title, desc, catId, targetAt, status, mode, manualPct, notes ->
                viewModel.savePersonalGoal(id, title, desc, catId, targetAt, status, mode, manualPct, notes)
            },
            onUpdateGoalStatus = viewModel::updatePersonalGoalStatus,
            onAddProgressLog = viewModel::addGoalProgressLog,
            onDeleteGoal = { goalId -> viewModel.deletePersonalGoal(goalId) },
            onSaveMilestone = { id, goalId, title, desc, dueAt ->
                viewModel.saveMilestone(id, goalId, title, desc, dueAt)
            },
            onToggleMilestone = viewModel::toggleMilestoneCompleted,
            onDeleteMilestone = viewModel::deleteMilestone,
            onLinkTaskToGoal = viewModel::linkTaskToGoal,
            onLinkProjectToGoal = viewModel::linkProjectToGoal,
            onOpenTask = { onOpenTaskEditor(it, null) },
            onToggleTaskComplete = viewModel::toggleTaskCompletion,
            onOpenProject = { onOpenEditor(ActiveEditor.ProjectEditor(it)) },
            modifier = modifier
        )
        SubRoute.DashboardCustomization -> DashboardCustomizationScreen(
            personalization = personalizationSettings,
            blocks = dashboard.blocks,
            onBack = popSubRoute,
            onToggleBlock = viewModel::toggleDashboardBlock,
            onMoveBlock = viewModel::moveDashboardBlock,
            onUpdateBlockConfig = viewModel::updateDashboardBlockConfig,
            onToggleCompactMode = { compact ->
                viewModel.saveGreetingAndPresentation(
                    personalizationSettings.greetingEnabled,
                    personalizationSettings.greetingTemplate,
                    personalizationSettings.dateFormatPattern,
                    personalizationSettings.showDailyQuoteOnDashboard,
                    compact,
                    personalizationSettings.showMetricSummaryOnDashboard
                )
            },
            onToggleMetricSummary = { showSummary ->
                viewModel.saveGreetingAndPresentation(
                    personalizationSettings.greetingEnabled,
                    personalizationSettings.greetingTemplate,
                    personalizationSettings.dateFormatPattern,
                    personalizationSettings.showDailyQuoteOnDashboard,
                    personalizationSettings.compactDashboardMode,
                    showSummary
                )
            },
            onOpenQuoteLibrary = { navigateToSubRoute(SubRoute.QuoteLibrary) },
            onOpenMarketTickerConfig = { navigateToSubRoute(SubRoute.MarketTickerConfig) },
            onResetToDefault = viewModel::resetDashboardToDefault,
            modifier = modifier
        )
        SubRoute.MarketTickerConfig -> MarketTickerConfigScreen(
            usdBrlQuoteState = usdBrlQuoteState,
            marketQuoteStates = marketQuoteStates,
            favoriteCodes = marketFavoriteCodes,
            onToggleFavorite = viewModel::toggleMarketFavorite,
            onOpenMarket = {
                navigateToSubRoute(SubRoute.None)
                onSelectFinanceSegment(FinanceHubSegment.MARKET)
                onSelectMainTab(MainTab.FINANCE)
            },
            onBack = popSubRoute,
            modifier = modifier
        )
        SubRoute.QuoteLibrary -> QuoteLibraryScreen(
            quotes = quotes,
            dailyQuoteSelection = dashboard.dailyQuoteSelection,
            showDailyQuoteOnDashboard = personalizationSettings.showDailyQuoteOnDashboard,
            onBack = popSubRoute,
            onToggleShowOnDashboard = { showQuote ->
                viewModel.saveGreetingAndPresentation(
                    personalizationSettings.greetingEnabled,
                    personalizationSettings.greetingTemplate,
                    personalizationSettings.dateFormatPattern,
                    showQuote,
                    personalizationSettings.compactDashboardMode,
                    personalizationSettings.showMetricSummaryOnDashboard
                )
            },
            onSaveQuote = { id, text, author, active ->
                viewModel.saveQuote(id, text, author, active)
            },
            onToggleQuoteActive = viewModel::toggleQuoteActive,
            onDeleteQuote = viewModel::deleteQuote,
            onImportQuotes = viewModel::importQuotesFromText,
            onExportQuotesJson = viewModel::exportQuotesJson,
            onQuotesExported = viewModel::notifyQuotesExported,
            onLogError = viewModel::logUiError,
            modifier = modifier
        )
        SubRoute.WidgetsHub -> WidgetsHubScreen(
            onBack = popSubRoute,
            onNotifyMessage = viewModel::emitMessage,
            modifier = modifier
        )
        is SubRoute.RoutineAssistant -> RoutineAssistantScreen(
            dailyBriefing = dailyBriefing,
            nightReview = nightReview,
            routineSettings = routineSettings,
            reminders = reminders,
            briefingHistory = briefingHistory,
            initialTabIndex = activeRoute.initialTabIndex,
            onBack = popSubRoute,
            onMarkBriefingReviewed = viewModel::markBriefingReviewed,
            onOpenTask = { onOpenTaskEditor(it, null) },
            onToggleTaskComplete = viewModel::toggleTaskCompletion,
            onPostponeTaskToTomorrow = viewModel::postponeTaskToTomorrow,
            onOpenAppointment = onOpenAppointmentEditor,
            onOpenEvent = onOpenEventDetail,
            onOpenTransaction = onOpenTransactionDetail,
            onSettleTransaction = viewModel::settleTransaction,
            onPostponeTransactionToTomorrow = viewModel::postponeTransactionToTomorrow,
            onOpenFinanceCards = onOpenFinanceCards,
            onSaveRoutineSettings = viewModel::saveRoutineSettings,
            onSnoozeReminder = { remId -> viewModel.snoozeReminder(remId, 15) },
            onCancelReminder = viewModel::cancelReminder,
            onSendTestNotification = viewModel::sendTestNotification,
            onRescheduleAllReminders = viewModel::rescheduleAllReminders,
            modifier = modifier
        )
        SubRoute.GlobalSearch -> GlobalSearchScreen(
            query = globalSearchQuery,
            results = globalSearchResults,
            onQueryChange = viewModel::setGlobalSearchQuery,
            onBack = popSubRoute,
            onOpenTask = { onOpenTaskEditor(it, null) },
            onToggleTaskComplete = viewModel::toggleTaskCompletion,
            onOpenProject = { onOpenEditor(ActiveEditor.ProjectEditor(it)) },
            onOpenGoal = { goalId -> navigateToSubRoute(SubRoute.Planning(goalId)) },
            onOpenAppointment = onOpenAppointmentEditor,
            onOpenEvent = onOpenEventDetail,
            onOpenTransaction = onOpenTransactionDetail,
            onToggleSettleTransaction = viewModel::settleTransaction,
            onOpenFinanceCards = onOpenFinanceCards,
            onOpenCrmLeads = { navigateToSubRoute(SubRoute.CrmLeads) },
            modifier = modifier
        )
        SubRoute.Settings -> SettingsScreen(
            settings = settings,
            personalization = personalizationSettings,
            routineSettings = routineSettings,
            categories = categories,
            factoryResetState = factoryResetState,
            onBack = popSubRoute,
            onSaveSettings = viewModel::saveSettings,
            onSaveGreetingAndPresentation = viewModel::saveGreetingAndPresentation,
            onOpenCustomizeDashboard = { navigateToSubRoute(SubRoute.DashboardCustomization) },
            onOpenQuoteLibrary = { navigateToSubRoute(SubRoute.QuoteLibrary) },
            onResetDashboardToDefault = viewModel::resetDashboardToDefault,
            onEditDeclaredBalance = { onOpenEditor(ActiveEditor.DeclaredBalance) },
            onOpenRoutineAssistant = { tabIdx -> navigateToSubRoute(SubRoute.RoutineAssistant(tabIdx)) },
            onOpenWidgets = { navigateToSubRoute(SubRoute.WidgetsHub) },
            onOpenBackup = { navigateToSubRoute(SubRoute.Backup) },
            onOpenDiagnostics = { navigateToSubRoute(SubRoute.Diagnostics) },
            onSaveCategory = { id, name, hex -> viewModel.saveCategory(id, name, hex) },
            onDeleteCategory = viewModel::deleteCategory,
            onGenerateBackupJson = viewModel::generateBackupJson,
            onNotifyBackupExported = viewModel::notifyBackupExported,
            onTriggerFactoryReset = viewModel::triggerFactoryReset,
            onDismissFactoryResetFeedback = viewModel::dismissFactoryResetFeedback,
            onLogError = viewModel::logUiError,
            modifier = modifier
        )
        SubRoute.Backup -> BackupScreen(
            backupState = backupState,
            onBack = popSubRoute,
            onGenerateBackupJson = viewModel::generateBackupJson,
            onNotifyExported = viewModel::notifyBackupExported,
            onSelectImportMode = viewModel::setBackupImportMode,
            onInspectBackupJson = { rawJson, mode -> viewModel.inspectBackupJson(rawJson, mode) },
            onConfirmRestore = viewModel::confirmRestoreBackup,
            onConfirmMerge = viewModel::confirmMergeBackup,
            onDismissDialogs = viewModel::dismissBackupDialogs,
            onLogError = viewModel::logUiError,
            modifier = modifier
        )
        SubRoute.InboxBridge -> NexusInboxScreen(
            config = inboxConfig,
            hasSavedToken = inboxHasToken,
            isBusy = inboxIsBusy,
            pendingCheck = inboxPendingCheck,
            lastConnectionTest = inboxLastConnectionTest,
            lastUpdateLog = inboxLastUpdateLog,
            updateLogs = inboxUpdateLogs,
            onBack = popSubRoute,
            onSaveConfig = viewModel::saveInboxConfig,
            onClearToken = viewModel::clearInboxToken,
            onTestConnection = viewModel::testInboxConnection,
            onCheckInboxNow = viewModel::checkInboxNow,
            onConfirmImport = viewModel::confirmInboxImport,
            onDiscardPreview = viewModel::discardInboxPreview,
            onDismissLastSummary = viewModel::dismissInboxLastSummary,
            modifier = modifier
        )
        SubRoute.CrmLeads -> NotyrCrmScreen(
            onBack = popSubRoute,
            onNotify = viewModel::emitMessage,
            modifier = modifier
        )
        SubRoute.Diagnostics -> DiagnosticsScreen(
            tableCounts = tableCounts,
            errorLogs = errorLogs,
            auditHistory = auditHistory,
            onBack = popSubRoute,
            onClearErrorLogs = viewModel::clearErrorLogs,
            onCopied = { viewModel.emitMessage("Relatório copiado para a área de transferência") },
            modifier = modifier
        )
        is SubRoute.MarketAssetDetail -> {
            val assetHistories = marketHistoryStates[activeRoute.assetCode].orEmpty()
            MarketAssetDetailScreen(
                assetCode = activeRoute.assetCode,
                quoteStates = marketQuoteStates,
                historyStates = assetHistories,
                isFavorite = activeRoute.assetCode in marketFavoriteCodes,
                alerts = marketAlerts.filter { it.assetCode == activeRoute.assetCode },
                onRefreshAsset = { code -> viewModel.refreshMarketAsset(code, manual = true) },
                onLoadHistory = { code, range, manual ->
                    viewModel.loadMarketHistory(code, range, manual)
                },
                onToggleFavorite = viewModel::toggleMarketFavorite,
                onCreateAlert = viewModel::createMarketAlert,
                onUpdateAlert = viewModel::updateMarketAlert,
                onToggleAlertActive = viewModel::toggleMarketAlertActive,
                onDeleteAlert = viewModel::deleteMarketAlert,
                onBack = popSubRoute,
                modifier = modifier
            )
        }
    }
}
