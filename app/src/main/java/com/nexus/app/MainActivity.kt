package com.nexus.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.appfunctions.NexusAiLaunchRequest
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.events.NotyrEventBudgetStore
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.domain.attention.NotyrAttentionEngine
import com.nexus.app.domain.attention.NotyrAttentionInput
import com.nexus.app.domain.rules.BackAction
import com.nexus.app.domain.rules.BackNavigationState
import com.nexus.app.domain.rules.BackSubRouteKind
import com.nexus.app.domain.rules.BackTabKind
import com.nexus.app.domain.rules.resolveBackAction
import com.nexus.app.ui.FinanceTabMode
import com.nexus.app.ui.NexusViewModel
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusAmbientHalftoneBackground
import com.nexus.app.ui.components.NexusSnackbar
import com.nexus.app.ui.components.resolveMarketPulseItems
import com.nexus.app.ui.navigation.ActiveDetail
import com.nexus.app.ui.navigation.ActiveEditor
import com.nexus.app.ui.navigation.MainTab
import com.nexus.app.ui.navigation.NexusDetailOverlayHost
import com.nexus.app.ui.navigation.NexusEditorOverlayHost
import com.nexus.app.ui.navigation.NexusMainFloatingDock
import com.nexus.app.ui.navigation.NexusMainTabHost
import com.nexus.app.ui.navigation.NexusMainTopBar
import com.nexus.app.ui.navigation.NexusSubRouteHost
import com.nexus.app.ui.navigation.NexusTopMorePopover
import com.nexus.app.ui.navigation.SubRoute
import com.nexus.app.ui.navigation.handleIncomingNexusIntent
import com.nexus.app.ui.navigation.launchAppointmentEditor
import com.nexus.app.ui.navigation.launchEventDetail
import com.nexus.app.ui.navigation.launchEventEditor
import com.nexus.app.ui.navigation.launchTaskDetail
import com.nexus.app.ui.navigation.launchTaskEditor
import com.nexus.app.ui.navigation.toBackSubRouteKind
import com.nexus.app.ui.screens.GeminiSmartInputSheet
import com.nexus.app.ui.screens.finance.FinanceHubSegment
import com.nexus.app.ui.theme.LocalNexusPalette
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.nexus.app.ui.theme.LocalGlassBackdrop
import com.nexus.app.ui.theme.LocalGlassEnabled
import com.nexus.app.ui.theme.NexusTheme
import com.nexus.app.ui.theme.NexusThemeMode
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val incomingIntentFlow = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NexusVisualPreferencesStore.init(applicationContext)
        NotyrCrmStore.init(applicationContext)
        NotyrEventBudgetStore.init(applicationContext)
        NotyrWellnessStore.init(applicationContext)
        incomingIntentFlow.value = intent

        val appContainer = (application as NexusApplication).container
        setContent {
            val viewModel: NexusViewModel = viewModel(
                factory = NexusViewModel.Factory(
                    repository = appContainer.repository,
                    aiService = appContainer.nexusAiService,
                    marketQuoteRepository = appContainer.marketQuoteRepository,
                    marketHistoryRepository = appContainer.marketHistoryRepository,
                    marketWatchlistRepository = appContainer.marketWatchlistRepository,
                    marketAlertRepository = appContainer.marketAlertRepository
                )
            )
            val incomingIntent by incomingIntentFlow.collectAsStateWithLifecycle()
            NexusAppRoot(
                viewModel = viewModel,
                repository = appContainer.repository,
                aiService = appContainer.nexusAiService,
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
    repository: NexusRepository,
    aiService: NexusAiService,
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
    val virtualRecurringEvents by viewModel.virtualRecurringEvents.collectAsStateWithLifecycle()
    val agendaOccurrences by viewModel.agendaOccurrences.collectAsStateWithLifecycle()
    val allScheduleChecklists by viewModel.allScheduleChecklists.collectAsStateWithLifecycle()
    val agendaFilter by viewModel.agendaFilter.collectAsStateWithLifecycle()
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

    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val crmState by NotyrCrmStore.state.collectAsStateWithLifecycle()
    val wellnessState by NotyrWellnessStore.state.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val effectiveDarkTheme = when (visualPrefs.themeMode) {
        NexusThemeMode.SYSTEM -> systemDark
        NexusThemeMode.LIGHT -> false
        NexusThemeMode.DARK -> true
    }

    NexusTheme(darkTheme = effectiveDarkTheme) {
        val palette = LocalNexusPalette.current
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
        var financeHubSegment by rememberSaveable { mutableStateOf(FinanceHubSegment.PERSONAL) }
        var showGeminiSmartSheet by remember { mutableStateOf(false) }
        var showMorePopover by remember { mutableStateOf(false) }
        var aiLaunchRequest by remember { mutableStateOf<NexusAiLaunchRequest?>(null) }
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
            enabled = showMorePopover ||
                activeDetail != ActiveDetail.None ||
                activeEditor != ActiveEditor.None ||
                subRoute != SubRoute.None ||
                currentTab != MainTab.HOME
        ) {
            if (showMorePopover) {
                showMorePopover = false
                return@BackHandler
            }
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
            launchTaskDetail(taskId, viewModel) { activeDetail = it }
        }
        val openEventDetail: (String) -> Unit = { eventId ->
            launchEventDetail(eventId, viewModel) { activeDetail = it }
        }
        val openTransactionDetail: (String) -> Unit = { txId ->
            activeDetail = ActiveDetail.TransactionDetail(txId)
        }
        val openTaskEditor: (String?, String?) -> Unit = { taskId, initialEventId ->
            launchTaskEditor(taskId, initialEventId, viewModel) { activeEditor = it }
        }
        val openAppointmentEditor: (String?) -> Unit = { apptId ->
            launchAppointmentEditor(apptId, viewModel, repository, scope) { appt, rec, editor ->
                loadedAppointment = appt
                loadedAppointmentRecurrence = rec
                activeEditor = editor
            }
        }
        val openEventEditor: (String?) -> Unit = { eventId ->
            launchEventEditor(eventId, viewModel, repository, scope) { ev, rec, editor ->
                loadedEventFallback = ev
                loadedEventRecurrence = rec
                activeEditor = editor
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
            handleIncomingNexusIntent(
                intent = extrasIntent,
                navigateToSubRoute = navigateToSubRoute,
                onSetTab = { currentTab = it },
                onSetFinanceSegment = { financeHubSegment = it },
                onClearEditor = { activeEditor = ActiveEditor.None },
                onSetAgendaDate = viewModel::setAgendaSelectedDate,
                onOpenTaskEditor = { taskId -> openTaskEditor(taskId, null) },
                onOpenAppointmentEditor = { apptId -> openAppointmentEditor(apptId) },
                onOpenEventEditor = { eventId -> openEventEditor(eventId) },
                onOpenTransactionEditor = { txId ->
                    activeEditor = ActiveEditor.TransactionEditor(txId)
                },
                onOpenTransactionDetail = openTransactionDetail,
                onOpenFinanceCards = openFinanceCards,
                onOpenAiSheet = { request ->
                    aiLaunchRequest = request
                    showGeminiSmartSheet = true
                },
                onIntentConsumed = onIntentConsumed
            )
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        var nowEpochMillis by remember { mutableLongStateOf(DateTimeUtils.nowEpochMillis()) }
        LaunchedEffect(lifecycleOwner) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val now = DateTimeUtils.nowEpochMillis()
                    nowEpochMillis = now
                    val msUntilNextMinute = (60_000L - (now % 60_000L)).coerceIn(1_000L, 60_000L)
                    delay(msUntilNextMinute)
                }
            }
        }
        val nowMinuteBucket = nowEpochMillis / NotyrAttentionEngine.MINUTE_MILLIS

        val attentionSnapshot = remember(
            nowMinuteBucket,
            allTasks,
            dashboard.overdueTasks,
            dashboard.todayAppointments,
            allProjects,
            allEvents,
            allTransactions,
            financeDashboardData.budgetProgress,
            financeFilter.selectedMonth,
            allPersonalGoals,
            dailyBriefing,
            nightReview,
            crmState.leads,
            wellnessState
        ) {
            val today = DateTimeUtils.epochToLocalDate(nowEpochMillis)
            val localTime = DateTimeUtils.epochToLocalTime(nowEpochMillis)
            val currentMonthBudgets = if (financeFilter.selectedMonth == YearMonth.from(today)) {
                financeDashboardData.budgetProgress
            } else {
                emptyList()
            }
            NotyrAttentionEngine.compute(
                NotyrAttentionInput(
                    nowEpochMillis = nowEpochMillis,
                    today = today,
                    localTime = localTime,
                    allTasks = allTasks,
                    overdueTasks = dashboard.overdueTasks,
                    allProjects = allProjects,
                    todayAppointments = dashboard.todayAppointments,
                    allEvents = allEvents,
                    allTransactions = allTransactions,
                    currentMonthBudgets = currentMonthBudgets,
                    personalGoals = allPersonalGoals,
                    dailyBriefing = dailyBriefing,
                    nightReview = nightReview,
                    crmLeads = crmState.leads,
                    wellnessState = wellnessState,
                    // Lembrete silencioso de 14 dias entra na Etapa B junto do timestamp persistido e snooze.
                    hasLocalDataForBackup = false,
                    lastSuccessfulBackupEpochMs = null,
                    backupSnoozedUntilEpochMs = null
                )
            )
        }

        val headerTickerItems = remember(
            usdBrlQuoteState,
            marketQuoteStates,
            marketFavoriteCodes,
            visualPrefs.marketTickerUseFavorites
        ) {
            resolveMarketPulseItems(
                usdBrlQuoteState = usdBrlQuoteState,
                marketQuoteStates = marketQuoteStates,
                favoriteCodes = marketFavoriteCodes,
                useFavorites = visualPrefs.marketTickerUseFavorites
            )
        }

        val isGlassEnabled = LocalGlassEnabled.current
        val glassBackdrop = LocalGlassBackdrop.current

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .then(
                        if (isGlassEnabled && glassBackdrop != null) {
                            Modifier
                                .onGloballyPositioned { coords ->
                                    glassBackdrop.contentOriginInRoot = coords.positionInRoot()
                                }
                                .drawWithContent {
                                    drawContent()
                                    glassBackdrop.layer.record {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        } else {
                            Modifier
                        }
                    )
            ) {
                if (subRoute == SubRoute.None) {
                    NexusAmbientHalftoneBackground(seed = currentTab.ordinal)
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    snackbarHost = {
                        val layoutMetrics = rememberNexusLayoutMetrics()
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .nexusSafeHorizontalInsets()
                                .imePadding()
                                .navigationBarsPadding()
                                .padding(
                                    start = layoutMetrics.horizontalPadding,
                                    end = layoutMetrics.horizontalPadding,
                                    bottom = if (subRoute == SubRoute.None) {
                                        if (layoutMetrics.isShortLandscape) 70.dp else 92.dp
                                    } else {
                                        16.dp
                                    }
                                )
                        ) { data ->
                            NexusSnackbar(snackbarData = data)
                        }
                    },
                    topBar = {
                        if (subRoute == SubRoute.None) {
                            NexusMainTopBar(
                                showTicker = currentTab == MainTab.HOME && visualPrefs.marketTickerEnabled,
                                tickerItems = headerTickerItems,
                                tickerMarqueeEnabled = visualPrefs.marketTickerMarqueeEnabled,
                                tickerVelocityDpPerSec = visualPrefs.marketTickerSpeed.velocityDpPerSec,
                                moreButtonSeverity = attentionSnapshot.moreButtonSignal?.severity ?: AttentionSeverity.NONE,
                                onOpenMarket = {
                                    showMorePopover = false
                                    financeHubSegment = FinanceHubSegment.MARKET
                                    currentTab = MainTab.FINANCE
                                },
                                onOpenMarketTickerConfig = {
                                    showMorePopover = false
                                    navigateToSubRoute(SubRoute.MarketTickerConfig)
                                },
                                onOpenMoreMenu = { showMorePopover = !showMorePopover },
                                isMoreMenuOpen = showMorePopover
                            )
                        }
                    }
                ) { innerPadding ->
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)

                    if (subRoute != SubRoute.None) {
                    NexusSubRouteHost(
                        activeRoute = subRoute,
                        viewModel = viewModel,
                        settings = settings,
                        personalizationSettings = personalizationSettings,
                        routineSettings = routineSettings,
                        categories = categories,
                        dashboard = dashboard,
                        allTasks = allTasks,
                        allProjects = allProjects,
                        allPersonalGoals = allPersonalGoals,
                        filteredPersonalGoals = filteredPersonalGoals,
                        goalsFilter = goalsFilter,
                        quotes = quotes,
                        reminders = reminders,
                        briefingHistory = briefingHistory,
                        dailyBriefing = dailyBriefing,
                        nightReview = nightReview,
                        globalSearchQuery = globalSearchQuery,
                        globalSearchResults = globalSearchResults,
                        tableCounts = tableCounts,
                        errorLogs = errorLogs,
                        auditHistory = auditHistory,
                        backupState = backupState,
                        factoryResetState = factoryResetState,
                        usdBrlQuoteState = usdBrlQuoteState,
                        marketQuoteStates = marketQuoteStates,
                        marketHistoryStates = marketHistoryStates,
                        marketFavoriteCodes = marketFavoriteCodes,
                        marketAlerts = marketAlerts,
                        navigateToSubRoute = navigateToSubRoute,
                        popSubRoute = popSubRoute,
                        onSelectMainTab = { currentTab = it },
                        onSelectFinanceSegment = { financeHubSegment = it },
                        onOpenTaskEditor = openTaskEditor,
                        onOpenAppointmentEditor = openAppointmentEditor,
                        onOpenEventDetail = openEventDetail,
                        onOpenTransactionDetail = openTransactionDetail,
                        onOpenFinanceCards = openFinanceCards,
                        onOpenEditor = { activeEditor = it },
                        modifier = contentModifier
                    )
                } else {
                    NexusMainTabHost(
                        currentTab = currentTab,
                        financeHubSegment = financeHubSegment,
                        viewModel = viewModel,
                        dashboard = dashboard,
                        dailyBriefing = dailyBriefing,
                        allTasks = allTasks,
                        filteredTasks = filteredTasks,
                        tasksFilter = tasksFilter,
                        allProjects = allProjects,
                        allEvents = allEvents,
                        virtualRecurringEvents = virtualRecurringEvents,
                        categories = categories,
                        agendaOccurrences = agendaOccurrences,
                        agendaFilter = agendaFilter,
                        allScheduleChecklists = allScheduleChecklists,
                        financeDashboardData = financeDashboardData,
                        usdBrlQuoteState = usdBrlQuoteState,
                        marketQuoteStates = marketQuoteStates,
                        marketFavoriteCodes = marketFavoriteCodes,
                        marketAlerts = marketAlerts,
                        allTransactions = allTransactions,
                        filteredTransactions = filteredTransactions,
                        financeFilter = financeFilter,
                        cardsWithStatements = cardsWithStatements,
                        installmentPurchases = installmentPurchases,
                        recurringRules = recurringRules,
                        financialGoals = financialGoals,
                        loans = loans,
                        onSelectTab = { currentTab = it },
                        onSelectFinanceSegment = { financeHubSegment = it },
                        navigateToSubRoute = navigateToSubRoute,
                        onOpenTaskDetail = openTaskDetail,
                        onOpenEventDetail = openEventDetail,
                        onOpenTransactionDetail = openTransactionDetail,
                        onOpenTaskEditor = openTaskEditor,
                        onOpenAppointmentEditor = openAppointmentEditor,
                        onOpenEventEditor = openEventEditor,
                        onOpenFinanceCards = openFinanceCards,
                        onOpenEditor = { activeEditor = it },
                        homeSignals = attentionSnapshot.homeSignals,
                        modifier = contentModifier
                    )
                }
                }
            }

            if (subRoute == SubRoute.None) {
                NexusMainFloatingDock(
                    currentTab = currentTab,
                    tabSignals = attentionSnapshot.tabSignals,
                    onSelectTab = {
                        showMorePopover = false
                        currentTab = it
                    },
                    onQuickAction = {
                        showMorePopover = false
                        activeEditor = ActiveEditor.QuickAddChooser
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                NexusTopMorePopover(
                    visible = showMorePopover,
                    userName = settings.userName,
                    drawerSignals = attentionSnapshot.drawerSignals,
                    onDismiss = { showMorePopover = false },
                    onOpenSmartInput = {
                        aiLaunchRequest = null
                        showGeminiSmartSheet = true
                    },
                    onOpenGlobalSearch = { navigateToSubRoute(SubRoute.GlobalSearch) },
                    onOpenCrmLeads = { navigateToSubRoute(SubRoute.CrmLeads) },
                    onOpenPlanning = { navigateToSubRoute(SubRoute.Planning(null)) },
                    onOpenRoutineAssistant = { navigateToSubRoute(SubRoute.RoutineAssistant(0)) },
                    onOpenQuoteLibrary = { navigateToSubRoute(SubRoute.QuoteLibrary) },
                    onOpenCustomizeDashboard = { navigateToSubRoute(SubRoute.DashboardCustomization) },
                    onOpenWidgets = { navigateToSubRoute(SubRoute.WidgetsHub) },
                    onOpenSettings = { navigateToSubRoute(SubRoute.Settings) },
                    onOpenBackup = { navigateToSubRoute(SubRoute.Backup) },
                    onOpenDiagnostics = { navigateToSubRoute(SubRoute.Diagnostics) },
                    onOpenWorkout = { navigateToSubRoute(SubRoute.Workout) }
                )
            }
        }

        NexusDetailOverlayHost(
            activeDetail = activeDetail,
            allTasks = allTasks,
            allEvents = allEvents,
            allTransactions = allTransactions,
            viewModel = viewModel,
            onDismissDetail = { activeDetail = ActiveDetail.None },
            onOpenTaskEditor = openTaskEditor,
            onOpenEventEditor = openEventEditor,
            onOpenTransactionEditor = { txId -> activeEditor = ActiveEditor.TransactionEditor(txId) }
        )

        NexusEditorOverlayHost(
            activeEditor = activeEditor,
            viewModel = viewModel,
            settings = settings,
            routineSettings = routineSettings,
            agendaFilter = agendaFilter,
            categories = categories,
            allTasks = allTasks,
            allProjects = allProjects,
            allEvents = allEvents,
            allTransactions = allTransactions,
            allPersonalGoals = allPersonalGoals,
            cardsWithStatements = cardsWithStatements,
            taskRecurrences = taskRecurrences,
            reminders = reminders,
            loadedAppointment = loadedAppointment,
            loadedAppointmentRecurrence = loadedAppointmentRecurrence,
            loadedEventFallback = loadedEventFallback,
            loadedEventRecurrence = loadedEventRecurrence,
            onSetActiveEditor = { activeEditor = it },
            onDirtyStateChange = { activeEditorDirty = it },
            onOpenTaskEditor = openTaskEditor,
            onOpenAppointmentEditor = openAppointmentEditor,
            onOpenEventEditor = openEventEditor,
            onOpenTransactionDetail = openTransactionDetail,
            onOpenCrmLeads = { navigateToSubRoute(SubRoute.CrmLeads) }
        )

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
                aiService = aiService,
                categories = categories,
                creditCards = cardsWithStatements.map { it.card },
                existingTransactions = allTransactions.map { it.transaction },
                launchRequest = aiLaunchRequest,
                onDismiss = {
                    showGeminiSmartSheet = false
                    aiLaunchRequest = null
                },
                onCreateTaskManual = { openTaskEditor(null, null) },
                onCreateAppointmentManual = { openAppointmentEditor(null) },
                onCreateEventManual = { openEventEditor(null) },
                onConfirmPlan = viewModel::applySmartInputPlan,
                onNotifyPlannedFeature = { msg -> viewModel.emitMessage(msg) }
            )
        }
    }
}
