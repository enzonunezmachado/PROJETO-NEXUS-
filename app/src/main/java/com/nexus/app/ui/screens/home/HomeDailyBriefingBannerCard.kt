package com.nexus.app.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.ui.components.AnimatedAttentionIcon
import com.nexus.app.ui.components.AttentionIconMotion
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalTime

fun isNightReviewWindow(hourOfDay: Int): Boolean = hourOfDay >= 19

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
    onToggleTaskComplete: (String) -> Unit = {},
    onPostponeTaskToTomorrow: (String) -> Unit = {},
    onOpenTask: (String) -> Unit = {},
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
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

    val actionableTasks = remember(dailyBriefing.overdueTasks, dailyBriefing.todayTasks) {
        val seenIds = HashSet<String>()
        buildList {
            dailyBriefing.overdueTasks.filter { !it.isCompleted && !it.isCancelled }.forEach {
                if (seenIds.add(it.task.id)) add(it to true)
            }
            dailyBriefing.todayTasks.filter { !it.isCompleted && !it.isCancelled }.forEach {
                if (seenIds.add(it.task.id)) add(it to false)
            }
        }.take(3)
    }

    var isExpanded by rememberSaveable(isNight) {
        mutableStateOf(isNight || dailyBriefing.overdueTasks.isNotEmpty())
    }
    val iconTint = if (isNight) palette.info else palette.warning

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = if (palette.isDark) 0.16f else 0.13f))
                    .border(
                        BorderStroke(1.dp, iconTint.copy(alpha = if (palette.isDark) 0.34f else 0.30f)),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedAttentionIcon(
                    imageVector = if (isNight) Icons.Outlined.Bedtime else Icons.Outlined.WbSunny,
                    contentDescription = null,
                    tint = iconTint,
                    severity = attentionSeverity,
                    motion = AttentionIconMotion.PULSE,
                    size = 17.dp,
                    peakScale = 1.12f
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isNight) "Fechamento da noite" else "Briefing da manhã",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (isExpanded) "Recolher" else "Expandir",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (actionableTasks.isNotEmpty()) {
                    HorizontalDivider(
                        color = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    actionableTasks.forEachIndexed { index, (taskItem, isOverdue) ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = palette.border.copy(alpha = 0.45f),
                                modifier = Modifier.padding(vertical = 7.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenTask(taskItem.task.id) }
                            ) {
                                Text(
                                    text = taskItem.task.title,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isOverdue) "Atrasada" else "Para hoje",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue) palette.danger else palette.textSecondary
                                )
                            }
                            Surface(
                                onClick = { onToggleTaskComplete(taskItem.task.id) },
                                shape = RoundedCornerShape(8.dp),
                                color = palette.positive.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                                border = BorderStroke(1.dp, palette.positive.copy(alpha = 0.42f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Marcar como feita",
                                        tint = palette.positive,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Feito",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.positive
                                    )
                                }
                            }
                            Surface(
                                onClick = { onPostponeTaskToTomorrow(taskItem.task.id) },
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceElevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Text(
                                    text = "Amanhã",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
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
                            text = "Revisão completa",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isNight) palette.background else palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}
