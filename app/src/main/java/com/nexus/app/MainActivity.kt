package com.nexus.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.notifications.NexusNotificationScheduler
import com.nexus.app.ui.FinanceTabMode
import com.nexus.app.ui.NexusViewModel
import com.nexus.app.ui.TasksTabMode
import com.nexus.app.ui.components.FloatingDockTabItem
import com.nexus.app.ui.components.NexusFloatingGlassDock
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusSnackbar
import com.nexus.app.ui.components.NexusWordmark
import com.nexus.app.ui.screens.agenda.AgendaScreen
import com.nexus.app.ui.screens.AppointmentEditorSheet
import com.nexus.app.ui.screens.BackupScreen
import com.nexus.app.ui.screens.DashboardCustomizationScreen
import com.nexus.app.ui.screens.DiagnosticsScreen
import com.nexus.app.ui.screens.events.EventEditorSheet
import com.nexus.app.ui.screens.events.EventsScreen
import com.nexus.app.ui.screens.GeminiSmartInputSheet
import com.nexus.app.ui.screens.events.EventFullDetailScreen
import com.nexus.app.ui.screens.finance.FinanceHubScreen
import com.nexus.app.ui.screens.finance.FinanceHubSegment
import com.nexus.app.ui.screens.finance.TransactionFullDetailScreen
import com.nexus.app.ui.screens.finance.editors.BudgetEditorDialog
import com.nexus.app.ui.screens.finance.editors.CreditCardEditorSheet
import com.nexus.app.ui.screens.finance.editors.DeclaredBalanceDialog
import com.nexus.app.ui.screens.finance.editors.FinancialGoalEditorDialog
import com.nexus.app.ui.screens.finance.editors.InstallmentPurchaseEditorSheet
import com.nexus.app.ui.screens.finance.editors.LoanEditorSheet
import com.nexus.app.ui.screens.finance.editors.LoanPaymentDialog
import com.nexus.app.ui.screens.finance.editors.RecurringRuleEditorSheet
import com.nexus.app.ui.screens.finance.editors.TransactionEditorSheet
import com.nexus.app.ui.screens.tasks.TaskFullDetailScreen
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.ui.screens.GlobalSearchScreen
import com.nexus.app.ui.screens.home.HomeScreen
import com.nexus.app.ui.screens.market.MarketAssetDetailScreen
import com.nexus.app.ui.screens.MarketTickerConfigScreen
import com.nexus.app.ui.screens.MoreScreen
import com.nexus.app.ui.screens.NexusInboxScreen
import com.nexus.app.ui.screens.QuoteLibraryScreen
import com.nexus.app.ui.screens.RoutineAssistantScreen
import com.nexus.app.ui.screens.SettingsScreen
import com.nexus.app.ui.screens.TaskEditorSheet
import com.nexus.app.ui.screens.TasksAndProjectsScreen
import com.nexus.app.ui.screens.WidgetsHubScreen
import com.nexus.app.ui.screens.editors.ProjectEditorSheet
import com.nexus.app.ui.screens.editors.QuickAddChooserSheet
import com.nexus.app.ui.screens.planning.PersonalGoalEditorSheet
import com.nexus.app.ui.screens.planning.PlanningGoalsScreen
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusTheme
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import com.nexus.app.ui.theme.isReducedMotionEnabled
import com.nexus.app.widgets.NexusWidgetNavigation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class MainTab(val label: String) {
    HOME("Início"),
    AGENDA("Agenda"),
    TASKS("Tarefas"),
    FINANCE("Finanças"),
    EVENTS("Eventos")
}

private val BOTTOM_NAV_TAB_ORDER = listOf(
    MainTab.TASKS,
    MainTab.AGENDA,
    MainTab.HOME,
    MainTab.FINANCE,
    MainTab.EVENTS
)

sealed interface SubRoute {
    data object None : SubRoute
    data object MoreMenu : SubRoute
    data object WidgetsHub : SubRoute
    data object GlobalSearch : SubRoute
    data object Settings : SubRoute
    data object Backup : SubRoute
    data object InboxBridge : SubRoute
    data object Diagnostics : SubRoute
    data class RoutineAssistant(val initialTabIndex: Int = 0) : SubRoute
    data class Planning(val initialGoalId: String? = null) : SubRoute
    data class MarketAssetDetail(val assetCode: String) : SubRoute
    data object MarketTickerConfig : SubRoute
    data object DashboardCustomization : SubRoute
    data object QuoteLibrary : SubRoute
}

private fun SubRoute.toBackSubRouteKind(): BackSubRouteKind = when (this) {
    SubRoute.None -> BackSubRouteKind.NONE
    SubRoute.MoreMenu,
    SubRoute.GlobalSearch,
    SubRoute.DashboardCustomization,
    SubRoute.MarketTickerConfig,
    is SubRoute.MarketAssetDetail,
    is SubRoute.RoutineAssistant -> BackSubRouteKind.TOP_LEVEL_SUBROUTE
    is SubRoute.Planning,
    SubRoute.QuoteLibrary,
    SubRoute.WidgetsHub,
    SubRoute.Settings,
    SubRoute.Backup,
    SubRoute.InboxBridge,
    SubRoute.Diagnostics -> BackSubRouteKind.MORE_CHILD_SUBROUTE
}

sealed interface ActiveDetail {
    data object None : ActiveDetail
    data class TaskDetail(val taskId: String) : ActiveDetail
    data class EventDetail(val eventId: String) : ActiveDetail
    data class TransactionDetail(val transactionId: String) : ActiveDetail
}

sealed interface ActiveEditor {
    data object None : ActiveEditor
    data object QuickAddChooser : ActiveEditor
    data class TaskEditor(val taskId: String?, val initialEventId: String? = null) : ActiveEditor
    data class AppointmentEditor(val appointmentId: String?) : ActiveEditor
    data class ProjectEditor(val projectId: String?) : ActiveEditor
    data class EventEditor(val eventId: String?) : ActiveEditor
    data class TransactionEditor(
        val transactionId: String?,
        val initialType: TransactionType = TransactionType.EXPENSE,
        val initialEventId: String? = null,
        val initialTaskId: String? = null,
        val initialDescription: String? = null,
        val initialCategoryId: String? = null,
        val requireExplicitPaymentMethod: Boolean = false
    ) : ActiveEditor
    data class CreditCardEditor(val card: CreditCardEntity?) : ActiveEditor
    data object InstallmentEditor : ActiveEditor
    data object RecurringEditor : ActiveEditor
    data class LoanEditor(val loan: LoanEntity?) : ActiveEditor
    data class LoanPayment(val loan: LoanEntity) : ActiveEditor
    data object DeclaredBalance : ActiveEditor
    data class BudgetEditor(
        val categoryId: String? = null,
        val limitCents: Long? = null
    ) : ActiveEditor
    data class FinancialGoalEditor(val goal: FinancialGoalEntity?) : ActiveEditor
    data class PersonalGoalEditor(val goalId: String?) : ActiveEditor
}

class MainActivity : ComponentActivity() {
    private val incomingIntentFlow = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NexusVisualPreferencesStore.init(applicationContext)
        incomingIntentFlow.value = intent

