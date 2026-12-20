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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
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
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.DashboardBlockType
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.ui.components.AlertBannerCard
import com.nexus.app.ui.components.AlertSeverity
import com.nexus.app.ui.components.MarketPulseStrip
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.TaskRowCard
import com.nexus.app.ui.components.resolveMarketPulseItems
import com.nexus.app.ui.screens.events.EventSummaryCard
import com.nexus.app.ui.screens.planning.PersonalGoalCard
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
    onOpenNightReview: () -> Unit = onOpenRoutineAssistant,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val crmState by NotyrCrmStore.state.collectAsStateWithLifecycle()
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
    val taskSummaryBlockConfig = enabledBlocks.firstOrNull { it.type == DashboardBlockType.TASK_SUMMARY }
    val todayAgendaBlockConfig = enabledBlocks.firstOrNull { it.type == DashboardBlockType.TODAY_AGENDA }
    val showMergedQuote = (quoteBlockConfig?.enabled ?: true) && (personalization?.showDailyQuoteOnDashboard ?: true)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nexusSafeHorizontalInsets(),
        contentAlignment = Alignment.TopCenter
    ) {
        val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
        val isWide = metrics.useTwoColumnContent
        val combineTaskRingAndNextAppt = isWide &&
            (personalization?.showMetricSummaryOnDashboard ?: true) &&
            (taskSummaryBlockConfig?.showPrimaryDetail == true) &&
            (todayAgendaBlockConfig?.showPrimaryDetail == true)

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
                                        onOpenNightReview = onOpenNightReview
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
                            if ((personalization?.showMetricSummaryOnDashboard ?: true) && block.showPrimaryDetail) {
                                item(key = "blk_task_ring") {
                                    if (combineTaskRingAndNextAppt) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            HomeTaskRingCard(
                                                distribution = snapshot.taskDistribution,
                                                today = today,
                                                onOpenTasks = onOpenTasks,
                                                onOpenTasksOverdue = onOpenTasksOverdue,
                                                modifier = Modifier.weight(1.1f)
                                            )
                                            HomeNextAppointmentSection(
                                                nextAppointment = snapshot.nextAppointment,
                                                useSubtleColor = useSubtleColor,
                                                showConflictAlert = todayAgendaBlockConfig?.showOverdueOrAlerts ?: true,
                                                onOpenAgenda = onOpenAgenda,
                                                onOpenAppointment = onOpenAppointment,
                                                modifier = Modifier.weight(0.9f)
                                            )
                                        }
                                    } else {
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

                                if (limitedOverdue.isNotEmpty()) {
                                    item(key = "blk_tasks_overdue_hdr") {
                                        SectionHeader(
                                            title = "Tarefas atrasadas",
                                            trailing = "${snapshot.overdueTasks.size}",
                                            actionLabel = if (snapshot.overdueTasks.size > limitedOverdue.size) "Ver todas" else null,
                                            onAction = onOpenTasksOverdue
                                        )
                                    }
                                    adaptiveTwoColumnItems(
                                        itemsList = limitedOverdue,
                                        isWide = isWide,
                                        keyPrefix = "overdue",
                                        keyOf = { it.task.id }
                                    ) { taskItem ->
                                        TaskRowCard(
                                            item = taskItem,
                                            onClick = { onOpenTask(taskItem.task.id) },
                                            onToggleComplete = { onToggleTaskComplete(taskItem.task.id) }
                                        )
                                    }
                                }

                                if (block.showSecondaryDetail) {
                                    val dedupedPriorityToday = dedupeByIdExcluding(snapshot.priorityTasksToday, shownOverdueIds) { it.task.id }
                                    val limitedPrio = dedupedPriorityToday.take(minOf(block.maxItems, 4))
                                    if (limitedPrio.isNotEmpty() || limitedOverdue.isEmpty()) {
                                        item(key = "blk_tasks_prio_hdr") {
                                            SectionHeader(
                                                title = "Prioridades de hoje",
                                                trailing = if (dedupedPriorityToday.isEmpty()) null else "${dedupedPriorityToday.size}",
                                                actionLabel = "Ver todas",
                                                onAction = onOpenTasks
                                            )
                                        }
                                        if (limitedPrio.isEmpty()) {
                                            item(key = "blk_tasks_prio_empty") {
                                                NexusCard(modifier = Modifier.fillMaxWidth()) {
                                                    Text(
                                                        text = "Nenhuma tarefa prioritária ou com prazo para hoje.",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = palette.textSecondary
                                                    )
                                                }
                                            }
                                        } else {
                                            adaptiveTwoColumnItems(
                                                itemsList = limitedPrio,
                                                isWide = isWide,
                                                keyPrefix = "prio",
                                                keyOf = { it.task.id }
                                            ) { taskItem ->
                                                TaskRowCard(
                                                    item = taskItem,
                                                    onClick = { onOpenTask(taskItem.task.id) },
                                                    onToggleComplete = { onToggleTaskComplete(taskItem.task.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        DashboardBlockType.FINANCE_SUMMARY -> {
                            val totalUpcomingEventCost = snapshot.upcomingEvents.sumOf { it.estimatedTotalCostCents }
                            val paidUpcomingEventCost = snapshot.upcomingEvents.sumOf { it.paidTotalCostCents }
                            if (totalUpcomingEventCost > 0L) {
                                item(key = "blk_finance_summary") {
                                    HomeUpcomingEventCostsCard(
                                        totalUpcomingEventCostCents = totalUpcomingEventCost,
                                        paidUpcomingEventCostCents = paidUpcomingEventCost,
                                        onOpenFinance = onOpenFinance
                                    )
                                }
                            }
                        }

                        DashboardBlockType.CHARTS_INDICATORS -> Unit

                        DashboardBlockType.TODAY_AGENDA -> {
                            val nextAppointment = snapshot.nextAppointment
                            val nextShownInPrimary = block.showPrimaryDetail && nextAppointment != null
                            if (block.showPrimaryDetail && !combineTaskRingAndNextAppt) {
                                item(key = "blk_next_appt") {
                                    HomeNextAppointmentSection(
                                        nextAppointment = nextAppointment,
                                        useSubtleColor = useSubtleColor,
                                        showConflictAlert = block.showOverdueOrAlerts,
                                        onOpenAgenda = onOpenAgenda,
                                        onOpenAppointment = onOpenAppointment
                                    )
                                }
                            }

                            if (block.showSecondaryDetail && snapshot.todayAppointments.isNotEmpty()) {
                                val excludedNextIds = if (nextShownInPrimary) {
                                    setOf(nextAppointment.id)
                                } else {
                                    emptySet()
                                }
                                val remainingTodayAppts = dedupeByIdExcluding(
                                    items = snapshot.todayAppointments,
                                    excludedIds = excludedNextIds
                                ) { it.id }
                                val limitedAppts = remainingTodayAppts.take(block.maxItems)
                                if (limitedAppts.isNotEmpty()) {
                                    val excludedAny = remainingTodayAppts.size < snapshot.todayAppointments.size
                                    item(key = "blk_today_appts_hdr") {
                                        SectionHeader(
                                            title = if (excludedAny) "Outros compromissos de hoje" else "Compromissos de hoje",
                                            trailing = "${remainingTodayAppts.size}",
                                            actionLabel = if (remainingTodayAppts.size > limitedAppts.size) "Ver agenda" else null,
                                            onAction = onOpenAgenda
                                        )
                                    }
                                    adaptiveTwoColumnItems(
                                        itemsList = limitedAppts,
                                        isWide = isWide,
                                        keyPrefix = "today_appt",
                                        keyOf = { it.id }
                                    ) { appt ->
                                        AppointmentCompactCard(
                                            item = appt,
                                            showConflictAlert = block.showOverdueOrAlerts,
                                            onClick = { onOpenAppointment(appt.appointment.id) }
                                        )
                                    }
                                }
                            }
                        }

                        DashboardBlockType.UPCOMING_EVENTS -> {
                            if (snapshot.upcomingEvents.isNotEmpty()) {
                                val limitedEvents = snapshot.upcomingEvents.take(block.maxItems)
                                item(key = "blk_events_hdr") {
                                    SectionHeader(
                                        title = "Próximos eventos",
                                        trailing = "${snapshot.upcomingEvents.size}"
                                    )
                                }
                                adaptiveTwoColumnItems(
                                    itemsList = limitedEvents,
                                    isWide = isWide,
                                    keyPrefix = "home_ev",
                                    keyOf = { it.event.id }
                                ) { ew ->
                                    EventSummaryCard(
                                        item = ew,
                                        onClick = { onOpenEvent(ew.event.id) }
                                    )
                                }
                            }
                        }

                        DashboardBlockType.UPCOMING_PAYMENTS -> Unit

                        DashboardBlockType.GOALS -> {
                            val hasPersonal = block.showPrimaryDetail && snapshot.personalGoals.isNotEmpty()
                            val hasFinancial = block.showSecondaryDetail && snapshot.financialGoals.isNotEmpty()
                            item(key = "blk_goals_hdr") {
                                SectionHeader(
                                    title = "Objetivos e metas",
                                    trailing = "${snapshot.personalGoals.size + snapshot.financialGoals.size}",
                                    actionLabel = "Planejar",
                                    onAction = { onOpenPlanning(null) }
                                )
                            }
                            if (!hasPersonal && !hasFinancial) {
                                item(key = "blk_goals_empty") {
                                    NexusCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { onOpenPlanning(null) }
                                    ) {
                                        Text(
                                            text = "Nenhum objetivo ativo ainda. Toque para abrir Planejamento e Objetivos.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            } else {
                                if (hasPersonal) {
                                    adaptiveTwoColumnItems(
                                        itemsList = snapshot.personalGoals.take(block.maxItems),
                                        isWide = isWide,
                                        keyPrefix = "home_pg",
                                        keyOf = { it.goal.id }
                                    ) { pg ->
                                        PersonalGoalCard(
                                            item = pg,
                                            onClick = { onOpenPlanning(pg.goal.id) }
                                        )
                                    }
                                }
                                if (hasFinancial) {
                                    adaptiveTwoColumnItems(
                                        itemsList = snapshot.financialGoals.take(block.maxItems),
                                        isWide = isWide,
                                        keyPrefix = "home_fg",
                                        keyOf = { it.id }
                                    ) { fg ->
                                        HomeFinancialGoalCard(
                                            goal = fg,
                                            useSubtleColor = useSubtleColor,
                                            onClick = onOpenFinance
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "blk_crm_radar_hdr") {
                    SectionHeader(
                        title = "Radar CRM",
                        trailing = if (activeCrmCount > 0) "$activeCrmCount" else null,
                        actionLabel = "Abrir CRM",
                        onAction = onOpenCrmLeads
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

private fun <T> LazyListScope.adaptiveTwoColumnItems(
    itemsList: List<T>,
    isWide: Boolean,
    keyPrefix: String,
    keyOf: (T) -> Any,
    itemContent: @Composable (T) -> Unit
) {
    if (!isWide) {
        items(itemsList, key = { "${keyPrefix}_${keyOf(it)}" }) { item ->
            itemContent(item)
        }
    } else {
        items(
            items = itemsList.chunked(2),
            key = { row -> "${keyPrefix}_row_${keyOf(row.first())}" }
        ) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    itemContent(pair[0])
                }
                if (pair.size > 1) {
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(pair[1])
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
