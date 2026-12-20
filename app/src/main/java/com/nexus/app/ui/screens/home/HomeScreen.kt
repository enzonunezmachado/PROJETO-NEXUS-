package com.nexus.app.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.crm.resolveRadarCrmLeads
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DashboardBlockType
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.ui.components.AlertBannerCard
import com.nexus.app.ui.components.AlertSeverity
import com.nexus.app.ui.components.MarketPulseStrip
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.resolveMarketPulseItems
import com.nexus.app.ui.theme.DashboardToneMode
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

internal fun <T> dedupeByIdExcluding(
    items: List<T>,
    excludedIds: Set<String>,
    idOf: (T) -> String
): List<T> = items.filterNot { idOf(it) in excludedIds }

@Composable
fun HomeScreen(
    snapshot: DashboardSnapshot,
    dailyBriefing: DailyBriefingSnapshot,
    onOpenRoutineAssistant: () -> Unit,
    onOpenCustomizeDashboard: () -> Unit,
    onOpenQuoteLibrary: () -> Unit,
    onOpenPlanning: (goalId: String?) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTasksOverdue: () -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenAppointment: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenFinance: () -> Unit,
    onOpenFinanceCards: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    onQuickAdd: () -> Unit,
    usdBrlQuoteState: MarketQuoteUiState = MarketQuoteUiState(),
    marketQuoteStates: Map<String, MarketQuoteUiState> = emptyMap(),
    marketFavoriteCodes: List<String> = emptyList(),
    onOpenMarket: () -> Unit = onOpenFinance,
    onOpenMarketTickerConfig: () -> Unit = {},
    onOpenCrmLeads: () -> Unit = {},
    onOpenWorkout: () -> Unit = {},
    onOpenNightReview: () -> Unit = onOpenRoutineAssistant,
    onPostponeTaskToTomorrow: (String) -> Unit = {},
    onOpenEvents: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val crmState by NotyrCrmStore.state.collectAsStateWithLifecycle()
    val wellnessState by NotyrWellnessStore.state.collectAsStateWithLifecycle()
    val radarCrmLeads = remember(crmState.leads) { resolveRadarCrmLeads(crmState.leads, maxItems = 3) }
    val activeCrmCount = remember(crmState.leads) {
        crmState.leads.count {
            !it.status.equals("Fechado", ignoreCase = true) &&
                !it.status.equals("Perdido", ignoreCase = true)
        }
    }
    val useSubtleColor = visualPrefs.dashboardToneMode == DashboardToneMode.SUBTLE_ACCENTS
    val today = DateTimeUtils.todayLocalDate()
    val personalization = snapshot.personalization
    val compact = personalization?.compactDashboardMode ?: false
    val verticalGap = if (compact) 8.dp else 12.dp
    val enabledBlocks = remember(snapshot.blocks) {
        snapshot.blocks.filter { it.enabled }.sortedBy { it.order }
    }
    val quoteBlockConfig = snapshot.blocks.firstOrNull { it.type == DashboardBlockType.DAILY_QUOTE }
    val greetingBlockConfig = snapshot.blocks.firstOrNull { it.type == DashboardBlockType.GREETING }
    val showMergedQuote = (quoteBlockConfig?.enabled ?: true) && (personalization?.showDailyQuoteOnDashboard ?: true)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nexusSafeHorizontalInsets(),
        contentAlignment = Alignment.TopCenter
    ) {
        val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
        val isWide = metrics.useTwoColumnContent

        LazyColumn(
            modifier = Modifier
                .widthIn(max = metrics.listMaxWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 8.dp,
                bottom = metrics.dockBottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(verticalGap)
        ) {
            if (enabledBlocks.isEmpty()) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.DashboardCustomize,
                        title = "Todos os blocos do dashboard estão ocultos",
                        subtitle = "Seus registros continuam salvos com segurança. Ative ou reordene blocos quando quiser.",
                        actionLabel = "Personalizar dashboard",
                        onAction = onOpenCustomizeDashboard
                    )
                }
            } else {
                enabledBlocks.forEach { block ->
                    when (block.type) {
                        DashboardBlockType.GREETING -> {
                            if (personalization?.greetingEnabled ?: true) {
                                item(key = "blk_greeting") {
                                    GreetingBlock(
                                        userName = snapshot.userName,
                                        greetingTemplate = personalization?.greetingTemplate ?: "AUTO",
                                        formattedDate = DateTimeUtils.formatDateByPattern(
                                            today,
                                            personalization?.dateFormatPattern ?: NexusDateFormat.WEEKDAY_DD_MM_YYYY
                                        ),
                                        showDate = block.showPrimaryDetail,
                                        quoteSelection = if (showMergedQuote) snapshot.dailyQuoteSelection else null,
                                        showQuoteAuthor = quoteBlockConfig?.showPrimaryDetail ?: true,
                                        useSubtleColor = useSubtleColor,
                                        onOpenQuoteLibrary = onOpenQuoteLibrary,
                                        onCustomize = onOpenCustomizeDashboard
                                    )
                                }
                                if (visualPrefs.marketTickerEnabled) {
                                    item(key = "blk_market_pulse_strip") {
                                        val pulseItems = remember(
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
                                        MarketPulseStrip(
                                            items = pulseItems,
                                            onClick = onOpenMarket,
                                            onLongClick = onOpenMarketTickerConfig,
                                            marqueeEnabled = visualPrefs.marketTickerMarqueeEnabled,
                                            velocityDpPerSec = visualPrefs.marketTickerSpeed.velocityDpPerSec
                                        )
                                    }
                                }
                                item(key = "blk_daily_briefing_banner") {
                                    HomeDailyBriefingBannerCard(
                                        dailyBriefing = dailyBriefing,
                                        activeCrmCount = activeCrmCount,
                                        onOpenMorningBriefing = onOpenRoutineAssistant,
                                        onOpenNightReview = onOpenNightReview,
                                        onToggleTaskComplete = onToggleTaskComplete,
                                        onPostponeTaskToTomorrow = onPostponeTaskToTomorrow,
                                        onOpenTask = onOpenTask
                                    )
                                }
                            }
                        }

                        DashboardBlockType.DAILY_QUOTE -> {
                            val greetingHidden = !(greetingBlockConfig?.enabled ?: true) || !(personalization?.greetingEnabled ?: true)
                            if (greetingHidden && showMergedQuote && snapshot.dailyQuoteSelection.quote != null) {
                                item(key = "blk_quote_inline") {
                                    InlineHeaderQuoteText(
                                        selection = snapshot.dailyQuoteSelection,
                                        showAuthor = block.showPrimaryDetail,
                                        onClick = onOpenQuoteLibrary
                                    )
                                }
                            }
                        }

                        DashboardBlockType.TASK_SUMMARY -> {
                            if (snapshot.totalItemsInDb == 0) {
                                item(key = "blk_empty_cmd") {
                                    NexusEmptyState(
                                        icon = Icons.Outlined.Inbox,
                                        title = "Seu centro de comando está pronto",
                                        subtitle = "Adicione sua primeira tarefa, compromisso, evento ou lançamento financeiro.",
                                        actionLabel = "Criar primeiro registro",
                                        onAction = onQuickAdd
                                    )
                                }
                            } else {
                                if (block.showOverdueOrAlerts) {
                                    val conflictCount = snapshot.todayAppointments.count { it.hasConflict }
                                    if (conflictCount > 0) {
                                        item(key = "blk_alert_conflict") {
                                            AlertBannerCard(
                                                title = "Conflito de horário hoje",
                                                subtitle = "$conflictCount compromisso(s) com sobreposição na Agenda.",
                                                severity = AlertSeverity.WARNING,
                                                onClick = onOpenAgenda
                                            )
                                        }
                                    }
                                }

                                val limitedOverdue = if (block.showOverdueOrAlerts && snapshot.overdueTasks.isNotEmpty()) {
                                    snapshot.overdueTasks.take(minOf(block.maxItems, 3))
                                } else {
                                    emptyList()
                                }
                                val shownOverdueIds = limitedOverdue.map { it.task.id }.toSet()
                                val dedupedPriorityToday = if (block.showSecondaryDetail) {
                                    dedupeByIdExcluding(snapshot.priorityTasksToday, shownOverdueIds) { it.task.id }
                                } else {
                                    emptyList()
                                }
                                val limitedPrio = dedupedPriorityToday.take(minOf(block.maxItems, 4))
                                val showTaskRing = (personalization?.showMetricSummaryOnDashboard ?: true) && block.showPrimaryDetail

                                item(key = "blk_tasks_grouped_section") {
                                    if (isWide && showTaskRing) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            HomeTasksTodayGroupedCard(
                                                overdueTasks = limitedOverdue,
                                                totalOverdueCount = snapshot.overdueTasks.size,
                                                priorityTasksToday = limitedPrio,
                                                totalPriorityTodayCount = dedupedPriorityToday.size,
                                                showOverdueSection = block.showOverdueOrAlerts,
                                                useSubtleColor = useSubtleColor,
                                                today = today,
                                                onOpenTask = onOpenTask,
                                                onToggleTaskComplete = onToggleTaskComplete,
                                                onOpenTasks = onOpenTasks,
                                                onOpenTasksOverdue = onOpenTasksOverdue,
                                                modifier = Modifier.weight(1.15f)
                                            )
                                            HomeTaskRingCard(
                                                distribution = snapshot.taskDistribution,
                                                today = today,
                                                onOpenTasks = onOpenTasks,
                                                onOpenTasksOverdue = onOpenTasksOverdue,
                                                modifier = Modifier.weight(0.85f)
                                            )
                                        }
                                    } else {
                                        HomeTasksTodayGroupedCard(
                                            overdueTasks = limitedOverdue,
                                            totalOverdueCount = snapshot.overdueTasks.size,
                                            priorityTasksToday = limitedPrio,
                                            totalPriorityTodayCount = dedupedPriorityToday.size,
                                            showOverdueSection = block.showOverdueOrAlerts,
                                            useSubtleColor = useSubtleColor,
                                            today = today,
                                            onOpenTask = onOpenTask,
                                            onToggleTaskComplete = onToggleTaskComplete,
                                            onOpenTasks = onOpenTasks,
                                            onOpenTasksOverdue = onOpenTasksOverdue
                                        )
                                    }
                                }

                                if (!isWide && showTaskRing && snapshot.taskDistribution.totalInDistribution > 0) {
                                    item(key = "blk_task_ring") {
                                        HomeTaskRingCard(
                                            distribution = snapshot.taskDistribution,
                                            today = today,
                                            onOpenTasks = onOpenTasks,
                                            onOpenTasksOverdue = onOpenTasksOverdue,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        DashboardBlockType.FINANCE_SUMMARY -> {
                            val totalUpcomingEventCost = snapshot.upcomingEvents.sumOf { it.estimatedTotalCostCents }
                            val paidUpcomingEventCost = snapshot.upcomingEvents.sumOf { it.paidTotalCostCents }
                            item(key = "blk_finance_pulse") {
                                HomeFinancePulseGroupedCard(
                                    financeSummary = snapshot.financeSummary,
                                    totalUpcomingEventCostCents = totalUpcomingEventCost,
                                    paidUpcomingEventCostCents = paidUpcomingEventCost,
                                    useSubtleColor = useSubtleColor,
                                    onOpenFinance = onOpenFinance,
                                    onOpenTransaction = onOpenTransaction
                                )
                            }
                        }

                        DashboardBlockType.CHARTS_INDICATORS -> Unit

                        DashboardBlockType.TODAY_AGENDA -> {
                            val nextAppointment = snapshot.nextAppointment
                            val showPrimaryNext = block.showPrimaryDetail && nextAppointment != null
                            val excludedNextIds = if (showPrimaryNext && nextAppointment != null) {
                                setOf(nextAppointment.id)
                            } else {
                                emptySet()
                            }
                            val remainingTodayAppts = if (block.showSecondaryDetail) {
                                dedupeByIdExcluding(
                                    items = snapshot.todayAppointments,
                                    excludedIds = excludedNextIds
                                ) { it.id }
                            } else {
                                emptyList()
                            }
                            val limitedAppts = remainingTodayAppts.take(block.maxItems)

                            item(key = "blk_agenda_grouped") {
                                HomeAgendaTodayGroupedCard(
                                    nextAppointment = nextAppointment,
                                    remainingTodayAppointments = limitedAppts,
                                    totalRemainingCount = remainingTodayAppts.size,
                                    showPrimaryNext = showPrimaryNext,
                                    showConflictAlert = block.showOverdueOrAlerts,
                                    useSubtleColor = useSubtleColor,
                                    onOpenAgenda = onOpenAgenda,
                                    onOpenAppointment = onOpenAppointment
                                )
                            }
                        }

                        DashboardBlockType.UPCOMING_EVENTS -> {
                            if (snapshot.upcomingEvents.isNotEmpty()) {
                                val limitedEvents = snapshot.upcomingEvents.take(block.maxItems)
                                item(key = "blk_events_grouped") {
                                    HomeUpcomingEventsGroupedCard(
                                        events = limitedEvents,
                                        totalEventsCount = snapshot.upcomingEvents.size,
                                        today = today,
                                        useSubtleColor = useSubtleColor,
                                        onOpenEvent = onOpenEvent,
                                        onOpenEvents = onOpenEvents
                                    )
                                }
                            }
                        }

                        DashboardBlockType.UPCOMING_PAYMENTS -> Unit

                        DashboardBlockType.GOALS -> {
                            val personalList = if (block.showPrimaryDetail) {
                                snapshot.personalGoals.take(block.maxItems)
                            } else {
                                emptyList()
                            }
                            val financialList = if (block.showSecondaryDetail) {
                                snapshot.financialGoals.take(block.maxItems)
                            } else {
                                emptyList()
                            }
                            val totalGoals = (if (block.showPrimaryDetail) snapshot.personalGoals.size else 0) +
                                (if (block.showSecondaryDetail) snapshot.financialGoals.size else 0)

                            item(key = "blk_goals_grouped") {
                                HomeGoalsGroupedCard(
                                    personalGoals = personalList,
                                    financialGoals = financialList,
                                    totalGoalsCount = totalGoals,
                                    useSubtleColor = useSubtleColor,
                                    onOpenPlanning = onOpenPlanning,
                                    onOpenFinance = onOpenFinance,
                                    wellnessState = wellnessState,
                                    today = today
                                )
                            }
                        }
                    }
                }

                item(key = "blk_workout_today_card") {
                    HomeWorkoutTodayCard(
                        wellnessState = wellnessState,
                        today = today,
                        onOpenWorkout = onOpenWorkout
                    )
                }

                item(key = "blk_crm_radar_card") {
                    HomeCrmRadarCard(
                        radarLeads = radarCrmLeads,
                        totalActiveCount = activeCrmCount,
                        onOpenCrmLeads = onOpenCrmLeads
                    )
                }
            }

            item(key = "blk_footer_customize") {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        onClick = onOpenCustomizeDashboard
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DashboardCustomize,
                            contentDescription = null,
                            tint = if (useSubtleColor) palette.info else palette.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Personalizar painel",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}