        val appContainer = (application as NexusApplication).container
        setContent {
            val viewModel: NexusViewModel = viewModel(
                factory = NexusViewModel.Factory(
                    repository = appContainer.repository,
                    marketQuoteRepository = appContainer.marketQuoteRepository,
                    marketHistoryRepository = appContainer.marketHistoryRepository,
                    marketWatchlistRepository = appContainer.marketWatchlistRepository,
                    marketAlertRepository = appContainer.marketAlertRepository,
                    inboxRepository = appContainer.inboxRepository
                )
            )
            val incomingIntent by incomingIntentFlow.collectAsStateWithLifecycle()
            NexusAppRoot(
                viewModel = viewModel,
                repository = appContainer.repository,
                incomingIntent = incomingIntent,
                onIntentConsumed = { incomingIntentFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntentFlow.value = intent
    }
}

@Composable
private fun NexusAppRoot(
    viewModel: NexusViewModel,
    repository: com.nexus.app.data.repository.NexusRepository,
    incomingIntent: Intent?,
    onIntentConsumed: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val allTasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val filteredTasks by viewModel.filteredTasks.collectAsStateWithLifecycle()
    val tasksFilter by viewModel.tasksFilter.collectAsStateWithLifecycle()
    val allProjects by viewModel.allProjects.collectAsStateWithLifecycle()
    val allEvents by viewModel.allEvents.collectAsStateWithLifecycle()
    val taskRecurrences by viewModel.taskRecurrences.collectAsStateWithLifecycle()
    val allAgendaItems by viewModel.allAgendaItems.collectAsStateWithLifecycle()
    val agendaOccurrences by viewModel.agendaOccurrences.collectAsStateWithLifecycle()
    val allScheduleChecklists by viewModel.allScheduleChecklists.collectAsStateWithLifecycle()
    val agendaFilter by viewModel.agendaFilter.collectAsStateWithLifecycle()
    val financeSummary by viewModel.financeSummary.collectAsStateWithLifecycle()
    val financeDashboardData by viewModel.financeDashboardData.collectAsStateWithLifecycle()
    val usdBrlQuoteState by viewModel.usdBrlQuoteState.collectAsStateWithLifecycle()
    val marketQuoteStates by viewModel.marketQuoteStates.collectAsStateWithLifecycle()
    val marketHistoryStates by viewModel.marketHistoryStates.collectAsStateWithLifecycle()
    val marketFavoriteCodes by viewModel.marketFavoriteCodes.collectAsStateWithLifecycle()
    val marketAlerts by viewModel.marketAlerts.collectAsStateWithLifecycle()
    val filteredTransactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val financeFilter by viewModel.financeFilter.collectAsStateWithLifecycle()
    val cardsWithStatements by viewModel.cardsWithStatements.collectAsStateWithLifecycle()
    val installmentPurchases by viewModel.installmentPurchases.collectAsStateWithLifecycle()
    val recurringRules by viewModel.recurringRules.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val financialGoals by viewModel.financialGoals.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val auditHistory by viewModel.auditHistory.collectAsStateWithLifecycle()
    val globalSearchQuery by viewModel.globalSearchQuery.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val tableCounts by viewModel.tableCounts.collectAsStateWithLifecycle()
    val errorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val factoryResetState by viewModel.factoryResetState.collectAsStateWithLifecycle()
    val routineSettings by viewModel.routineSettings.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val briefingHistory by viewModel.briefingHistory.collectAsStateWithLifecycle()
    val dailyBriefing by viewModel.dailyBriefing.collectAsStateWithLifecycle()
    val nightReview by viewModel.nightReview.collectAsStateWithLifecycle()
    val personalizationSettings by viewModel.personalizationSettings.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val allPersonalGoals by viewModel.allPersonalGoals.collectAsStateWithLifecycle()
    val filteredPersonalGoals by viewModel.filteredPersonalGoals.collectAsStateWithLifecycle()
    val goalsFilter by viewModel.goalsFilter.collectAsStateWithLifecycle()
    val inboxConfig by viewModel.inboxConfig.collectAsStateWithLifecycle()
    val inboxHasToken by viewModel.inboxHasToken.collectAsStateWithLifecycle()
    val inboxIsBusy by viewModel.inboxIsBusy.collectAsStateWithLifecycle()
    val inboxPendingCheck by viewModel.inboxPendingCheck.collectAsStateWithLifecycle()
    val inboxLastConnectionTest by viewModel.inboxLastConnectionTest.collectAsStateWithLifecycle()
    val inboxLastUpdateLog by viewModel.inboxLastUpdateLog.collectAsStateWithLifecycle()
    val inboxUpdateLogs by viewModel.inboxUpdateLogs.collectAsStateWithLifecycle()

    NexusTheme(darkTheme = settings.darkTheme) {
        val palette = LocalNexusPalette.current
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
        var financeHubSegment by rememberSaveable { mutableStateOf(FinanceHubSegment.PERSONAL) }
        var showGeminiSmartSheet by remember { mutableStateOf(false) }
        var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
        val subRouteStack = remember { mutableStateListOf<SubRoute>() }
        var activeDetail by remember { mutableStateOf<ActiveDetail>(ActiveDetail.None) }
        var activeEditor by remember { mutableStateOf<ActiveEditor>(ActiveEditor.None) }
        var loadedAppointment by remember { mutableStateOf<AppointmentEntity?>(null) }
        var loadedAppointmentRecurrence by remember { mutableStateOf<TaskRecurrenceEntity?>(null) }
        var loadedEventFallback by remember { mutableStateOf<EventEntity?>(null) }
        var loadedEventRecurrence by remember { mutableStateOf<TaskRecurrenceEntity?>(null) }
        var activeEditorDirty by remember { mutableStateOf(false) }
        var showEditorDiscardDialog by remember { mutableStateOf(false) }

        val virtualRecurringEvents = remember(allAgendaItems, cardsWithStatements) {
            allAgendaItems
                .filterIsInstance<AgendaItem.EventItem>()
                .filter { it.isVirtualRecurrence }
                .distinctBy { it.event.id }
                .map { item ->
                    EventWithDetails(
                        event = item.event,
                        category = item.category,
                        creditCard = item.event.creditCardId?.let { cardId ->
                            cardsWithStatements.firstOrNull { it.card.id == cardId }?.card
                        },
                        linkedTasks = emptyList(),
                        linkedTransactions = emptyList()
                    )
                }
        }

        val navigateToSubRoute: (SubRoute) -> Unit = { target ->
            if (target == SubRoute.None) {
                subRouteStack.clear()
                subRoute = SubRoute.None
            } else if (target != subRoute) {
                if (subRoute != SubRoute.None) {
                    subRouteStack.add(subRoute)
                }
                subRoute = target
            }
        }
        val popSubRoute: () -> Unit = {
            subRoute = if (subRouteStack.isNotEmpty()) {
                subRouteStack.removeAt(subRouteStack.lastIndex)
            } else {
                SubRoute.None
            }
        }

        LaunchedEffect(activeEditor) {
            activeEditorDirty = false
            showEditorDiscardDialog = false
        }

        BackHandler(
            enabled = activeDetail != ActiveDetail.None ||
                activeEditor != ActiveEditor.None ||
                subRoute != SubRoute.None ||
                currentTab != MainTab.HOME
        ) {
            if (activeDetail != ActiveDetail.None && activeEditor == ActiveEditor.None) {
                activeDetail = ActiveDetail.None
                return@BackHandler
            }
            val resolvedSubRouteKind = when {
                subRoute == SubRoute.None -> BackSubRouteKind.NONE
                subRouteStack.lastOrNull() == SubRoute.MoreMenu -> BackSubRouteKind.MORE_CHILD_SUBROUTE
                else -> subRoute.toBackSubRouteKind()
            }
            val action = resolveBackAction(
                BackNavigationState(
                    hasOpenEditor = activeEditor != ActiveEditor.None,
                    editorHasUnsavedChanges = activeEditorDirty,
                    subRouteKind = resolvedSubRouteKind,
                    currentTab = if (currentTab == MainTab.HOME) BackTabKind.HOME else BackTabKind.OTHER
                )
            )
            when (action) {
                BackAction.CLOSE_EDITOR -> activeEditor = ActiveEditor.None
                BackAction.CONFIRM_DISCARD_EDITOR -> showEditorDiscardDialog = true
                BackAction.RETURN_TO_MORE_MENU,
                BackAction.RETURN_FROM_SUBROUTE -> popSubRoute()
                BackAction.RETURN_TO_HOME_TAB -> currentTab = MainTab.HOME
                BackAction.ALLOW_SYSTEM_EXIT -> Unit
            }
        }

        LaunchedEffect(Unit) {
            viewModel.refreshAllMarketQuotes(manual = false)
        }

        LaunchedEffect(Unit) {
            viewModel.snackbarEvents.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }

        val openTaskDetail: (String) -> Unit = { taskId ->
            val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(taskId)
            if (virtualPair != null) {
                viewModel.openOrMaterializeRecurringOccurrence(
                    recurrenceId = virtualPair.first,
                    occurrenceDateIso = virtualPair.second
                ) { materializedId ->
                    activeDetail = ActiveDetail.TaskDetail(materializedId)
                }
            } else {
                activeDetail = ActiveDetail.TaskDetail(taskId)
            }
        }

        val openEventDetail: (String) -> Unit = { eventId ->
            val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(eventId)
            if (virtualPair != null) {
                viewModel.openOrMaterializeRecurringEventOccurrence(
                    recurrenceId = virtualPair.first,
                    occurrenceDateIso = virtualPair.second
                ) { materializedId ->
                    activeDetail = ActiveDetail.EventDetail(materializedId)
                }
            } else {
                activeDetail = ActiveDetail.EventDetail(eventId)
            }
        }

        val openTransactionDetail: (String) -> Unit = { txId ->
            activeDetail = ActiveDetail.TransactionDetail(txId)
        }

        val openTaskEditor: (String?, String?) -> Unit = { taskId, initialEventId ->
            if (taskId == null) {
                activeEditor = ActiveEditor.TaskEditor(null, initialEventId)
            } else {
                val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(taskId)
                if (virtualPair != null) {
                    viewModel.openOrMaterializeRecurringOccurrence(
                        recurrenceId = virtualPair.first,
                        occurrenceDateIso = virtualPair.second
                    ) { materializedId ->
                        activeEditor = ActiveEditor.TaskEditor(materializedId, initialEventId)
                    }
                } else {
                    activeEditor = ActiveEditor.TaskEditor(taskId, initialEventId)
                }
            }
        }

        val openAppointmentEditor: (String?) -> Unit = { apptId ->
            if (apptId == null) {
                loadedAppointment = null
                loadedAppointmentRecurrence = null
                activeEditor = ActiveEditor.AppointmentEditor(null)
            } else {
                val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(apptId)
                if (virtualPair != null) {
                    viewModel.openOrMaterializeRecurringAppointmentOccurrence(
                        recurrenceId = virtualPair.first,
                        occurrenceDateIso = virtualPair.second
                    ) { materializedId ->
                        scope.launch {
                            val loaded = repository.getAppointmentById(materializedId)
                            loadedAppointment = loaded
                            loadedAppointmentRecurrence = (loaded?.recurrenceId ?: virtualPair.first)
                                .let { repository.getTaskRecurrenceById(it) }
                            activeEditor = ActiveEditor.AppointmentEditor(materializedId)
                        }
                    }
                } else {
                    scope.launch {
                        val loaded = repository.getAppointmentById(apptId)
                        loadedAppointment = loaded
                        loadedAppointmentRecurrence = loaded?.recurrenceId?.let {
                            repository.getTaskRecurrenceById(it)
                        }
                        activeEditor = ActiveEditor.AppointmentEditor(apptId)
                    }
                }
            }
        }

        val openEventEditor: (String?) -> Unit = { eventId ->
            if (eventId == null) {
                loadedEventFallback = null
                loadedEventRecurrence = null
                activeEditor = ActiveEditor.EventEditor(null)
            } else {
                val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(eventId)
                if (virtualPair != null) {
                    viewModel.openOrMaterializeRecurringEventOccurrence(
                        recurrenceId = virtualPair.first,
                        occurrenceDateIso = virtualPair.second
                    ) { materializedId ->
                        scope.launch {
                            val loaded = repository.getEventById(materializedId)
                            loadedEventFallback = loaded
                            loadedEventRecurrence = (loaded?.recurrenceId ?: virtualPair.first)
                                .let { repository.getTaskRecurrenceById(it) }
                            activeEditor = ActiveEditor.EventEditor(materializedId)
                        }
                    }
                } else {
                    scope.launch {
                        val loaded = repository.getEventById(eventId)
                        loadedEventFallback = loaded
                        loadedEventRecurrence = loaded?.recurrenceId?.let {
                            repository.getTaskRecurrenceById(it)
                        }
                        activeEditor = ActiveEditor.EventEditor(eventId)
                    }
                }
            }
        }

        val openFinanceCards: () -> Unit = {
            navigateToSubRoute(SubRoute.None)
            currentTab = MainTab.FINANCE
            financeHubSegment = FinanceHubSegment.PERSONAL
            viewModel.setFinanceTabMode(FinanceTabMode.CONTROL)
        }

        LaunchedEffect(incomingIntent) {
            val extrasIntent = incomingIntent ?: return@LaunchedEffect
            val openRoutine = extrasIntent.getBooleanExtra(NexusNotificationScheduler.EXTRA_OPEN_ROUTINE, false)
            val openInbox = extrasIntent.getBooleanExtra(NexusNotificationScheduler.EXTRA_OPEN_INBOX, false)
            val marketAssetCode = extrasIntent.getStringExtra(NexusNotificationScheduler.EXTRA_MARKET_ASSET_CODE)
            val sourceTypeRaw = extrasIntent.getStringExtra(NexusNotificationScheduler.EXTRA_SOURCE_TYPE)
            val sourceId = extrasIntent.getStringExtra(NexusNotificationScheduler.EXTRA_SOURCE_ID)
            val sourceType = sourceTypeRaw?.let { runCatching { ReminderSourceType.valueOf(it) }.getOrNull() }

            val widgetUri = extrasIntent.data
            val widgetTargetFromUri = widgetUri?.takeIf {
                it.scheme == NexusWidgetNavigation.SCHEME && it.host == NexusWidgetNavigation.HOST
            }?.pathSegments?.firstOrNull()
            val widgetRecordFromUri = widgetUri?.takeIf {
                it.scheme == NexusWidgetNavigation.SCHEME && it.host == NexusWidgetNavigation.HOST
            }?.pathSegments?.getOrNull(1)
            val widgetDateFromUri = widgetUri?.takeIf {
                it.scheme == NexusWidgetNavigation.SCHEME && it.host == NexusWidgetNavigation.HOST
            }?.getQueryParameter("date")

            val widgetTarget = extrasIntent.getStringExtra(NexusWidgetNavigation.EXTRA_WIDGET_TARGET) ?: widgetTargetFromUri
            val widgetRecordId = extrasIntent.getStringExtra(NexusWidgetNavigation.EXTRA_WIDGET_RECORD_ID) ?: widgetRecordFromUri
            val widgetDateIso = extrasIntent.getStringExtra(NexusWidgetNavigation.EXTRA_WIDGET_DATE_ISO) ?: widgetDateFromUri

            if (!marketAssetCode.isNullOrBlank()) {
                navigateToSubRoute(SubRoute.None)
                navigateToSubRoute(SubRoute.MarketAssetDetail(marketAssetCode))
                onIntentConsumed()
            } else if (openInbox) {
                navigateToSubRoute(SubRoute.None)
                navigateToSubRoute(SubRoute.MoreMenu)
                navigateToSubRoute(SubRoute.InboxBridge)
                onIntentConsumed()
            } else if (!marketAssetCode.isNullOrBlank()) {
                navigateToSubRoute(SubRoute.None)
                currentTab = MainTab.FINANCE
                financeHubSegment = FinanceHubSegment.MARKET
                navigateToSubRoute(SubRoute.MarketAssetDetail(marketAssetCode))
                onIntentConsumed()
            } else if (openRoutine || sourceType == ReminderSourceType.ROUTINE_MORNING || sourceType == ReminderSourceType.ROUTINE_NIGHT) {
                val tabIdx = if (sourceType == ReminderSourceType.ROUTINE_NIGHT) 1 else 0
                navigateToSubRoute(SubRoute.None)
                navigateToSubRoute(SubRoute.RoutineAssistant(tabIdx))
                onIntentConsumed()
            } else if (sourceType != null && !sourceId.isNullOrBlank()) {
                navigateToSubRoute(SubRoute.None)
                when (sourceType) {
                    ReminderSourceType.TASK -> {
                        currentTab = MainTab.TASKS
                        openTaskEditor(sourceId, null)
                    }
                    ReminderSourceType.APPOINTMENT -> {
                        currentTab = MainTab.AGENDA
                        openAppointmentEditor(sourceId)
                    }
                    ReminderSourceType.EVENT -> {
                        currentTab = MainTab.EVENTS
                        openEventEditor(sourceId)
                    }
                    ReminderSourceType.TRANSACTION -> {
                        currentTab = MainTab.FINANCE
                        activeEditor = ActiveEditor.TransactionEditor(sourceId)
                    }
                    ReminderSourceType.STATEMENT -> openFinanceCards()
                    ReminderSourceType.ROUTINE_MORNING -> navigateToSubRoute(SubRoute.RoutineAssistant(0))
                    ReminderSourceType.ROUTINE_NIGHT -> navigateToSubRoute(SubRoute.RoutineAssistant(1))
                }
                onIntentConsumed()
            } else if (!widgetTarget.isNullOrBlank()) {
                navigateToSubRoute(SubRoute.None)
                when (widgetTarget) {
                    NexusWidgetNavigation.TARGET_HOME -> {
                        currentTab = MainTab.HOME
                        activeEditor = ActiveEditor.None
                    }
                    NexusWidgetNavigation.TARGET_AGENDA -> {
                        widgetDateIso?.let { iso ->
                            runCatching { LocalDate.parse(iso) }.getOrNull()?.let(viewModel::setAgendaSelectedDate)
                        }
                        currentTab = MainTab.AGENDA
                        activeEditor = ActiveEditor.None
                    }
                    NexusWidgetNavigation.TARGET_TASKS -> {
                        currentTab = MainTab.TASKS
                        activeEditor = ActiveEditor.None
                    }
                    NexusWidgetNavigation.TARGET_FINANCE,
                    NexusWidgetNavigation.TARGET_FINANCE_CARDS -> {
                        financeHubSegment = FinanceHubSegment.PERSONAL
                        currentTab = MainTab.FINANCE
                        activeEditor = ActiveEditor.None
                    }
                    NexusWidgetNavigation.TARGET_EVENTS -> {
                        currentTab = MainTab.EVENTS
                        activeEditor = ActiveEditor.None
                    }
                    NexusWidgetNavigation.TARGET_APPOINTMENT -> {
                        currentTab = MainTab.AGENDA
                        if (!widgetRecordId.isNullOrBlank()) {
                            openAppointmentEditor(widgetRecordId)
                        }
                    }
                    NexusWidgetNavigation.TARGET_TASK -> {
                        currentTab = MainTab.TASKS
                        if (!widgetRecordId.isNullOrBlank()) {
                            openTaskEditor(widgetRecordId, null)
                        }
                    }
                    NexusWidgetNavigation.TARGET_TRANSACTION -> {
                        currentTab = MainTab.FINANCE
                        financeHubSegment = FinanceHubSegment.PERSONAL
                        if (!widgetRecordId.isNullOrBlank()) {
                            openTransactionDetail(widgetRecordId)
                        }
                    }
                    NexusWidgetNavigation.TARGET_EVENT -> {
                        currentTab = MainTab.EVENTS
                        if (!widgetRecordId.isNullOrBlank()) {
                            openEventEditor(widgetRecordId)
                        }
                    }
                }
                onIntentConsumed()
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = palette.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (subRoute == SubRoute.None) 92.dp else 16.dp
                        )
                ) { data ->
                    NexusSnackbar(snackbarData = data)
                }
            },
            topBar = {
                if (subRoute == SubRoute.None) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexusWordmark(
                            height = 17.dp,
                            color = palette.highlight,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val context = LocalContext.current
                            val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
                            val hasRoutineAttention = remember(dailyBriefing, dashboard) {
                                dailyBriefing.overdueBills.isNotEmpty() ||
                                    dailyBriefing.billsDueToday.isNotEmpty() ||
                                    dashboard.overdueTasks.isNotEmpty() ||
                                    (!dailyBriefing.isReviewedToday &&
                                        (dailyBriefing.todayAppointments.isNotEmpty() ||
                                            dailyBriefing.todayTasks.isNotEmpty()))
                            }
                            val bellRotation = if (hasRoutineAttention && !reducedMotion) {
                                val bellTransition = rememberInfiniteTransition(label = "RoutineBell")
                                val angle by bellTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 0f,
                                    animationSpec = infiniteRepeatable(
                                        animation = keyframes {
                                            durationMillis = 3600
                                            0f at 0
                                            -12f at 140
                                            12f at 280
                                            -9f at 420
                                            9f at 560
                                            -4f at 700
                                            0f at 840
                                            0f at 3600
                                        },
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "BellSwing"
                                )
                                angle
                            } else {
                                0f
                            }

                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                                onClick = { showGeminiSmartSheet = true }
                            ) {
                                NexusGeminiSparkleIcon(size = 14.dp, tint = palette.highlight)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "IA",
                                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary
                                )
                            }
                            NexusGlassPill(
                                contentPadding = PaddingValues(9.dp),
                                onClick = { navigateToSubRoute(SubRoute.RoutineAssistant(0)) }
                            ) {
                                Box {
                                    Icon(
                                        imageVector = if (hasRoutineAttention) {
                                            Icons.Outlined.NotificationsActive
                                        } else {
                                            Icons.Outlined.Notifications
                                        },
                                        contentDescription = "Assistente de Rotina",
                                        tint = if (hasRoutineAttention) palette.highlight else palette.textPrimary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .graphicsLayer {
                                                rotationZ = bellRotation
                                                transformOrigin = TransformOrigin(0.5f, 0.15f)
                                            }
                                    )
                                    if (hasRoutineAttention) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 2.dp, y = (-1).dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(palette.warning)
                                        )
                                    }
                                }
                            }
                            NexusGlassPill(
                                contentPadding = PaddingValues(9.dp),
                                onClick = { navigateToSubRoute(SubRoute.GlobalSearch) }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Pesquisa global",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            NexusGlassPill(
                                contentPadding = PaddingValues(9.dp),
                                onClick = { navigateToSubRoute(SubRoute.MoreMenu) }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreHoriz,
                                    contentDescription = "Mais opções",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)

