package com.nexus.app.ui.screens.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.ui.AgendaFilterState
import com.nexus.app.ui.AgendaViewMode
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusPageHeader
import com.nexus.app.ui.components.nexusTactileClickable
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun AgendaScreen(
    occurrences: List<AgendaOccurrence>,
    categories: List<CategoryEntity>,
    filter: AgendaFilterState,
    onViewModeChange: (AgendaViewMode) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onKindFilterChange: (AgendaOccurrenceKind?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onShowPaidChange: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onOpenAppointment: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onOpenCards: () -> Unit,
    onOpenProject: (String) -> Unit,
    onCreateAppointment: () -> Unit,
    onOpenVirtualRecurringTask: (recurrenceId: String, occurrenceDateIso: String) -> Unit = { _, _ -> },
    onOpenVirtualRecurringAppointment: (recurrenceId: String, occurrenceDateIso: String) -> Unit = { _, _ -> },
    onOpenVirtualRecurringEvent: (recurrenceId: String, occurrenceDateIso: String) -> Unit = { _, _ -> },
    scheduleChecklists: List<ScheduleChecklistItemEntity> = emptyList(),
    onToggleScheduleChecklistItem: (ScheduleChecklistItemEntity) -> Unit = {},
    onToggleTaskComplete: (String) -> Unit = {},
    onMaterializeRecurringForChecklist: (AgendaOccurrence) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    var isCalendarExpanded by remember { mutableStateOf(true) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val checklistsByAppointmentId = remember(scheduleChecklists) {
        scheduleChecklists
            .filter { it.appointmentId != null }
            .groupBy { it.appointmentId!! }
            .mapValues { (_, list) -> list.sortedWith(compareBy({ it.sortOrder }, { it.createdAt })) }
    }
    val checklistsByEventId = remember(scheduleChecklists) {
        scheduleChecklists
            .filter { it.eventId != null }
            .groupBy { it.eventId!! }
            .mapValues { (_, list) -> list.sortedWith(compareBy({ it.sortOrder }, { it.createdAt })) }
    }
    val checklistForOccurrence: (AgendaOccurrence) -> List<ScheduleChecklistItemEntity> = { occ ->
        if (occ.isVirtualRecurrence) {
            emptyList()
        } else {
            when (occ.sourceType) {
                AgendaSourceType.APPOINTMENT -> checklistsByAppointmentId[occ.sourceId].orEmpty()
                AgendaSourceType.EVENT -> checklistsByEventId[occ.sourceId].orEmpty()
                else -> emptyList()
            }
        }
    }

    val openOccurrence: (AgendaOccurrence) -> Unit = { occ ->
        when (occ.sourceType) {
            AgendaSourceType.APPOINTMENT -> {
                if (occ.isVirtualRecurrence && occ.recurrenceId != null) {
                    onOpenVirtualRecurringAppointment(
                        occ.recurrenceId,
                        occ.seriesOccurrenceDateIso ?: occ.occurrenceDateIso
                    )
                } else {
                    onOpenAppointment(occ.sourceId)
                }
            }
            AgendaSourceType.TASK -> {
                if (occ.isVirtualRecurrence && occ.recurrenceId != null) {
                    onOpenVirtualRecurringTask(occ.recurrenceId, occ.occurrenceDateIso)
                } else {
                    onOpenTask(occ.sourceId)
                }
            }
            AgendaSourceType.EVENT -> {
                if (occ.isVirtualRecurrence && occ.recurrenceId != null) {
                    onOpenVirtualRecurringEvent(
                        occ.recurrenceId,
                        occ.seriesOccurrenceDateIso ?: occ.occurrenceDateIso
                    )
                } else {
                    onOpenEvent(occ.sourceId)
                }
            }
            AgendaSourceType.TRANSACTION -> onOpenTransaction(occ.sourceId)
            AgendaSourceType.STATEMENT -> onOpenCards()
            AgendaSourceType.PROJECT -> onOpenProject(occ.sourceId)
        }
    }

    val weekStart = filter.selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekDays = (0L..6L).map { weekStart.plusDays(it) }
    val weekEnd = weekDays.last()

    val today = DateTimeUtils.todayLocalDate()
    val tomorrow = today.plusDays(1)
    val horizonEnd = today.plusDays(7)
    val upcomingHorizon = remember(occurrences, today) {
        buildAgendaUpcomingHorizonBuckets(occurrences, today)
    }

    val displayedOccurrences = when (filter.viewMode) {
        AgendaViewMode.DAY, AgendaViewMode.MONTH ->
            occurrences.filter { it.occurrenceDate == filter.selectedDate }
        AgendaViewMode.WEEK ->
            occurrences.filter { it.occurrenceDate in weekStart..weekEnd }
        AgendaViewMode.LIST ->
            occurrences.filter { it.occurrenceDate in today..horizonEnd }
    }

    val activeFilterCount = listOfNotNull(
        filter.kindFilter,
        filter.categoryFilterId,
        filter.showPaid.takeIf { it }
    ).size

    val conflictsInView = displayedOccurrences
        .filter { it.sourceType == AgendaSourceType.APPOINTMENT && it.hasConflict }
        .distinctBy { it.sourceId }

    val selectedDayItems = occurrences.filter { it.occurrenceDate == filter.selectedDate }
    val dayBands = selectedDayItems.filter { it.kind == AgendaOccurrenceKind.EVENT && it.isAllDay }
    val dayRegularItems = selectedDayItems.filterNot { it.kind == AgendaOccurrenceKind.EVENT && it.isAllDay }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nexusSafeHorizontalInsets(),
        contentAlignment = Alignment.TopCenter
    ) {
        val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
        val useTabletTwoPane = maxWidth >= 840.dp && maxHeight >= 480.dp && maxWidth > maxHeight
        val weekCardHeight = if (useTabletTwoPane) {
            (maxHeight - 204.dp).coerceIn(240.dp, 560.dp)
        } else {
            (maxHeight - 224.dp).coerceIn(200.dp, 540.dp)
        }

        if (useTabletTwoPane) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AgendaHeaderRow(
                        viewMode = filter.viewMode,
                        isCalendarExpanded = isCalendarExpanded,
                        activeFilterCount = activeFilterCount,
                        onToggleExpand = { isCalendarExpanded = !isCalendarExpanded },
                        onOpenFilters = { showFilterSheet = true }
                    )
                    AgendaViewModeSelector(
                        selectedMode = filter.viewMode,
                        onViewModeChange = onViewModeChange
                    )
                }

                if (filter.viewMode == AgendaViewMode.LIST) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 116.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (conflictsInView.isNotEmpty()) {
                            item(key = "agenda_conflicts_list_wide") {
                                AgendaConflictNoticeCard(conflictCount = conflictsInView.size)
                            }
                        }
                        if (upcomingHorizon.isEmpty) {
                            item(key = "agenda_list_empty_wide") {
                                NexusEmptyState(
                                    icon = Icons.Outlined.CalendarMonth,
                                    title = "Agenda limpa nos próximos 7 dias",
                                    subtitle = "Compromissos, tarefas com prazo, eventos e contas de hoje até ${DateTimeUtils.formatDayMonth(horizonEnd)} aparecem aqui.",
                                    actionLabel = "Novo compromisso",
                                    onAction = onCreateAppointment
                                )
                            }
                        } else {
                            if (upcomingHorizon.todayItems.isNotEmpty() || upcomingHorizon.tomorrowItems.isNotEmpty()) {
                                item(key = "agenda_horizon_today_tomorrow_wide") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (upcomingHorizon.todayItems.isNotEmpty()) {
                                            AgendaHorizonBucketCard(
                                                title = "Hoje",
                                                subtitle = formatHorizonShortDay(today),
                                                accentColor = palette.accentNeon,
                                                items = upcomingHorizon.todayItems,
                                                showDateInMeta = false,
                                                onToggleTaskComplete = onToggleTaskComplete,
                                                onOpenOccurrence = openOccurrence,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (upcomingHorizon.tomorrowItems.isNotEmpty()) {
                                            AgendaHorizonBucketCard(
                                                title = "Amanhã",
                                                subtitle = formatHorizonShortDay(tomorrow),
                                                accentColor = palette.info,
                                                items = upcomingHorizon.tomorrowItems,
                                                showDateInMeta = false,
                                                onToggleTaskComplete = onToggleTaskComplete,
                                                onOpenOccurrence = openOccurrence,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                            if (upcomingHorizon.next7DaysItems.isNotEmpty()) {
                                item(key = "agenda_horizon_next7_wide") {
                                    AgendaHorizonBucketCard(
                                        title = "Próximos 7 dias",
                                        subtitle = "${DateTimeUtils.formatDayMonth(today.plusDays(2))} – ${DateTimeUtils.formatDayMonth(horizonEnd)}",
                                        accentColor = palette.warning,
                                        items = upcomingHorizon.next7DaysItems,
                                        showDateInMeta = true,
                                        onToggleTaskComplete = onToggleTaskComplete,
                                        onOpenOccurrence = openOccurrence
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val leftWeight = if (filter.viewMode == AgendaViewMode.WEEK) 0.54f else 0.45f
                    val rightWeight = 1f - leftWeight

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(leftWeight)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "agenda_two_pane_date_nav") {
                                DateNavigationBar(
                                    viewMode = filter.viewMode,
                                    selectedDate = filter.selectedDate,
                                    isCollapsed = (filter.viewMode == AgendaViewMode.MONTH || filter.viewMode == AgendaViewMode.WEEK) && !isCalendarExpanded,
                                    onToggleExpand = { isCalendarExpanded = !isCalendarExpanded },
                                    onDateChange = onDateChange
                                )
                            }

                            if (conflictsInView.isNotEmpty()) {
                                item(key = "agenda_two_pane_conflicts") {
                                    AgendaConflictNoticeCard(conflictCount = conflictsInView.size)
                                }
                            }

                            when (filter.viewMode) {
                                AgendaViewMode.WEEK -> {
                                    if (isCalendarExpanded) {
                                        item(key = "agenda_two_pane_week") {
                                            HorizontalWeekBoard(
                                                weekDays = weekDays,
                                                selectedDate = filter.selectedDate,
                                                occurrences = displayedOccurrences,
                                                cardHeight = weekCardHeight,
                                                onSelectDay = onDateChange,
                                                onOpenOccurrence = openOccurrence
                                            )
                                        }
                                    }
                                }
                                AgendaViewMode.MONTH, AgendaViewMode.DAY -> {
                                    if (filter.viewMode == AgendaViewMode.DAY || isCalendarExpanded) {
                                        item(key = "agenda_two_pane_month") {
                                            MonthCalendarGrid(
                                                selectedDate = filter.selectedDate,
                                                occurrences = occurrences,
                                                onDateSelected = onDateChange
                                            )
                                        }
                                    }
                                }
                                AgendaViewMode.LIST -> Unit
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(rightWeight)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "agenda_two_pane_day_header") {
                                NexusCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = DateTimeUtils.formatFullDateWithWeekday(filter.selectedDate),
                                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = "${selectedDayItems.size} ${if (selectedDayItems.size == 1) "item" else "itens"} neste dia",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = palette.textSecondary
                                            )
                                        }
                                        TextButton(onClick = onCreateAppointment) {
                                            Text("Novo", color = palette.info)
                                        }
                                    }
                                }
                            }

                            if (selectedDayItems.isEmpty()) {
                                item(key = "agenda_two_pane_day_empty") {
                                    NexusEmptyState(
                                        icon = Icons.Outlined.CalendarMonth,
                                        title = "Nada marcado para ${DateTimeUtils.formatDayMonth(filter.selectedDate)}",
                                        subtitle = "Os compromissos, tarefas com data, eventos e vencimentos deste dia aparecem aqui.",
                                        actionLabel = "Novo compromisso",
                                        onAction = onCreateAppointment
                                    )
                                }
                            } else {
                                if (dayBands.isNotEmpty()) {
                                    items(dayBands, key = { "tp_band_${it.stableKey}" }) { band ->
                                        AllDayEventBandCard(
                                            occurrence = band,
                                            onClick = { openOccurrence(band) }
                                        )
                                    }
                                }
                                items(dayRegularItems, key = { "tp_${it.stableKey}" }) { occ ->
                                    AgendaOccurrenceRow(
                                        occurrence = occ,
                                        showDateInMeta = false,
                                        checklistItems = checklistForOccurrence(occ),
                                        onToggleChecklistItem = onToggleScheduleChecklistItem,
                                        onMaterializeForChecklist = { onMaterializeRecurringForChecklist(occ) },
                                        onToggleTaskComplete = if (occ.sourceType == AgendaSourceType.TASK && !occ.isVirtualRecurrence) {
                                            { onToggleTaskComplete(occ.sourceId) }
                                        } else {
                                            null
                                        },
                                        onClick = { openOccurrence(occ) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = metrics.listMaxWidth)
                    .fillMaxSize()
            ) {
                AgendaHeaderRow(
                    viewMode = filter.viewMode,
                    isCalendarExpanded = isCalendarExpanded,
                    activeFilterCount = activeFilterCount,
                    onToggleExpand = { isCalendarExpanded = !isCalendarExpanded },
                    onOpenFilters = { showFilterSheet = true }
                )

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = metrics.horizontalPadding,
                        end = metrics.horizontalPadding,
                        top = 4.dp,
                        bottom = metrics.dockBottomClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "agenda_view_modes") {
                        AgendaViewModeSelector(
                            selectedMode = filter.viewMode,
                            onViewModeChange = onViewModeChange
                        )
                    }

                    if (filter.viewMode != AgendaViewMode.LIST) {
                        item(key = "agenda_date_nav") {
                            DateNavigationBar(
                                viewMode = filter.viewMode,
                                selectedDate = filter.selectedDate,
                                isCollapsed = (filter.viewMode == AgendaViewMode.MONTH || filter.viewMode == AgendaViewMode.WEEK) && !isCalendarExpanded,
                                onToggleExpand = { isCalendarExpanded = !isCalendarExpanded },
                                onDateChange = onDateChange
                            )
                        }
                    }

                    if (filter.viewMode == AgendaViewMode.MONTH && isCalendarExpanded) {
                        item(key = "agenda_month_grid") {
                            MonthCalendarGrid(
                                selectedDate = filter.selectedDate,
                                occurrences = occurrences,
                                onDateSelected = onDateChange
                            )
                        }
                    }

                    if (conflictsInView.isNotEmpty()) {
                        item(key = "agenda_conflicts") {
                            AgendaConflictNoticeCard(conflictCount = conflictsInView.size)
                        }
                    }

                    when (filter.viewMode) {
                        AgendaViewMode.DAY, AgendaViewMode.MONTH -> {
                            if (selectedDayItems.isEmpty()) {
                                item(key = "agenda_day_empty") {
                                    NexusEmptyState(
                                        icon = Icons.Outlined.CalendarMonth,
                                        title = "Nada marcado para ${DateTimeUtils.formatDayMonth(filter.selectedDate)}",
                                        subtitle = "Os compromissos, tarefas com data, eventos e vencimentos deste dia aparecem aqui.",
                                        actionLabel = "Novo compromisso",
                                        onAction = onCreateAppointment
                                    )
                                }
                            } else {
                                if (dayBands.isNotEmpty()) {
                                    items(dayBands, key = { "band_${it.stableKey}" }) { band ->
                                        AllDayEventBandCard(
                                            occurrence = band,
                                            onClick = { openOccurrence(band) }
                                        )
                                    }
                                }
                                items(dayRegularItems, key = { it.stableKey }) { occ ->
                                    AgendaOccurrenceRow(
                                        occurrence = occ,
                                        showDateInMeta = false,
                                        checklistItems = checklistForOccurrence(occ),
                                        onToggleChecklistItem = onToggleScheduleChecklistItem,
                                        onMaterializeForChecklist = { onMaterializeRecurringForChecklist(occ) },
                                        onToggleTaskComplete = if (occ.sourceType == AgendaSourceType.TASK && !occ.isVirtualRecurrence) {
                                            { onToggleTaskComplete(occ.sourceId) }
                                        } else {
                                            null
                                        },
                                        onClick = { openOccurrence(occ) }
                                    )
                                }
                            }
                        }

                        AgendaViewMode.WEEK -> {
                            if (isCalendarExpanded) {
                                item(key = "agenda_week_board") {
                                    HorizontalWeekBoard(
                                        weekDays = weekDays,
                                        selectedDate = filter.selectedDate,
                                        occurrences = displayedOccurrences,
                                        cardHeight = weekCardHeight,
                                        onSelectDay = onDateChange,
                                        onOpenOccurrence = openOccurrence
                                    )
                                }
                            } else {
                                if (selectedDayItems.isEmpty()) {
                                    item(key = "agenda_week_collapsed_empty") {
                                        NexusEmptyState(
                                            icon = Icons.Outlined.CalendarMonth,
                                            title = "Nada marcado para ${DateTimeUtils.formatDayMonth(filter.selectedDate)}",
                                            subtitle = "Expanda a semana acima para ver todos os dias ou adicione um novo compromisso.",
                                            actionLabel = "Novo compromisso",
                                            onAction = onCreateAppointment
                                        )
                                    }
                                } else {
                                    if (dayBands.isNotEmpty()) {
                                        items(dayBands, key = { "wcband_${it.stableKey}" }) { band ->
                                            AllDayEventBandCard(
                                                occurrence = band,
                                                onClick = { openOccurrence(band) }
                                            )
                                        }
                                    }
                                    items(dayRegularItems, key = { "wc_${it.stableKey}" }) { occ ->
                                        AgendaOccurrenceRow(
                                            occurrence = occ,
                                            showDateInMeta = false,
                                            checklistItems = checklistForOccurrence(occ),
                                            onToggleChecklistItem = onToggleScheduleChecklistItem,
                                            onMaterializeForChecklist = { onMaterializeRecurringForChecklist(occ) },
                                            onToggleTaskComplete = if (occ.sourceType == AgendaSourceType.TASK && !occ.isVirtualRecurrence) {
                                                { onToggleTaskComplete(occ.sourceId) }
                                            } else {
                                                null
                                            },
                                            onClick = { openOccurrence(occ) }
                                        )
                                    }
                                }
                            }
                        }

                        AgendaViewMode.LIST -> {
                            if (upcomingHorizon.isEmpty) {
                                item(key = "agenda_list_empty") {
                                    NexusEmptyState(
                                        icon = Icons.Outlined.CalendarMonth,
                                        title = "Agenda limpa nos próximos 7 dias",
                                        subtitle = "Compromissos, tarefas com prazo, eventos e contas de hoje até ${DateTimeUtils.formatDayMonth(horizonEnd)} aparecem aqui.",
                                        actionLabel = "Novo compromisso",
                                        onAction = onCreateAppointment
                                    )
                                }
                            } else {
                                if (upcomingHorizon.todayItems.isNotEmpty()) {
                                    item(key = "agenda_horizon_today") {
                                        AgendaHorizonBucketCard(
                                            title = "Hoje",
                                            subtitle = formatHorizonShortDay(today),
                                            accentColor = palette.accentNeon,
                                            items = upcomingHorizon.todayItems,
                                            showDateInMeta = false,
                                            onToggleTaskComplete = onToggleTaskComplete,
                                            onOpenOccurrence = openOccurrence
                                        )
                                    }
                                }
                                if (upcomingHorizon.tomorrowItems.isNotEmpty()) {
                                    item(key = "agenda_horizon_tomorrow") {
                                        AgendaHorizonBucketCard(
                                            title = "Amanhã",
                                            subtitle = formatHorizonShortDay(tomorrow),
                                            accentColor = palette.info,
                                            items = upcomingHorizon.tomorrowItems,
                                            showDateInMeta = false,
                                            onToggleTaskComplete = onToggleTaskComplete,
                                            onOpenOccurrence = openOccurrence
                                        )
                                    }
                                }
                                if (upcomingHorizon.next7DaysItems.isNotEmpty()) {
                                    item(key = "agenda_horizon_next7") {
                                        AgendaHorizonBucketCard(
                                            title = "Próximos 7 dias",
                                            subtitle = "${DateTimeUtils.formatDayMonth(today.plusDays(2))} – ${DateTimeUtils.formatDayMonth(horizonEnd)}",
                                            accentColor = palette.warning,
                                            items = upcomingHorizon.next7DaysItems,
                                            showDateInMeta = true,
                                            onToggleTaskComplete = onToggleTaskComplete,
                                            onOpenOccurrence = openOccurrence
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        AgendaFilterBottomSheet(
            filter = filter,
            categories = categories,
            onKindFilterChange = onKindFilterChange,
            onCategoryFilterChange = onCategoryFilterChange,
            onShowPaidChange = onShowPaidChange,
            onClearFilters = onClearFilters,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun AgendaHeaderRow(
    viewMode: AgendaViewMode,
    isCalendarExpanded: Boolean,
    activeFilterCount: Int,
    onToggleExpand: () -> Unit,
    onOpenFilters: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusPageHeader(title = "Agenda") {
        if (viewMode == AgendaViewMode.MONTH || viewMode == AgendaViewMode.WEEK) {
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                onClick = onToggleExpand
            ) {
                Icon(
                    imageVector = if (isCalendarExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (isCalendarExpanded) "Recolher calendário" else "Expandir calendário",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        NexusGlassPill(
            selected = activeFilterCount > 0,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            onClick = onOpenFilters
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Filtrar Agenda",
                tint = if (activeFilterCount > 0) palette.background else palette.textPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (activeFilterCount > 0) "Filtros ($activeFilterCount)" else "Filtros",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (activeFilterCount > 0) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = if (activeFilterCount > 0) palette.background else palette.textPrimary
            )
        }
    }
}

@Composable
private fun AgendaViewModeSelector(
    selectedMode: AgendaViewMode,
    onViewModeChange: (AgendaViewMode) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        contentPadding = PaddingValues(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AgendaViewMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .semantics { selected = isSelected }
                        .background(
                            if (isSelected) {
                                if (palette.isDark) Color.White else palette.highlight
                            } else {
                                Color.Transparent
                            }
                        )
                        .nexusTactileClickable(pressedScale = 0.96f) {
                            onViewModeChange(mode)
                        }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            if (palette.isDark) palette.background else Color.White
                        } else {
                            palette.textSecondary
                        }
                    )
                }
            }
        }
    }
}
