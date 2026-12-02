package com.nexus.app.ui.screens.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun EventSummaryCard(
    item: EventWithDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val ev = item.event
    val dateLabel = if (ev.isAllDay) {
        "${DateTimeUtils.formatDate(ev.startAt)} · Dia inteiro"
    } else {
        "${DateTimeUtils.formatDate(ev.startAt)} · ${DateTimeUtils.formatTime(ev.startAt)}–${DateTimeUtils.formatTime(ev.endAt)}"
    }
    val placeText = listOf(ev.locationName, ev.city).filter { it.isNotBlank() }.joinToString(", ")

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ev.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ev.ticketStatus.label,
                style = MaterialTheme.typography.labelMedium,
                color = when (ev.ticketStatus) {
                    TicketStatus.PAID, TicketStatus.BOUGHT, TicketStatus.FREE -> palette.positive
                    TicketStatus.PENDING, TicketStatus.PARTIALLY_PAID, TicketStatus.NOT_BOUGHT -> palette.warning
                    TicketStatus.CANCELLED -> palette.danger
                }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        val meta = buildList {
            add(dateLabel)
            if (placeText.isNotBlank()) add(placeText)
            item.category?.let { add(it.name) }
        }.joinToString(" · ")
        if (ev.recurrenceId != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = "Evento recorrente",
                    tint = palette.accentNeon,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Recorrente",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentNeon
                )
                Text(
                    text = "· $meta",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
        } else {
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }

        if (item.estimatedTotalCostCents > 0L || item.linkedTasks.isNotEmpty() || item.checklistTotalCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            val extra = buildList {
                if (item.estimatedTotalCostCents > 0L) {
                    add("Custo total: ${DateTimeUtils.formatBrl(item.estimatedTotalCostCents)}")
                    add("Pago: ${DateTimeUtils.formatBrl(item.paidTotalCostCents)}")
                }
                if (item.linkedTasks.isNotEmpty()) {
                    add("${item.linkedTasks.size} tarefa(s)")
                }
                if (item.checklistTotalCount > 0) {
                    add("Checklist: ${item.checklistDoneCount}/${item.checklistTotalCount}")
                }
            }.joinToString(" · ")
            Text(
                text = extra,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }
    }
}
