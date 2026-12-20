package com.nexus.app.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime

fun isNightReviewWindow(hourOfDay: Int): Boolean = hourOfDay >= 18

fun buildBriefingHeadlineSummary(
    todayTasksCount: Int,
    overdueTasksCount: Int,
    todayAppointmentsCount: Int,
    billsDueAmountCents: Long,
    activeCrmCount: Int
): String {
    val parts = buildList {
        if (todayTasksCount > 0) add("$todayTasksCount tarefa(s) hoje")
        if (overdueTasksCount > 0) add("$overdueTasksCount atrasada(s)")
        if (todayAppointmentsCount > 0) add("$todayAppointmentsCount compromisso(s)")
        if (billsDueAmountCents > 0L) add("Contas: ${DateTimeUtils.formatBrl(billsDueAmountCents)}")
        if (activeCrmCount > 0) add("$activeCrmCount lead(s) CRM")
    }
    return if (parts.isEmpty()) {
        "Dia livre — revise sua rotina ou capture novas ideias na IA."
    } else {
        parts.joinToString(" · ")
    }
}

@Composable
internal fun HomeDailyBriefingBannerCard(
    dailyBriefing: DailyBriefingSnapshot,
    activeCrmCount: Int,
    onOpenMorningBriefing: () -> Unit,
    onOpenNightReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val isNight = remember { isNightReviewWindow(LocalTime.now().hour) }
    val summaryText = remember(dailyBriefing, activeCrmCount) {
        buildBriefingHeadlineSummary(
            todayTasksCount = dailyBriefing.todayTasks.size,
            overdueTasksCount = dailyBriefing.overdueTasks.size,
            todayAppointmentsCount = dailyBriefing.todayAppointments.size,
            billsDueAmountCents = dailyBriefing.totalBillsDueAmountCents,
            activeCrmCount = activeCrmCount
        )
    }

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = if (isNight) onOpenNightReview else onOpenMorningBriefing
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isNight) Icons.Outlined.Bedtime else Icons.Outlined.WbSunny,
                contentDescription = null,
                tint = if (isNight) palette.info else palette.warning,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isNight) "Revisão da Noite" else "Briefing da Manhã",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexusGlassPill(
                selected = !isNight,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                onClick = onOpenMorningBriefing
            ) {
                Icon(
                    imageVector = Icons.Outlined.WbSunny,
                    contentDescription = null,
                    tint = if (!isNight) palette.background else palette.textPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (dailyBriefing.isReviewedToday) "Manhã ✓" else "Manhã",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (!isNight) palette.background else palette.textPrimary
                )
            }
            NexusGlassPill(
                selected = isNight,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                onClick = onOpenNightReview
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bedtime,
                    contentDescription = null,
                    tint = if (isNight) palette.background else palette.textPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Revisão da noite",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isNight) palette.background else palette.textPrimary
                )
            }
        }
    }
}