            when (val activeRoute = subRoute) {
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
                    onOpenDiagnostics = { navigateToSubRoute(SubRoute.Diagnostics) },
                    onBack = popSubRoute,
                    modifier = contentModifier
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
                    onOpenTask = { openTaskEditor(it, null) },
                    onToggleTaskComplete = viewModel::toggleTaskCompletion,
                    onOpenProject = { activeEditor = ActiveEditor.ProjectEditor(it) },
                    modifier = contentModifier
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
                    modifier = contentModifier
                )
                SubRoute.MarketTickerConfig -> MarketTickerConfigScreen(
                    usdBrlQuoteState = usdBrlQuoteState,
                    marketQuoteStates = marketQuoteStates,
                    favoriteCodes = marketFavoriteCodes,
                    onToggleFavorite = viewModel::toggleMarketFavorite,
                    onOpenMarket = {
                        navigateToSubRoute(SubRoute.None)
                        financeHubSegment = FinanceHubSegment.MARKET
                        currentTab = MainTab.FINANCE
                    },
                    onBack = popSubRoute,
                    modifier = contentModifier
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
                    modifier = contentModifier
                )
                SubRoute.WidgetsHub -> WidgetsHubScreen(
                    onBack = popSubRoute,
                    onNotifyMessage = viewModel::emitMessage,
                    modifier = contentModifier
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
                    onOpenTask = { openTaskEditor(it, null) },
                    onToggleTaskComplete = viewModel::toggleTaskCompletion,
                    onPostponeTaskToTomorrow = viewModel::postponeTaskToTomorrow,
                    onOpenAppointment = openAppointmentEditor,
                    onOpenEvent = openEventDetail,
                    onOpenTransaction = openTransactionDetail,
                    onSettleTransaction = viewModel::settleTransaction,
                    onPostponeTransactionToTomorrow = viewModel::postponeTransactionToTomorrow,
                    onOpenFinanceCards = openFinanceCards,
                    onSaveRoutineSettings = viewModel::saveRoutineSettings,
                    onSnoozeReminder = { remId -> viewModel.snoozeReminder(remId, 15) },
                    onCancelReminder = viewModel::cancelReminder,
                    onSendTestNotification = viewModel::sendTestNotification,
                    onRescheduleAllReminders = viewModel::rescheduleAllReminders,
                    modifier = contentModifier
                )
                SubRoute.GlobalSearch -> GlobalSearchScreen(
                    query = globalSearchQuery,
                    results = globalSearchResults,
                    onQueryChange = viewModel::setGlobalSearchQuery,
                    onBack = popSubRoute,
                    onOpenTask = { openTaskEditor(it, null) },
                    onToggleTaskComplete = viewModel::toggleTaskCompletion,
                    onOpenProject = { activeEditor = ActiveEditor.ProjectEditor(it) },
                    onOpenGoal = { goalId -> navigateToSubRoute(SubRoute.Planning(goalId)) },
                    onOpenAppointment = openAppointmentEditor,
                    onOpenEvent = openEventDetail,
                    onOpenTransaction = openTransactionDetail,
                    onToggleSettleTransaction = viewModel::settleTransaction,
                    onOpenFinanceCards = openFinanceCards,
                    modifier = contentModifier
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
                    onEditDeclaredBalance = { activeEditor = ActiveEditor.DeclaredBalance },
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
                    modifier = contentModifier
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
                    modifier = contentModifier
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
                    modifier = contentModifier
                )
                SubRoute.Diagnostics -> DiagnosticsScreen(
                    tableCounts = tableCounts,
                    errorLogs = errorLogs,
                    auditHistory = auditHistory,
                    onBack = popSubRoute,
                    onClearErrorLogs = viewModel::clearErrorLogs,
                    onCopied = { viewModel.emitMessage("Relatório copiado para a área de transferência") },
                    modifier = contentModifier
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
                        modifier = contentModifier
                    )
                }
                SubRoute.None -> {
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
                                onOpenTasks = {
                                    currentTab = MainTab.TASKS
                                },
                                onOpenTasksOverdue = {
                                    viewModel.setTasksTabMode(TasksTabMode.OVERDUE)
                                    currentTab = MainTab.TASKS
                                },
                                onOpenTask = openTaskDetail,
                                onToggleTaskComplete = viewModel::toggleTaskCompletion,
                                onOpenAgenda = {
                                    currentTab = MainTab.AGENDA
                                },
                                onOpenAppointment = openAppointmentEditor,
                                onOpenEvent = openEventDetail,
                                onOpenFinance = {
                                    financeHubSegment = FinanceHubSegment.PERSONAL
                                    currentTab = MainTab.FINANCE
                                },
                                onOpenFinanceCards = {
                                    financeHubSegment = FinanceHubSegment.PERSONAL
                                    openFinanceCards()
                                },
                                onOpenTransaction = openTransactionDetail,
                                onQuickAdd = { activeEditor = ActiveEditor.QuickAddChooser },
                                usdBrlQuoteState = usdBrlQuoteState,
                                marketQuoteStates = marketQuoteStates,
                                marketFavoriteCodes = marketFavoriteCodes,
                                onOpenMarket = {
                                    financeHubSegment = FinanceHubSegment.MARKET
                                    currentTab = MainTab.FINANCE
                                },
                                onOpenMarketTickerConfig = {
                                    navigateToSubRoute(SubRoute.MarketTickerConfig)
                                },
                                modifier = contentModifier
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
                                onOpenAppointment = openAppointmentEditor,
                                onOpenTask = openTaskDetail,
                                onOpenEvent = openEventDetail,
                                onOpenTransaction = openTransactionDetail,
                                onOpenCards = openFinanceCards,
                                onOpenProject = { activeEditor = ActiveEditor.ProjectEditor(it) },
                                onCreateAppointment = { openAppointmentEditor(null) },
                                onOpenVirtualRecurringTask = { recId, dateIso ->
                                    viewModel.openOrMaterializeRecurringOccurrence(recId, dateIso) { materializedTaskId ->
                                        activeDetail = ActiveDetail.TaskDetail(materializedTaskId)
                                    }
                                },
                                onOpenVirtualRecurringAppointment = { recId, dateIso ->
                                    viewModel.openOrMaterializeRecurringAppointmentOccurrence(recId, dateIso) { materializedApptId ->
                                        openAppointmentEditor(materializedApptId)
                                    }
                                },
                                onOpenVirtualRecurringEvent = { recId, dateIso ->
                                    viewModel.openOrMaterializeRecurringEventOccurrence(recId, dateIso) { materializedEventId ->
                                        activeDetail = ActiveDetail.EventDetail(materializedEventId)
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
                                modifier = contentModifier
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
                                onOpenTask = openTaskDetail,
                                onToggleTaskComplete = viewModel::toggleTaskCompletion,
                                onUpdateTaskStatus = viewModel::updateTaskStatus,
                                onOpenProject = { activeEditor = ActiveEditor.ProjectEditor(it) },
                                onCreateTask = { openTaskEditor(null, null) },
                                onCreateProject = { activeEditor = ActiveEditor.ProjectEditor(null) },
                                onOpenPlanning = { navigateToSubRoute(SubRoute.Planning(null)) },
                                modifier = contentModifier
                            )
                            MainTab.FINANCE -> FinanceHubScreen(
                                selectedSegment = financeHubSegment,
                                onSegmentChange = { financeHubSegment = it },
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
                                onEditDeclaredBalance = { activeEditor = ActiveEditor.DeclaredBalance },
                                onCreateTransaction = { t ->
                                    activeEditor = ActiveEditor.TransactionEditor(null, initialType = t)
                                },
                                onOpenTransaction = openTransactionDetail,
                                onToggleSettleTransaction = viewModel::settleTransaction,
                                onCreateCard = { activeEditor = ActiveEditor.CreditCardEditor(null) },
                                onEditCard = { card -> activeEditor = ActiveEditor.CreditCardEditor(card) },
                                onCloseStatement = viewModel::closeCreditCardStatement,
                                onPayStatement = viewModel::payCreditCardStatement,
                                onCreateInstallment = { activeEditor = ActiveEditor.InstallmentEditor },
                                onSettleRemainingInstallments = viewModel::settleAllRemainingInstallments,
                                onDeleteInstallmentPurchase = viewModel::deleteInstallmentPurchase,
                                onCreateRecurring = { activeEditor = ActiveEditor.RecurringEditor },
                                onToggleRecurringActive = viewModel::toggleRecurringRuleActive,
                                onDeleteRecurringRule = viewModel::deleteRecurringRule,
                                onCreateBudget = { activeEditor = ActiveEditor.BudgetEditor() },
                                onEditBudget = { bp ->
                                    activeEditor = ActiveEditor.BudgetEditor(
                                        categoryId = bp.budget.categoryId,
                                        limitCents = bp.budget.limitCents
                                    )
                                },
                                onCopyPreviousMonthBudgets = viewModel::copyBudgetsFromPreviousMonth,
                                onDeleteBudget = viewModel::deleteBudget,
                                onCreateGoal = { activeEditor = ActiveEditor.FinancialGoalEditor(null) },
                                onEditGoal = { goal -> activeEditor = ActiveEditor.FinancialGoalEditor(goal) },
                                onUpdateGoalAmount = viewModel::updateFinancialGoalAmount,
                                onDeleteGoal = viewModel::deleteFinancialGoal,
                                onCreateLoan = { activeEditor = ActiveEditor.LoanEditor(null) },
                                onEditLoan = { loan -> activeEditor = ActiveEditor.LoanEditor(loan) },
                                onPayLoanInstallment = { loan -> activeEditor = ActiveEditor.LoanPayment(loan) },
                                onDeleteLoan = viewModel::deleteLoan,
                                onGenerateCsv = viewModel::generateFinancialCsv,
                                onCsvExported = viewModel::notifyCsvExported,
                                onLogError = viewModel::logUiError,
                                onOpenMarketTickerConfig = {
                                    navigateToSubRoute(SubRoute.MarketTickerConfig)
                                },
                                modifier = contentModifier
                            )
                            MainTab.EVENTS -> EventsScreen(
                                events = allEvents,
                                virtualRecurringEvents = virtualRecurringEvents,
                                onOpenEvent = openEventDetail,
                                onCreateEvent = { openEventEditor(null) },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }

        if (subRoute == SubRoute.None) {
            NexusFloatingGlassDock(
                tabs = BOTTOM_NAV_TAB_ORDER.map { tab ->
                    val (icon, selectedIcon) = when (tab) {
                        MainTab.TASKS -> Icons.Outlined.TaskAlt to Icons.Filled.TaskAlt
                        MainTab.AGENDA -> Icons.Outlined.CalendarMonth to Icons.Filled.CalendarMonth
                        MainTab.HOME -> Icons.Outlined.Home to Icons.Filled.Home
                        MainTab.FINANCE -> Icons.Outlined.AccountBalanceWallet to Icons.Filled.AccountBalanceWallet
                        MainTab.EVENTS -> Icons.Outlined.ConfirmationNumber to Icons.Filled.ConfirmationNumber
                    }
                    FloatingDockTabItem(
                        id = tab,
                        label = tab.label,
                        icon = icon,
                        selectedIcon = selectedIcon
                    )
                },
                selectedTab = currentTab,
                onSelectTab = { currentTab = it },
                onQuickAction = { activeEditor = ActiveEditor.QuickAddChooser },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        }

        when (val detail = activeDetail) {
            ActiveDetail.None -> Unit
            is ActiveDetail.TaskDetail -> {
                val taskItem = allTasks.firstOrNull { it.task.id == detail.taskId }
                if (taskItem == null) {
                    activeDetail = ActiveDetail.None
                } else {
                    TaskFullDetailScreen(
                        item = taskItem,
                        onBack = { activeDetail = ActiveDetail.None },
                        onToggleComplete = viewModel::toggleTaskCompletion,
                        onUpdateStatus = viewModel::updateTaskStatus,
                        onToggleSubtask = viewModel::toggleSubtask,
                        onEdit = { id -> openTaskEditor(id, null) },
                        onDelete = { id, scope -> viewModel.deleteTask(id, scope) }
                    )
                }
            }
            is ActiveDetail.EventDetail -> {
                val eventItem = allEvents.firstOrNull { it.event.id == detail.eventId }
                if (eventItem == null) {
                    activeDetail = ActiveDetail.None
                } else {
                    val eventChecklist by remember(detail.eventId) {
                        viewModel.observeEventChecklist(detail.eventId)
                    }.collectAsStateWithLifecycle(initialValue = emptyList())
                    EventFullDetailScreen(
                        item = eventItem,
                        checklistItems = eventChecklist,
                        onBack = { activeDetail = ActiveDetail.None },
                        onToggleChecklistItem = viewModel::toggleScheduleChecklistItem,
                        onUpdateCover = viewModel::updateEventCover,
                        onEdit = { id -> openEventEditor(id) },
                        onDelete = { id, scope -> viewModel.deleteEvent(id, scope) }
                    )
                }
            }
            is ActiveDetail.TransactionDetail -> {
                val txItem = allTransactions.firstOrNull { it.transaction.id == detail.transactionId }
                if (txItem == null) {
                    activeDetail = ActiveDetail.None
                } else {
                    TransactionFullDetailScreen(
                        item = txItem,
                        onBack = { activeDetail = ActiveDetail.None },
                        onToggleSettle = viewModel::settleTransaction,
                        onEdit = { id ->
                            activeDetail = ActiveDetail.None
                            activeEditor = ActiveEditor.TransactionEditor(id)
                        },
                        onDelete = { id ->
                            activeDetail = ActiveDetail.None
                            viewModel.deleteTransaction(id)
                        }
                    )
                }
            }
        }

        when (val editor = activeEditor) {
            ActiveEditor.None -> Unit
            ActiveEditor.QuickAddChooser -> QuickAddChooserSheet(
                onDismiss = { activeEditor = ActiveEditor.None },
                onSelectNewTask = { openTaskEditor(null, null) },
                onSelectNewAppointment = { openAppointmentEditor(null) },
                onSelectNewProject = { activeEditor = ActiveEditor.ProjectEditor(null) },
                onSelectNewEvent = { openEventEditor(null) },
                onSelectNewTransaction = {
                    activeEditor = ActiveEditor.TransactionEditor(null, initialType = TransactionType.EXPENSE)
                },
                onSelectNewGoal = {
                    activeEditor = ActiveEditor.PersonalGoalEditor(null)
                }
            )
            is ActiveEditor.TaskEditor -> {
                val existing = editor.taskId?.let { id ->
                    allTasks.firstOrNull { it.task.id == id }
                }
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
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, title, desc, projId, catId, evId, goalId, prio, st, dueAt, hasTime, notes, subs, reminderMins, recDraft, editScope ->
                        viewModel.saveTask(
                            id = id,
                            title = title,
                            description = desc,
                            projectId = projId,
                            categoryId = catId,
                            eventId = evId,
                            goalId = goalId,
                            priority = prio,
                            status = st,
                            dueAt = dueAt,
                            hasDueTime = hasTime,
                            notes = notes,
                            subtaskDrafts = subs,
                            reminderMinutesBefore = reminderMins,
                            recurrenceDraft = recDraft,
                            recurringEditScope = editScope,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onToggleComplete = viewModel::toggleTaskCompletion,
                    onToggleSubtask = viewModel::toggleSubtask,
                    onOpenEvent = openEventEditor,
                    onRegisterExpense = { id, title, desc, projId, catId, evId, goalId, prio, st, dueAt, hasTime, notes, subs, reminderMins, recDraft, editScope ->
                        viewModel.saveTask(
                            id = id,
                            title = title,
                            description = desc,
                            projectId = projId,
                            categoryId = catId,
                            eventId = evId,
                            goalId = goalId,
                            priority = prio,
                            status = st,
                            dueAt = dueAt,
                            hasDueTime = hasTime,
                            notes = notes,
                            subtaskDrafts = subs,
                            reminderMinutesBefore = reminderMins,
                            recurrenceDraft = recDraft,
                            recurringEditScope = editScope,
                            onSaved = { savedTaskId ->
                                activeEditor = ActiveEditor.TransactionEditor(
                                    transactionId = null,
                                    initialType = TransactionType.EXPENSE,
                                    initialEventId = evId,
                                    initialTaskId = savedTaskId,
                                    initialDescription = title.trim(),
                                    initialCategoryId = viewModel.suggestExpenseCategoryIdForTask(catId),
                                    requireExplicitPaymentMethod = true
                                )
                            }
                        )
                    },
                    onOpenTransaction = { txId ->
                        activeEditor = ActiveEditor.None
                        openTransactionDetail(txId)
                    },
                    onDelete = { taskId, deleteScope ->
                        viewModel.deleteTask(taskId, scope = deleteScope) { activeEditor = ActiveEditor.None }
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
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
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, title, desc, catId, evId, startAt, endAt, isAllDay, location, link, reminderMins, recDraft, editScope, checklistDrafts ->
                        viewModel.saveAppointment(
                            id = id,
                            title = title,
                            description = desc,
                            categoryId = catId,
                            eventId = evId,
                            startAt = startAt,
                            endAt = endAt,
                            isAllDay = isAllDay,
                            location = location,
                            link = link,
                            reminderMinutesBefore = reminderMins,
                            recurrenceDraft = recDraft,
                            recurringEditScope = editScope,
                            checklistDrafts = checklistDrafts,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDelete = { apptId, deleteScope ->
                        viewModel.deleteAppointment(apptId, scope = deleteScope) {
                            activeEditor = ActiveEditor.None
                        }
                    },
                    onError = viewModel::logUiError,
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.ProjectEditor -> {
                val existing = editor.projectId?.let { id ->
                    allProjects.firstOrNull { it.project.id == id }
                }
                ProjectEditorSheet(
                    existingProject = existing,
                    goals = allPersonalGoals,
                    countLinkedTasks = viewModel::countTasksInProject,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, name, desc, deadline, status, prio, goalId ->
                        viewModel.saveProject(
                            id = id,
                            name = name,
                            description = desc,
                            deadlineAt = deadline,
                            status = status,
                            priority = prio,
                            goalId = goalId,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDelete = { projectId ->
                        viewModel.deleteProject(projectId) { activeEditor = ActiveEditor.None }
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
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
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, name, desc, catId, startAt, endAt, allDay, officialUrl, ticketUrl, locName, addr, city, st, notes, evStatus, tStatus, tPrice, tQty, tFees, tPurchaseDate, tDueDate, payMethod, cardId, instCount, reminderMins, recDraft, editScope, checklistDrafts ->
                        viewModel.saveEvent(
                            id = id,
                            name = name,
                            description = desc,
                            categoryId = catId,
                            startAt = startAt,
                            endAt = endAt,
                            isAllDay = allDay,
                            officialLink = officialUrl,
                            ticketLink = ticketUrl,
                            locationName = locName,
                            address = addr,
                            city = city,
                            state = st,
                            notes = notes,
                            eventStatus = evStatus,
                            ticketStatus = tStatus,
                            ticketPriceCents = tPrice,
                            ticketQuantity = tQty,
                            ticketFeesCents = tFees,
                            ticketPurchaseDate = tPurchaseDate,
                            ticketDueDate = tDueDate,
                            paymentMethod = payMethod,
                            creditCardId = cardId,
                            installmentsCount = instCount,
                            reminderMinutesBefore = reminderMins,
                            recurrenceDraft = recDraft,
                            recurringEditScope = editScope,
                            checklistDrafts = checklistDrafts,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDelete = { eventId, deleteScope ->
                        viewModel.deleteEvent(eventId, scope = deleteScope) {
                            activeEditor = ActiveEditor.None
                        }
                    },
                    onAddLinkedTask = { evId ->
                        openTaskEditor(null, evId)
                    },
                    onOpenTask = { taskId ->
                        openTaskEditor(taskId, null)
                    },
                    onAddAdditionalExpense = { evId ->
                        activeEditor = ActiveEditor.TransactionEditor(
                            transactionId = null,
                            initialType = TransactionType.EXPENSE,
                            initialEventId = evId
                        )
                    },
                    onOpenTransaction = { txId ->
                        activeEditor = ActiveEditor.None
                        openTransactionDetail(txId)
                    },
                    onError = viewModel::logUiError,
                    onDirtyStateChange = { activeEditorDirty = it }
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
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, type, desc, amount, catId, st, payMethod, occurredAt, dueAt, settledAt, projId, evId, taskId, evCostType, cardId, notes, reminderMins ->
                        viewModel.saveTransaction(
                            id = id,
                            type = type,
                            description = desc,
                            amountCents = amount,
                            categoryId = catId,
                            status = st,
                            paymentMethod = payMethod,
                            occurredAt = occurredAt,
                            dueAt = dueAt,
                            settledAt = settledAt,
                            projectId = projId,
                            eventId = evId,
                            taskId = taskId,
                            eventCostType = evCostType,
                            creditCardId = cardId,
                            notes = notes,
                            reminderMinutesBefore = reminderMins,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDelete = { txId ->
                        viewModel.deleteTransaction(txId) { activeEditor = ActiveEditor.None }
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.CreditCardEditor -> {
                CreditCardEditorSheet(
                    existing = editor.card,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, name, inst, totalLimit, availLimit, closing, due, notes ->
                        viewModel.saveCreditCard(
                            id = id,
                            name = name,
                            institution = inst,
                            totalLimitCents = totalLimit,
                            availableLimitCents = availLimit,
                            closingDay = closing,
                            dueDay = due,
                            notes = notes,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDelete = { cardId ->
                        viewModel.deleteCreditCard(cardId)
                        activeEditor = ActiveEditor.None
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            ActiveEditor.InstallmentEditor -> {
                InstallmentPurchaseEditorSheet(
                    creditCards = cardsWithStatements.map { it.card },
                    categories = categories,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { desc, totalCents, count, firstDue, cardId, catId, notes ->
                        viewModel.createInstallmentPurchase(
                            description = desc,
                            totalAmountCents = totalCents,
                            installmentsCount = count,
                            firstDueDate = firstDue,
                            creditCardId = cardId,
                            categoryId = catId,
                            notes = notes,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            ActiveEditor.RecurringEditor -> {
                RecurringRuleEditorSheet(
                    categories = categories,
                    creditCards = cardsWithStatements.map { it.card },
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { title, type, amount, catId, payMethod, cardId, freq, customDays, startDate, maxOcc, notes ->
                        viewModel.saveRecurringRule(
                            title = title,
                            type = type,
                            amountCents = amount,
                            categoryId = catId,
                            paymentMethod = payMethod,
                            creditCardId = cardId,
                            frequency = freq,
                            customIntervalDays = customDays,
                            startDate = startDate,
                            maxOccurrences = maxOcc,
                            notes = notes,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.LoanEditor -> {
                LoanEditorSheet(
                    existing = editor.loan,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, creditor, orig, contr, totalInst, instAmount, paidInst, nextDue, remBal, finalDate, notes ->
                        viewModel.saveLoan(
                            id = id,
                            creditor = creditor,
                            originalAmountCents = orig,
                            contractedAmountCents = contr,
                            installmentsTotal = totalInst,
                            installmentAmountCents = instAmount,
                            paidInstallments = paidInst,
                            nextDueAt = nextDue,
                            remainingBalanceCents = remBal,
                            finalDateAt = finalDate,
                            notes = notes,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.LoanPayment -> {
                LoanPaymentDialog(
                    loan = editor.loan,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onConfirm = { newBalance ->
                        viewModel.registerLoanInstallmentPaid(editor.loan, newBalance)
                        activeEditor = ActiveEditor.None
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            ActiveEditor.DeclaredBalance -> {
                DeclaredBalanceDialog(
                    currentBalanceCents = settings.declaredBalanceCents,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { newBalance ->
                        viewModel.updateDeclaredBalance(newBalance)
                        activeEditor = ActiveEditor.None
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.BudgetEditor -> {
                BudgetEditorDialog(
                    categories = categories,
                    initialCategoryId = editor.categoryId,
                    initialLimitCents = editor.limitCents,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { catId, limitCents ->
                        viewModel.saveBudget(catId, limitCents) {
                            activeEditor = ActiveEditor.None
                        }
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.FinancialGoalEditor -> {
                FinancialGoalEditorDialog(
                    existing = editor.goal,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, name, target, current, deadlineAt, notes ->
                        viewModel.saveFinancialGoal(
                            id = id,
                            name = name,
                            targetAmountCents = target,
                            currentAmountCents = current,
                            deadlineAt = deadlineAt,
                            categoryId = editor.goal?.categoryId,
                            notes = notes,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
            is ActiveEditor.PersonalGoalEditor -> {
                val existingGoal = editor.goalId?.let { id ->
                    allPersonalGoals.firstOrNull { it.goal.id == id }?.goal
                }
                PersonalGoalEditorSheet(
                    existing = existingGoal,
                    categories = categories,
                    onDismiss = { activeEditor = ActiveEditor.None },
                    onSave = { id, title, desc, catId, targetAt, status, mode, manualPct, notes ->
                        viewModel.savePersonalGoal(
                            id = id,
                            title = title,
                            description = desc,
                            categoryId = catId,
                            targetDateAt = targetAt,
                            status = status,
                            progressMode = mode,
                            manualProgressPercent = manualPct,
                            notes = notes,
                            onSaved = { activeEditor = ActiveEditor.None }
                        )
                    },
                    onDirtyStateChange = { activeEditorDirty = it }
                )
            }
        }

        if (showEditorDiscardDialog && activeEditor != ActiveEditor.None) {
            ConfirmDiscardChangesDialog(
                onConfirmDiscard = {
                    showEditorDiscardDialog = false
                    activeEditor = ActiveEditor.None
                },
                onContinueEditing = { showEditorDiscardDialog = false }
            )
        }

        if (showGeminiSmartSheet) {
            GeminiSmartInputSheet(
                onDismiss = { showGeminiSmartSheet = false },
                onCreateTaskManual = { openTaskEditor(null, null) },
                onCreateAppointmentManual = { openAppointmentEditor(null) },
                onCreateEventManual = { openEventEditor(null) },
                onConfirmPlan = viewModel::applySmartInputPlan,
                onNotifyPlannedFeature = { msg -> viewModel.emitMessage(msg) }
            )
        }
    }
}
