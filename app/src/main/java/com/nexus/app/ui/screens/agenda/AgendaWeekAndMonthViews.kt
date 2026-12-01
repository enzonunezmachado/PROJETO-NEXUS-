package com.nexus.app.ui.screens.agenda

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.ui.AgendaViewMode
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.ColoredBorderRole
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.coloredBorder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

@Composable
internal fun HorizontalWeekBoard(
    weekDays: List<LocalDate>,
    selectedDate: LocalDate,
    occurrences: List<AgendaOccurrence>,
    cardHeight: Dp,
    onSelectDay: (LocalDate) -> Unit,
    onOpenOccurrence: (AgendaOccurrence) -> Unit
) {
    val today = DateTimeUtils.todayLocalDate()
    val byDay = remember(occurrences) { occurrences.groupBy { it.occurrenceDate } }
    val listState = rememberLazyListState()
    val selectedIndex = weekDays.indexOf(selectedDate).takeIf { it >= 0 } ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val expandAllSeven = maxWidth >= 720.dp
        val useCompactWeekPadding = maxWidth < 840.dp
        val scrollableCardWidth = if (maxWidth >= 560.dp) {
            ((maxWidth - 36.dp) / 4f).coerceIn(145.dp, 220.dp)
        } else {
            ((maxWidth - 20.dp) / 2.25f).coerceIn(148.dp, 205.dp)
        }

        LaunchedEffect(selectedDate, expandAllSeven) {
            if (!expandAllSeven) {
                listState.animateScrollToItem(selectedIndex)
            }
        }

        if (expandAllSeven) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                weekDays.forEach { day ->
                    WeekDayBoardCard(
                        day = day,
                        dayItems = byDay[day].orEmpty(),
                        isSelected = day == selectedDate,
                        isToday = day == today,
                        compactPadding = useCompactWeekPadding,
                        onSelectDay = { onSelectDay(day) },
                        onOpenOccurrence = onOpenOccurrence,
                        modifier = Modifier
                            .weight(1f)
                            .height(cardHeight)
                    )
                }
            }
        } else {
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(weekDays, key = { it.toString() }) { day ->
                    WeekDayBoardCard(
                        day = day,
                        dayItems = byDay[day].orEmpty(),
                        isSelected = day == selectedDate,
                        isToday = day == today,
                        compactPadding = false,
                        onSelectDay = { onSelectDay(day) },
                        onOpenOccurrence = onOpenOccurrence,
                        modifier = Modifier
                            .width(scrollableCardWidth)
                            .height(cardHeight)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekDayBoardCard(
    day: LocalDate,
    dayItems: List<AgendaOccurrence>,
    isSelected: Boolean,
    isToday: Boolean,
    compactPadding: Boolean,
    onSelectDay: () -> Unit,
    onOpenOccurrence: (AgendaOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val weekdayShort = day.dayOfWeek
        .getDisplayName(TextStyle.SHORT, DateTimeUtils.LOCALE_PT_BR)
        .replace(".", "")
        .uppercase(DateTimeUtils.LOCALE_PT_BR)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceElevated,
        border = when {
            isSelected -> palette.coloredBorder(palette.accentNeon, ColoredBorderRole.DAY_CARD_SELECTED)
            isToday -> palette.coloredBorder(palette.info, ColoredBorderRole.DAY_CARD_TODAY)
            else -> BorderStroke(1.dp, palette.border)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compactPadding) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSelectDay)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = weekdayShort,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            isSelected -> palette.accentNeon
                            isToday -> palette.info
                            else -> palette.textSecondary
                        }
                    )
                    Text(
                        text = DateTimeUtils.formatDayMonth(day),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                }
                if (dayItems.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.surface
                    ) {
                        Text(
                            text = "${dayItems.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (dayItems.any { it.isOverdue }) palette.danger else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))

            if (dayItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSelectDay),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Livre",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayItems.forEach { occ ->
                        WeekCardOccurrenceItem(
                            occurrence = occ,
                            onClick = { onOpenOccurrence(occ) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekCardOccurrenceItem(
    occurrence: AgendaOccurrence,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val statusColor = resolveOccurrenceStatusColor(occurrence)
    val strike = occurrence.isDoneOrSettled && occurrence.kind == AgendaOccurrenceKind.TASK
    val timeText = when {
        occurrence.kind == AgendaOccurrenceKind.FINANCE && occurrence.amountCents != null ->
            (if (occurrence.isIncome) "+" else "-") + DateTimeUtils.formatBrl(occurrence.amountCents)
        occurrence.isAllDay -> "Dia todo"
        else -> DateTimeUtils.formatTime(occurrence.startAt)
    }
    val kindIcon = when (occurrence.kind) {
        AgendaOccurrenceKind.TASK -> if (occurrence.isDoneOrSettled) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked
        AgendaOccurrenceKind.APPOINTMENT -> Icons.Outlined.Schedule
        AgendaOccurrenceKind.EVENT -> Icons.Outlined.ConfirmationNumber
        AgendaOccurrenceKind.FINANCE -> Icons.Outlined.AccountBalanceWallet
        AgendaOccurrenceKind.PROJECT -> Icons.Outlined.FolderOpen
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = palette.surface,
        border = if (occurrence.hasConflict) {
            palette.coloredBorder(palette.warning, ColoredBorderRole.COMPACT_ITEM)
        } else {
            BorderStroke(1.dp, palette.border)
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = kindIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(13.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (strike) palette.textSecondary else palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (occurrence.recurrenceId != null || occurrence.isVirtualRecurrence) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Recorrente",
                            tint = palette.accentNeon,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (occurrence.isOverdue) palette.danger else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun DateNavigationBar(
    viewMode: AgendaViewMode,
    selectedDate: LocalDate,
    isCollapsed: Boolean,
    onToggleExpand: () -> Unit,
    onDateChange: (LocalDate) -> Unit
) {
    val palette = LocalNexusPalette.current
    val label = when (viewMode) {
        AgendaViewMode.DAY -> DateTimeUtils.formatFullDateWithWeekday(selectedDate)
        AgendaViewMode.WEEK -> {
            val start = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val end = start.plusDays(6)
            "Semana ${DateTimeUtils.formatDayMonth(start)} – ${DateTimeUtils.formatDayMonth(end)}"
        }
        AgendaViewMode.MONTH -> DateTimeUtils.formatMonthYear(selectedDate)
        AgendaViewMode.LIST -> "Cronológica"
    }

    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    val prev = when (viewMode) {
                        AgendaViewMode.DAY -> selectedDate.minusDays(1)
                        AgendaViewMode.WEEK -> selectedDate.minusWeeks(1)
                        AgendaViewMode.MONTH -> selectedDate.minusMonths(1)
                        AgendaViewMode.LIST -> selectedDate
                    }
                    onDateChange(prev)
                }
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Anterior")
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (isCollapsed) onToggleExpand() else onDateChange(DateTimeUtils.todayLocalDate())
                    }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textPrimary
                )
                when {
                    isCollapsed -> {
                        Text(
                            text = "Dia ${DateTimeUtils.formatDayMonth(selectedDate)} · Toque para expandir",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.accentNeon
                        )
                    }
                    selectedDate != DateTimeUtils.todayLocalDate() -> {
                        Text(
                            text = "Toque para voltar a hoje",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.info
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    val next = when (viewMode) {
                        AgendaViewMode.DAY -> selectedDate.plusDays(1)
                        AgendaViewMode.WEEK -> selectedDate.plusWeeks(1)
                        AgendaViewMode.MONTH -> selectedDate.plusMonths(1)
                        AgendaViewMode.LIST -> selectedDate
                    }
                    onDateChange(next)
                }
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Próximo")
            }
        }
    }
}

@Composable
internal fun MonthCalendarGrid(
    selectedDate: LocalDate,
    occurrences: List<AgendaOccurrence>,
    onDateSelected: (LocalDate) -> Unit
) {
    val palette = LocalNexusPalette.current
    val yearMonth = YearMonth.from(selectedDate)
    val firstDay = yearMonth.atDay(1)
    val offset = (firstDay.dayOfWeek.value - 1)
    val daysInMonth = yearMonth.lengthOfMonth()
    val datesWithItems = remember(occurrences) { occurrences.map { it.occurrenceDate }.toSet() }
    val overdueDates = remember(occurrences) {
        occurrences.filter { it.isOverdue }.map { it.occurrenceDate }.toSet()
    }
    val today = DateTimeUtils.todayLocalDate()
    val weekHeaders = listOf("S", "T", "Q", "Q", "S", "S", "D")

    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekHeaders.forEach { dayName ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val totalCells = offset + daysInMonth
        val rows = (totalCells + 6) / 7
        for (row in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val dayNumber = cellIndex - offset + 1
                    if (dayNumber in 1..daysInMonth) {
                        val cellDate = yearMonth.atDay(dayNumber)
                        val isSelected = cellDate == selectedDate
                        val isToday = cellDate == today
                        val hasEvents = cellDate in datesWithItems
                        val hasOverdue = cellDate in overdueDates

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onDateSelected(cellDate) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) palette.highlight else palette.surface,
                            border = if (isToday && !isSelected) {
                                palette.coloredBorder(palette.accentNeon, ColoredBorderRole.COMPACT_ITEM)
                            } else {
                                null
                            }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = dayNumber.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isSelected) palette.background else palette.textPrimary
                                )
                                if (hasEvents) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> palette.background
                                                    hasOverdue -> palette.danger
                                                    else -> palette.accentNeon
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
