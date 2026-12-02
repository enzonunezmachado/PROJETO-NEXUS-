package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.domain.rules.DateRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

internal class RepositoryRoutineAndBriefingObservers(
    database: NexusDatabase,
    private val core: RepositoryCore,
    private val queries: RepositoryQueryObservers
) {
    private val routineSettingsDao = database.routineAssistantSettingsDao()
    private val reminderDao = database.reminderDao()
    private val briefingHistoryDao = database.briefingHistoryDao()

    fun observeRoutineSettings(): Flow<RoutineAssistantSettingsEntity> =
        routineSettingsDao.observeSettings().combine(flowOf(Unit)) { entity, _ ->
            entity ?: core.defaultRoutineSettings(DateTimeUtils.nowEpochMillis())
        }

    fun observeReminders(): Flow<List<ReminderEntity>> = reminderDao.observeAll()

    fun observeBriefingHistory(): Flow<List<BriefingHistoryEntity>> = briefingHistoryDao.observeLatest()

    fun observeDailyBriefingSnapshot(): Flow<DailyBriefingSnapshot> =
        combine(
            queries.observeAgendaSources(),
            queries.observeTasksWithDetails(),
            queries.observeEventsWithDetails(),
            queries.observeTransactionsWithDetails(),
            combine(queries.observeCardsWithStatements(), observeBriefingHistory()) { c, h -> c to h }
        ) { agendaSources, tasks, events, transactions, (cards, history) ->
            val today = DateTimeUtils.todayLocalDate()
            val todayIso = today.toString()
            val now = DateTimeUtils.nowEpochMillis()

            val todayOccurrences = AgendaEngine.expand(
                window = DateRange(today, today),
                sources = agendaSources,
                filters = AgendaFilters(showPaid = true),
                today = today,
                nowEpoch = now
            )

            val todayAppointments = todayOccurrences
                .filter { it.sourceType == AgendaSourceType.APPOINTMENT }
                .mapNotNull { AgendaEngine.toAppointmentItem(it, agendaSources) }

            val todayTasks = tasks.filter { details ->
                !details.task.status.isTerminal &&
                    details.task.dueAt != null &&
                    DateTimeUtils.epochToLocalDate(details.task.dueAt) == today
            }
            val overdueTasks = tasks.filter { AgendaEngine.isTaskOverdue(it.task, now, today) }

            val materializedTodayEvents = events.filter { ew ->
                ew.event.eventStatus != EventLifecycleStatus.CANCELLED &&
                    !DateTimeUtils.epochToLocalDate(ew.event.startAt).isAfter(today) &&
                    !DateTimeUtils.epochToLocalDate(ew.event.endAt).isBefore(today)
            }
            val virtualTodayEvents = todayOccurrences
                .filter { it.sourceType == AgendaSourceType.EVENT && it.isVirtualRecurrence }
                .mapNotNull { AgendaEngine.toVirtualEventWithDetails(it, agendaSources) }
                .filter { it.event.eventStatus != EventLifecycleStatus.CANCELLED }
                .distinctBy { it.event.id }
            val todayEvents = (materializedTodayEvents + virtualTodayEvents).sortedBy { it.event.startAt }

            val billsDueToday = transactions.filter { tw ->
                val tx = tw.transaction
                AgendaEngine.isDirectAgendaBill(tx) &&
                    DateTimeUtils.epochToLocalDate(tx.dueAt!!) == today
            }
            val overdueBills = transactions.filter { tw ->
                val tx = tw.transaction
                AgendaEngine.isDirectAgendaBill(tx) && tx.status == FinancialStatus.OVERDUE
            }
            val statementsDue = cards.flatMap { it.statements }
                .filter { sw ->
                    sw.statement.status != StatementStatus.PAID &&
                        sw.totalCents > 0L &&
                        !DateTimeUtils.epochToLocalDate(sw.statement.dueAt).isAfter(today)
                }

            val reviewedToday = history.any {
                it.briefingType == BriefingType.MORNING && it.dateIso == todayIso && it.reviewedAt != null
            }

            DailyBriefingSnapshot(
                dateIso = todayIso,
                todayAppointments = todayAppointments,
                todayTasks = todayTasks,
                overdueTasks = overdueTasks,
                todayEvents = todayEvents,
                billsDueToday = billsDueToday,
                overdueBills = overdueBills,
                statementsDueTodayOrOverdue = statementsDue,
                isReviewedToday = reviewedToday
            )
        }

    fun observeNightReviewSnapshot(): Flow<NightReviewSnapshot> =
        combine(
            queries.observeAgendaSources(),
            queries.observeTasksWithDetails(),
            queries.observeEventsWithDetails(),
            queries.observeTransactionsWithDetails(),
            observeBriefingHistory()
        ) { agendaSources, tasks, events, transactions, history ->
            val today = DateTimeUtils.todayLocalDate()
            val tomorrow = today.plusDays(1)
            val todayIso = today.toString()
            val now = DateTimeUtils.nowEpochMillis()

            val tomorrowOccurrences = AgendaEngine.expand(
                window = DateRange(tomorrow, tomorrow),
                sources = agendaSources,
                filters = AgendaFilters(showPaid = true),
                today = today,
                nowEpoch = now
            )

            val completedToday = tasks.filter { details ->
                details.task.status == TaskStatus.COMPLETED &&
                    details.task.completedAt?.let { DateTimeUtils.epochToLocalDate(it) == today } == true
            }

            val pendingTodayOrOverdue = tasks.filter { details ->
                val t = details.task
                !t.status.isTerminal && (
                    AgendaEngine.isTaskOverdue(t, now, today) ||
                        (t.dueAt != null && DateTimeUtils.epochToLocalDate(t.dueAt) == today)
                    )
            }

            val pendingBillsTodayOrOverdue = transactions.filter { tw ->
                val tx = tw.transaction
                AgendaEngine.isDirectAgendaBill(tx) &&
                    !DateTimeUtils.epochToLocalDate(tx.dueAt!!).isAfter(today)
            }

            val tomorrowAppointments = tomorrowOccurrences
                .filter { it.sourceType == AgendaSourceType.APPOINTMENT }
                .mapNotNull { AgendaEngine.toAppointmentItem(it, agendaSources) }

            val tomorrowTasks = tasks.filter { details ->
                !details.task.status.isTerminal &&
                    details.task.dueAt != null &&
                    DateTimeUtils.epochToLocalDate(details.task.dueAt) == tomorrow
            }

            val materializedTomorrowEvents = events.filter { ew ->
                ew.event.eventStatus != EventLifecycleStatus.CANCELLED &&
                    !DateTimeUtils.epochToLocalDate(ew.event.startAt).isAfter(tomorrow) &&
                    !DateTimeUtils.epochToLocalDate(ew.event.endAt).isBefore(tomorrow)
            }
            val virtualTomorrowEvents = tomorrowOccurrences
                .filter { it.sourceType == AgendaSourceType.EVENT && it.isVirtualRecurrence }
                .mapNotNull { AgendaEngine.toVirtualEventWithDetails(it, agendaSources) }
                .filter { it.event.eventStatus != EventLifecycleStatus.CANCELLED }
                .distinctBy { it.event.id }
            val tomorrowEvents = (materializedTomorrowEvents + virtualTomorrowEvents).sortedBy { it.event.startAt }

            val tomorrowBills = transactions.filter { tw ->
                val tx = tw.transaction
                AgendaEngine.isDirectAgendaBill(tx) &&
                    DateTimeUtils.epochToLocalDate(tx.dueAt!!) == tomorrow
            }

            val reviewedTonight = history.any {
                it.briefingType == BriefingType.NIGHT_REVIEW && it.dateIso == todayIso && it.reviewedAt != null
            }

            NightReviewSnapshot(
                dateIso = todayIso,
                completedTasksToday = completedToday,
                pendingTasksTodayOrOverdue = pendingTodayOrOverdue,
                pendingBillsTodayOrOverdue = pendingBillsTodayOrOverdue,
                tomorrowAppointments = tomorrowAppointments,
                tomorrowTasks = tomorrowTasks,
                tomorrowEvents = tomorrowEvents,
                tomorrowBills = tomorrowBills,
                isReviewedTonight = reviewedTonight
            )
        }
}
