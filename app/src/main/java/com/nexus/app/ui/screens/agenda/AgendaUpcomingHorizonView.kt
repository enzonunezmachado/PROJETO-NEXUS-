package com.nexus.app.ui.screens.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.format.TextStyle

internal data class AgendaUpcomingHorizon(
    val todayItems: List<AgendaOccurrence>,
    val tomorrowItems: List<AgendaOccurrence>,
    val next7DaysItems: List<AgendaOccurrence>
) {
    val isEmpty: Boolean
        get() = todayItems.isEmpty() && tomorrowItems.isEmpty() && next7DaysItems.isEmpty()
}

internal fun buildAgendaUpcomingHorizonBuckets(
    occurrences: List<AgendaOccurrence>,
    today: LocalDate
): AgendaUpcomingHorizon {
    val tomorrow = today.plusDays(1)
    val horizonEnd = today.plusDays(7)
    val comparator = compareBy<AgendaOccurrence>(
        { it.occurrenceDate },
        { !it.isAllDay },
        { it.sortEpochMillis },
        { it.title.lowercase() }
    )
    val todayItems = occurrences
        .filter { it.occurrenceDate == today }
        .sortedWith(comparator)
    val tomorrowItems = occurrences
        .filter { it.occurrenceDate == tomorrow }
        .sortedWith(comparator)
    val next7DaysItems = occurrences
        .filter { it.occurrenceDate in today.plusDays(2)..horizonEnd }
        .sortedWith(comparator)
    return AgendaUpcomingHorizon(
        todayItems = todayItems,
        tomorrowItems = tomorrowItems,
        next7DaysItems = next7DaysItems
    )
}

@Composable
internal fun AgendaHorizonBucketCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    items: List<AgendaOccurrence>,
    showDateInMeta: Boolean,
    onToggleTaskComplete: (String) -> Unit,
    onOpenOccurrence: (AgendaOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accentColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
            ) {
                Text(
                    text = "${items.size}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        items.forEachIndexed { index, occ ->
            if (index > 0) {
                HorizontalDivider(
                    color = palette.border.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            AgendaHorizonOccurrenceRow(
                occurrence = occ,
                showDateInMeta = showDateInMeta,
                onToggleTaskComplete = if (occ.sourceType == AgendaSourceType.TASK && !occ.isVirtualRecurrence) {
                    { onToggleTaskComplete(occ.sourceId) }
                } else {
                    null
                },
                onClick = { onOpenOccurrence(occ) }
            )
        }
    }
}

@Composable
private fun AgendaHorizonOccurrenceRow(
    occurrence: AgendaOccurrence,
    showDateInMeta: Boolean,
    onToggleTaskComplete: (() -> Unit)?,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val kindColor = when (occurrence.kind) {
        AgendaOccurrenceKind.APPOINTMENT -> palette.info
        AgendaOccurrenceKind.TASK -> if (occurrence.isOverdue) palette.danger else palette.textPrimary
        AgendaOccurrenceKind.EVENT -> palette.accentNeon
        AgendaOccurrenceKind.FINANCE -> if (occurrence.isIncome) palette.positive else palette.warning
        AgendaOccurrenceKind.PROJECT -> palette.warning
    }
    val kindLabel = when (occurrence.kind) {
        AgendaOccurrenceKind.APPOINTMENT -> "Compromisso"
        AgendaOccurrenceKind.TASK -> "Tarefa"
        AgendaOccurrenceKind.EVENT -> "Evento"
        AgendaOccurrenceKind.FINANCE -> if (occurrence.isIncome) "Receita" else "Conta"
        AgendaOccurrenceKind.PROJECT -> "Projeto"
    }
    val datePrefix = if (showDateInMeta) {
        val weekdayShort = occurrence.occurrenceDate.dayOfWeek
            .getDisplayName(TextStyle.SHORT, DateTimeUtils.LOCALE_PT_BR)
            .replace(".", "")
            .replaceFirstChar { it.titlecase(DateTimeUtils.LOCALE_PT_BR) }
        "$weekdayShort ${DateTimeUtils.formatDayMonth(occurrence.occurrenceDate)}"
    } else {
        null
    }
    val timeText = if (occurrence.isAllDay) {
        "Dia inteiro"
    } else {
        val start = DateTimeUtils.formatTime(occurrence.startAt)
        val end = occurrence.endAt?.let { DateTimeUtils.formatTime(it) }
        if (end != null && end != start) "$start–$end" else start
    }
    val metaText = buildList {
        if (datePrefix != null) add(datePrefix)
        add(timeText)
        if (occurrence.subtitle.isNotBlank()) add(occurrence.subtitle)
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (occurrence.kind == AgendaOccurrenceKind.TASK) {
            val iconModifier = if (onToggleTaskComplete != null) {
                Modifier
                    .size(21.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleTaskComplete)
            } else {
                Modifier.size(21.dp)
            }
            Icon(
                imageVector = if (occurrence.isDoneOrSettled) {
                    Icons.Outlined.CheckCircle
                } else {
                    Icons.Outlined.RadioButtonUnchecked
                },
                contentDescription = if (occurrence.isDoneOrSettled) "Concluída" else "Tarefa",
                tint = if (occurrence.isDoneOrSettled) palette.positive else kindColor,
                modifier = iconModifier
            )
        } else {
            val icon = when (occurrence.kind) {
                AgendaOccurrenceKind.APPOINTMENT -> Icons.Outlined.Schedule
                AgendaOccurrenceKind.EVENT -> Icons.Outlined.Event
                AgendaOccurrenceKind.FINANCE -> Icons.Outlined.AccountBalanceWallet
                AgendaOccurrenceKind.PROJECT -> Icons.Outlined.Flag
                AgendaOccurrenceKind.TASK -> Icons.Outlined.RadioButtonUnchecked
            }
            Icon(
                imageVector = icon,
                contentDescription = kindLabel,
                tint = kindColor,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = occurrence.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (occurrence.isDoneOrSettled) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (occurrence.isDoneOrSettled) palette.textSecondary else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (occurrence.recurrenceId != null || occurrence.isVirtualRecurrence) {
                    Icon(
                        imageVector = Icons.Outlined.Repeat,
                        contentDescription = "Recorrente",
                        tint = palette.accentNeon,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (occurrence.hasConflict) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Conflito de horário",
                        tint = palette.warning,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (occurrence.isOverdue && !occurrence.isDoneOrSettled) palette.danger else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val amount = occurrence.amountCents
        if (amount != null && amount > 0L) {
            Text(
                text = DateTimeUtils.formatBrl(amount),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (occurrence.isIncome) palette.positive else palette.warning
            )
        } else {
            Text(
                text = kindLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

internal fun formatHorizonShortDay(date: LocalDate): String {
    val weekday = date.dayOfWeek
        .getDisplayName(TextStyle.SHORT, DateTimeUtils.LOCALE_PT_BR)
        .replace(".", "")
        .replaceFirstChar { it.titlecase(DateTimeUtils.LOCALE_PT_BR) }
    return "$weekday, ${DateTimeUtils.formatDayMonth(date)}"
}
