package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.notifications.NexusNotificationChannels
import com.nexus.app.notifications.NexusNotificationScheduler
import java.util.UUID

internal class RepositoryReminderCoordinator(
    database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives
) {
    private val appointmentDao = database.appointmentDao()
    private val eventDao = database.eventDao()
    private val taskDao = database.taskDao()
    private val statementDao = database.creditCardStatementDao()
    private val transactionDao = database.transactionDao()
    private val reminderDao = database.reminderDao()
    private val briefingHistoryDao = database.briefingHistoryDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val notificationScheduler = core.notificationScheduler

    suspend fun rescheduleAllRemindersInternal() {
        val now = DateTimeUtils.nowEpochMillis()
        val settings = core.getOrCreateRoutineSettings(now)

        if (!settings.notificationsEnabled) {
            reminderDao.getByStatus(ReminderStatus.ACTIVE).forEach { r ->
                notificationScheduler?.cancelAlarm(r.id)
            }
            return
        }

        syncRoutineScheduleReminder(
            sourceType = ReminderSourceType.ROUTINE_MORNING,
            sourceId = NexusNotificationScheduler.ROUTINE_MORNING_SOURCE_ID,
            enabled = settings.morningBriefingEnabled && settings.routineChannelEnabled,
            hour = settings.morningBriefingHour,
            minute = settings.morningBriefingMinute,
            title = "Briefing Diário",
            defaultMessage = "Veja seu resumo de compromissos, tarefas e vencimentos de hoje.",
            now = now
        )
        syncRoutineScheduleReminder(
            sourceType = ReminderSourceType.ROUTINE_NIGHT,
            sourceId = NexusNotificationScheduler.ROUTINE_NIGHT_SOURCE_ID,
            enabled = settings.nightReviewEnabled && settings.routineChannelEnabled,
            hour = settings.nightReviewHour,
            minute = settings.nightReviewMinute,
            title = "Revisão Noturna",
            defaultMessage = "Feche pendências de hoje e prepare a agenda de amanhã.",
            now = now
        )

        syncRecurringScheduleRemindersInternal()

        val active = reminderDao.getByStatus(ReminderStatus.ACTIVE)
        active.forEach { reminder ->
            if (ReminderRules.isEffectivelyCancelled(reminder) || !isSourceStillEligibleForNotification(reminder)) {
                notificationScheduler?.cancelAlarm(reminder.id)
                notificationScheduler?.cancelDisplayedNotification(reminder.id)
                reminderDao.upsert(
                    reminder.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            } else if (!syncPrimitives.isChannelEnabled(settings, reminder.channelId)) {
                notificationScheduler?.cancelAlarm(reminder.id)
            } else {
                val targetTrigger = if (reminder.category == ReminderCategory.ROUTINE) {
                    reminder.triggerAt
                } else {
                    NexusNotificationScheduler.adjustForQuietHours(reminder.triggerAt, settings)
                }
                if (targetTrigger > now) {
                    val updated = reminder.copy(triggerAt = targetTrigger, updatedAt = now)
                    val exact = notificationScheduler?.scheduleAlarm(updated) ?: false
                    reminderDao.upsert(updated.copy(isExactScheduled = exact))
                }
            }
        }
    }

    private suspend fun syncRoutineScheduleReminder(
        sourceType: ReminderSourceType,
        sourceId: String,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        title: String,
        defaultMessage: String,
        now: Long
    ) {
        val existing = reminderDao.getBySourceAndCategory(sourceType, sourceId, ReminderCategory.ROUTINE)
        if (!enabled) {
            if (existing != null) {
                notificationScheduler?.cancelAlarm(existing.id)
                reminderDao.upsert(existing.copy(status = ReminderStatus.CANCELLED, updatedAt = now))
            }
            return
        }
        val nextTrigger = NexusNotificationScheduler.computeNextDailyRoutineEpoch(hour, minute, now)
        val reminder = ReminderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            sourceType = sourceType,
            sourceId = sourceId,
            category = ReminderCategory.ROUTINE,
            title = title,
            message = defaultMessage,
            triggerAt = nextTrigger,
            originalDueAt = nextTrigger,
            minutesBefore = 0,
            channelId = NexusNotificationChannels.CHANNEL_ROUTINE,
            status = ReminderStatus.ACTIVE,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val exact = notificationScheduler?.scheduleAlarm(reminder) ?: false
        reminderDao.upsert(reminder.copy(isExactScheduled = exact))
    }

    suspend fun syncRecurringScheduleRemindersInternal() {
        val now = DateTimeUtils.nowEpochMillis()
        val settings = core.getOrCreateRoutineSettings(now)
        val today = DateTimeUtils.todayLocalDate()
        val reminderWindow = DateRange(today, today.plusDays(14))

        val activeRecurrences = taskRecurrenceDao.getActiveOnce()
        val allExceptions = recurrenceExceptionDao.getAllOnce()
        val allAppointments = appointmentDao.getAllOnce()
        val allEvents = eventDao.getAllOnce()

        val desiredKeys = hashSetOf<Pair<ReminderSourceType, String>>()

        val virtualAppts = RecurrenceEngine.projectVirtualAppointments(
            window = reminderWindow,
            recurrences = activeRecurrences,
            exceptions = allExceptions,
            materializedAppointments = allAppointments
        )
        virtualAppts.forEach { proj ->
            val remPref = proj.recurrence.reminderMinutesBefore
            if (remPref != null && remPref < 0) return@forEach
            val vSourceId = RecurrenceEngine.virtualOccurrenceId(proj.recurrence.id, proj.occurrenceDateIso)
            val minutes = remPref ?: settings.defaultAppointmentReminderMinutes
            val rawTrigger = NexusNotificationScheduler.computeReminderTriggerEpoch(
                dueEpoch = proj.startAt,
                hasSpecificTime = !proj.isAllDay,
                minutesBefore = minutes
            )
            val triggerAt = NexusNotificationScheduler.adjustForQuietHours(rawTrigger, settings)
            if (triggerAt <= now) return@forEach

            desiredKeys += ReminderSourceType.APPOINTMENT to vSourceId
            val existing = reminderDao.getBySourceAndCategory(
                ReminderSourceType.APPOINTMENT,
                vSourceId,
                ReminderCategory.SCHEDULE
            )
            if (existing != null &&
                (ReminderRules.isEffectivelyCancelled(existing) ||
                    existing.status == ReminderStatus.DISMISSED ||
                    (existing.snoozedUntil != null && existing.snoozedUntil > now && existing.originalDueAt == proj.startAt))
            ) {
                return@forEach
            }
            val nextMsg = buildString {
                append(
                    if (proj.isAllDay) {
                        "Dia inteiro"
                    } else {
                        "${DateTimeUtils.formatTime(proj.startAt)} - ${DateTimeUtils.formatTime(proj.endAt)}"
                    }
                )
                if (proj.effectiveLocation.isNotBlank()) append(" · ${proj.effectiveLocation}")
            }
            val entity = ReminderEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                sourceType = ReminderSourceType.APPOINTMENT,
                sourceId = vSourceId,
                category = ReminderCategory.SCHEDULE,
                title = proj.effectiveTitle,
                message = nextMsg,
                triggerAt = triggerAt,
                originalDueAt = proj.startAt,
                minutesBefore = minutes,
                channelId = NexusNotificationChannels.CHANNEL_SCHEDULE,
                status = ReminderStatus.ACTIVE,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            val shouldSchedule = settings.notificationsEnabled && settings.scheduleChannelEnabled
            val exact = if (shouldSchedule) notificationScheduler?.scheduleAlarm(entity) ?: false else false
            reminderDao.upsert(entity.copy(isExactScheduled = exact))
        }

        val virtualEvents = RecurrenceEngine.projectVirtualEvents(
            window = reminderWindow,
            recurrences = activeRecurrences,
            exceptions = allExceptions,
            materializedEvents = allEvents
        )
        virtualEvents.forEach { proj ->
            if (proj.recurrence.eventStatus == EventLifecycleStatus.CANCELLED ||
                proj.recurrence.eventStatus == EventLifecycleStatus.ATTENDED
            ) {
                return@forEach
            }
            val remPref = proj.recurrence.reminderMinutesBefore
            if (remPref != null && remPref < 0) return@forEach
            val vSourceId = RecurrenceEngine.virtualOccurrenceId(proj.recurrence.id, proj.occurrenceDateIso)
            val minutes = remPref ?: settings.defaultEventReminderMinutes
            val rawTrigger = NexusNotificationScheduler.computeReminderTriggerEpoch(
                dueEpoch = proj.startAt,
                hasSpecificTime = !proj.isAllDay,
                minutesBefore = minutes
            )
            val triggerAt = NexusNotificationScheduler.adjustForQuietHours(rawTrigger, settings)
            if (triggerAt <= now) return@forEach

            desiredKeys += ReminderSourceType.EVENT to vSourceId
            val existing = reminderDao.getBySourceAndCategory(
                ReminderSourceType.EVENT,
                vSourceId,
                ReminderCategory.SCHEDULE
            )
            if (existing != null &&
                (ReminderRules.isEffectivelyCancelled(existing) ||
                    existing.status == ReminderStatus.DISMISSED ||
                    (existing.snoozedUntil != null && existing.snoozedUntil > now && existing.originalDueAt == proj.startAt))
            ) {
                return@forEach
            }
            val nextMsg = buildString {
                append(DateTimeUtils.formatDateTime(proj.startAt))
                if (proj.effectiveLocationName.isNotBlank()) append(" · ${proj.effectiveLocationName}")
            }
            val entity = ReminderEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                sourceType = ReminderSourceType.EVENT,
                sourceId = vSourceId,
                category = ReminderCategory.SCHEDULE,
                title = "Evento: ${proj.effectiveTitle}",
                message = nextMsg,
                triggerAt = triggerAt,
                originalDueAt = proj.startAt,
                minutesBefore = minutes,
                channelId = NexusNotificationChannels.CHANNEL_EVENTS,
                status = ReminderStatus.ACTIVE,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            val shouldSchedule = settings.notificationsEnabled && settings.eventsChannelEnabled
            val exact = if (shouldSchedule) notificationScheduler?.scheduleAlarm(entity) ?: false else false
            reminderDao.upsert(entity.copy(isExactScheduled = exact))
        }

        val activeVirtualReminders = reminderDao.getByStatus(ReminderStatus.ACTIVE).filter { r ->
            RecurrenceEngine.parseVirtualOccurrenceId(r.sourceId) != null
        }
        activeVirtualReminders.forEach { reminder ->
            if ((reminder.sourceType to reminder.sourceId) !in desiredKeys) {
                notificationScheduler?.cancelAlarm(reminder.id)
                notificationScheduler?.cancelDisplayedNotification(reminder.id)
                reminderDao.deleteById(reminder.id)
            }
        }
    }

    suspend fun isSourceStillEligibleForNotification(reminder: ReminderEntity): Boolean {
        return when (reminder.sourceType) {
            ReminderSourceType.TASK -> {
                val task = taskDao.getById(reminder.sourceId) ?: return false
                !task.status.isTerminal && task.dueAt != null
            }

            ReminderSourceType.APPOINTMENT -> {
                val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(reminder.sourceId)
                if (virtualPair != null) {
                    val (recId, occIso) = virtualPair
                    val rec = taskRecurrenceDao.getById(recId) ?: return false
                    if (!rec.isActive || rec.domain != RecurrenceDomain.APPOINTMENT) return false
                    if (appointmentDao.getByRecurrenceAndDate(recId, occIso) != null) return false
                    val ex = recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                    if (ex?.exceptionType == RecurrenceExceptionType.SKIP) return false
                    val occDate = RecurrenceEngine.parseLocalDateOrNull(occIso) ?: return false
                    occDate in RecurrenceEngine.generateScheduledDates(rec, occDate)
                } else {
                    appointmentDao.getById(reminder.sourceId) != null
                }
            }

            ReminderSourceType.EVENT -> {
                val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(reminder.sourceId)
                if (virtualPair != null) {
                    val (recId, occIso) = virtualPair
                    val rec = taskRecurrenceDao.getById(recId) ?: return false
                    if (!rec.isActive || rec.domain != RecurrenceDomain.EVENT) return false
                    if (rec.eventStatus == EventLifecycleStatus.CANCELLED || rec.eventStatus == EventLifecycleStatus.ATTENDED) {
                        return false
                    }
                    if (eventDao.getByRecurrenceAndDate(recId, occIso) != null) return false
                    val ex = recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                    if (ex?.exceptionType == RecurrenceExceptionType.SKIP) return false
                    val occDate = RecurrenceEngine.parseLocalDateOrNull(occIso) ?: return false
                    occDate in RecurrenceEngine.generateScheduledDates(rec, occDate)
                } else {
                    val ev = eventDao.getById(reminder.sourceId) ?: return false
                    ev.eventStatus != EventLifecycleStatus.CANCELLED && ev.eventStatus != EventLifecycleStatus.ATTENDED
                }
            }

            ReminderSourceType.TRANSACTION -> {
                val tx = transactionDao.getById(reminder.sourceId) ?: return false
                tx.status != FinancialStatus.SETTLED && tx.status != FinancialStatus.CANCELLED
            }

            ReminderSourceType.STATEMENT -> {
                val stmt = statementDao.getById(reminder.sourceId) ?: return false
                stmt.status != StatementStatus.PAID
            }

            ReminderSourceType.ROUTINE_MORNING, ReminderSourceType.ROUTINE_NIGHT -> true
        }
    }

    suspend fun buildBriefingHistoryEntry(
        type: BriefingType,
        dateIso: String,
        reviewedAt: Long?,
        now: Long
    ): BriefingHistoryEntity {
        val today = DateTimeUtils.todayLocalDate()
        val tasks = taskDao.getAllOnce()
        val appts = appointmentDao.getAllOnce()
        val recurrences = taskRecurrenceDao.getAllOnce()
        val exceptions = recurrenceExceptionDao.getAllOnce()
        val txs = transactionDao.getAllOnce().map { FinanceRules.effectiveTransactionStatus(it) }

        val todayApptsCount = AgendaEngine.expand(
            window = DateRange(today, today),
            sources = AgendaSources(
                appointments = appts,
                taskRecurrences = recurrences,
                recurrenceExceptions = exceptions
            ),
            filters = AgendaFilters(kindFilter = AgendaOccurrenceKind.APPOINTMENT),
            today = today,
            nowEpoch = now
        ).size
        val todayTasksCount = tasks.count {
            !it.status.isTerminal && it.dueAt != null && DateTimeUtils.epochToLocalDate(it.dueAt) == today
        }
        val overdueTasksCount = tasks.count { AgendaEngine.isTaskOverdue(it, now, today) }
        val billsDueTodayCount = txs.count {
            AgendaEngine.isDirectAgendaBill(it) && DateTimeUtils.epochToLocalDate(it.dueAt!!) == today
        }
        val overdueBillsCount = txs.count {
            AgendaEngine.isDirectAgendaBill(it) && it.status == FinancialStatus.OVERDUE
        }

        val summary = if (type == BriefingType.MORNING) {
            "$todayApptsCount compromissos · $todayTasksCount tarefas hoje ($overdueTasksCount atrasadas) · $billsDueTodayCount contas vencendo ($overdueBillsCount em atraso)."
        } else {
            val completedTodayCount = tasks.count {
                it.status == TaskStatus.COMPLETED && it.completedAt != null &&
                    DateTimeUtils.epochToLocalDate(it.completedAt) == today
            }
            val pendingTodayCount = tasks.count {
                !it.status.isTerminal && it.dueAt != null && !DateTimeUtils.epochToLocalDate(it.dueAt).isAfter(today)
            }
            "Concluídas hoje: $completedTodayCount · Pendentes/atrasadas: $pendingTodayCount · Contas pendentes: ${billsDueTodayCount + overdueBillsCount}."
        }

        val existing = briefingHistoryDao.getByTypeAndDate(type, dateIso)
        return BriefingHistoryEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            briefingType = type,
            dateIso = dateIso,
            summaryText = summary,
            tasksCount = todayTasksCount,
            appointmentsCount = todayApptsCount,
            billsDueCount = billsDueTodayCount,
            overdueCount = overdueTasksCount + overdueBillsCount,
            reviewedAt = reviewedAt ?: existing?.reviewedAt,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
    }
}
