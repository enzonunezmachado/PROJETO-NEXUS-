package com.nexus.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun AppointmentCompactCard(
    item: AgendaItem.AppointmentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showConflictAlert: Boolean = true
) {
    val palette = LocalNexusPalette.current
    val appt = item.appointment
    val timeSummary = if (appt.isAllDay) {
        "${DateTimeUtils.formatDate(appt.startAt)} · Dia inteiro"
    } else {
        "${DateTimeUtils.formatDate(appt.startAt)} · ${DateTimeUtils.formatTime(appt.startAt)}–${DateTimeUtils.formatTime(appt.endAt)}"
    }

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val badgeColor = if (showConflictAlert && item.hasConflict) palette.warning else palette.textPrimary
            val badgeBorder = if (showConflictAlert && item.hasConflict) {
                palette.warning.copy(alpha = if (palette.isDark) 0.65f else 0.85f)
            } else {
                palette.border
            }
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeColor.copy(alpha = if (showConflictAlert && item.hasConflict) 0.14f else 0.08f))
                    .border(BorderStroke(1.dp, badgeBorder), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = "Compromisso",
                    tint = badgeColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appt.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val isRecurring = item.recurrenceId != null || item.isVirtualRecurrence
                val meta = buildList {
                    if (isRecurring) add("Recorrente")
                    add(timeSummary)
                    item.category?.let { add(it.name) }
                    if (appt.location.isNotBlank()) add(appt.location)
                }.joinToString(" · ")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isRecurring) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Compromisso recorrente",
                            tint = palette.accentNeon,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                if (showConflictAlert && item.hasConflict) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Conflito de horário",
                            tint = palette.warning,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Conflito com: ${item.conflictTitles.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warning
                        )
                    }
                }
            }
        }
    }
}
