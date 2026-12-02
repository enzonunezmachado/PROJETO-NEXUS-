package com.nexus.app.ui.screens.routine

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.ui.theme.LocalNexusPalette

private enum class RoutineTab(val label: String) {
    DAILY_BRIEFING("Briefing Diário"),
    NIGHT_REVIEW("Revisão Noturna"),
    NOTIFICATIONS("Notificações")
}

@Composable
fun RoutineAssistantScreen(
    dailyBriefing: DailyBriefingSnapshot,
    nightReview: NightReviewSnapshot,
    routineSettings: RoutineAssistantSettingsEntity,
    reminders: List<ReminderEntity>,
    briefingHistory: List<BriefingHistoryEntity>,
    initialTabIndex: Int = 0,
    onBack: () -> Unit,
    onMarkBriefingReviewed: (BriefingType) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onPostponeTaskToTomorrow: (String) -> Unit,
    onOpenAppointment: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onSettleTransaction: (String) -> Unit,
    onPostponeTransactionToTomorrow: (String) -> Unit,
    onOpenFinanceCards: () -> Unit,
    onSaveRoutineSettings: (RoutineAssistantSettingsEntity) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onCancelReminder: (String) -> Unit,
    onSendTestNotification: () -> Unit,
    onRescheduleAllReminders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    var selectedTabIndex by remember(initialTabIndex) {
        mutableIntStateOf(initialTabIndex.coerceIn(0, RoutineTab.entries.lastIndex))
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = palette.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Assistente de Rotina",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            }
            HorizontalDivider(color = palette.border)
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = palette.background,
            contentColor = palette.highlight,
            edgePadding = 16.dp
        ) {
            RoutineTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTabIndex == idx,
                    onClick = { selectedTabIndex = idx },
                    text = { Text(tab.label, maxLines = 1) }
                )
            }
        }

        when (RoutineTab.entries[selectedTabIndex]) {
            RoutineTab.DAILY_BRIEFING -> DailyBriefingTab(
                snapshot = dailyBriefing,
                onMarkReviewed = { onMarkBriefingReviewed(BriefingType.MORNING) },
                onOpenAppointment = onOpenAppointment,
                onOpenTask = onOpenTask,
                onToggleTaskComplete = onToggleTaskComplete,
                onPostponeTaskToTomorrow = onPostponeTaskToTomorrow,
                onOpenEvent = onOpenEvent,
                onOpenTransaction = onOpenTransaction,
                onSettleTransaction = onSettleTransaction,
                onPostponeTransactionToTomorrow = onPostponeTransactionToTomorrow,
                onOpenFinanceCards = onOpenFinanceCards
            )

            RoutineTab.NIGHT_REVIEW -> NightReviewTab(
                snapshot = nightReview,
                history = briefingHistory,
                onMarkReviewed = { onMarkBriefingReviewed(BriefingType.NIGHT_REVIEW) },
                onOpenTask = onOpenTask,
                onToggleTaskComplete = onToggleTaskComplete,
                onPostponeTaskToTomorrow = onPostponeTaskToTomorrow,
                onOpenTransaction = onOpenTransaction,
                onSettleTransaction = onSettleTransaction,
                onPostponeTransactionToTomorrow = onPostponeTransactionToTomorrow,
                onOpenAppointment = onOpenAppointment,
                onOpenEvent = onOpenEvent
            )

            RoutineTab.NOTIFICATIONS -> NotificationsSettingsTab(
                settings = routineSettings,
                reminders = reminders,
                onSaveSettings = onSaveRoutineSettings,
                onSnoozeReminder = onSnoozeReminder,
                onCancelReminder = onCancelReminder,
                onSendTestNotification = onSendTestNotification,
                onRescheduleAllReminders = onRescheduleAllReminders
            )
        }
    }
}
