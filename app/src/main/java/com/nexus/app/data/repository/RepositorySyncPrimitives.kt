package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.domain.rules.ReminderSyncAction
import com.nexus.app.notifications.NexusNotificationChannels
import com.nexus.app.notifications.NexusNotificationScheduler
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

internal class RepositorySyncPrimitives(
    private val database: NexusDatabase,
    private val core: RepositoryCore
) {
    private val creditCardDao = database.creditCardDao()
    private val statementDao = database.creditCardStatementDao()
    private val transactionDao = database.transactionDao()
    private val eventDao = database.eventDao()
    private val taskDao = database.taskDao()
    private val subtaskDao = database.subtaskDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val reminderDao = database.reminderDao()
    private val notificationScheduler = core.notificationScheduler

    suspend fun ensureStatementForCardAndDate(
        cardId: String,
        referenceEpoch: Long,
        now: Long
    ): CreditCardStatementEntity? {
        val card = creditCardDao.getById(cardId) ?: return null
        val refDate = DateTimeUtils.epochToLocalDate(referenceEpoch)
        val statementMonth = if (refDate.dayOfMonth > card.closingDay) {
            YearMonth.from(refDate).plusMonths(1)
        } else {
            YearMonth.from(refDate)
        }
        val ymStr = statementMonth.toString()
        val existing = statementDao.getByCardAndMonth(cardId, ymStr)
        if (existing != null) return existing

        val closingDay = card.closingDay.coerceIn(1, statementMonth.lengthOfMonth())
        val dueDay = card.dueDay.coerceIn(1, statementMonth.lengthOfMonth())
        val closingDate = statementMonth.atDay(closingDay)
        val dueMonth = if (dueDay < closingDay) statementMonth.plusMonths(1) else statementMonth
        val dueDate = dueMonth.atDay(dueDay.coerceAtMost(dueMonth.lengthOfMonth()))

        val created = CreditCardStatementEntity(
            id = UUID.randomUUID().toString(),
            creditCardId = cardId,
            yearMonth = ymStr,
            closingAt = DateTimeUtils.localDateToEndOfDayEpoch(closingDate),
            dueAt = DateTimeUtils.localDateTimeToEpoch(dueDate, LocalTime.of(12, 0)),
            status = StatementStatus.OPEN,
            paidAt = null,
            paidAmountCents = 0L,
            createdAt = now,
            updatedAt = now
        )
        statementDao.upsert(created)
        return created
    }

    suspend fun syncEventTicketStatusFromTransactionsInternal(eventId: String, now: Long) {
        val ev = eventDao.getById(eventId) ?: return
        if (ev.ticketStatus == TicketStatus.FREE || ev.ticketStatus == TicketStatus.CANCELLED) return
        val ticketTxs = transactionDao.getTicketObligationsByEvent(eventId)
            .filter { it.status != FinancialStatus.CANCELLED }
        val nextTicketStatus = when {
            ticketTxs.isEmpty() -> TicketStatus.NOT_BOUGHT
            ticketTxs.all { it.status == FinancialStatus.SETTLED } -> TicketStatus.PAID
            ticketTxs.any { it.status == FinancialStatus.SETTLED } -> TicketStatus.PARTIALLY_PAID
            else -> TicketStatus.PENDING
        }
        if (ev.ticketStatus != nextTicketStatus) {
            eventDao.upsert(ev.copy(ticketStatus = nextTicketStatus, updatedAt = now))
        }
    }

    fun isChannelEnabled(settings: RoutineAssistantSettingsEntity, channelId: String): Boolean =
        when (channelId) {
            NexusNotificationChannels.CHANNEL_SCHEDULE -> settings.scheduleChannelEnabled
            NexusNotificationChannels.CHANNEL_FINANCE -> settings.financeChannelEnabled
            NexusNotificationChannels.CHANNEL_EVENTS -> settings.eventsChannelEnabled
            NexusNotificationChannels.CHANNEL_ROUTINE -> settings.routineChannelEnabled
            else -> true
        }

    suspend fun syncTaskReminder(task: TaskEntity, overrideMinutesBefore: Int?) {
        val existing = reminderDao.getBySourceAndCategory(
            ReminderSourceType.TASK,
            task.id,
            ReminderCategory.SCHEDULE
        )
        val now = DateTimeUtils.nowEpochMillis()
        if (task.status.isTerminal || task.dueAt == null) {
            if (existing != null && existing.status != ReminderStatus.CANCELLED) {
                notificationScheduler?.cancelAlarm(existing.id)
                notificationScheduler?.cancelDisplayedNotification(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val nextTitle = "Tarefa: ${task.title}"
        val nextMsg = if (task.hasDueTime) {
            "Prazo às ${DateTimeUtils.formatTime(task.dueAt)}"
        } else {
            "Vence em ${DateTimeUtils.formatDate(task.dueAt)}"
        }

        when (ReminderRules.resolveReminderSyncAction(existing, task.dueAt, overrideMinutesBefore)) {
            ReminderSyncAction.DISABLE -> {
                val settings = core.getOrCreateRoutineSettings(now)
                if (existing != null) {
                    notificationScheduler?.cancelAlarm(existing.id)
                    notificationScheduler?.cancelDisplayedNotification(existing.id)
                }
                reminderDao.upsert(
                    ReminderEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        sourceType = ReminderSourceType.TASK,
                        sourceId = task.id,
                        category = ReminderCategory.SCHEDULE,
                        title = nextTitle,
                        message = nextMsg,
                        triggerAt = task.dueAt,
                        originalDueAt = task.dueAt,
                        minutesBefore = ReminderRules.resolveDisabledMinutesBefore(
                            existing = existing,
                            fallbackDefaultMinutes = settings.defaultTaskReminderMinutes
                        ),
                        channelId = NexusNotificationChannels.CHANNEL_SCHEDULE,
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
                return
            }
            ReminderSyncAction.PRESERVE_UNTOUCHED -> {
                if (existing != null && !ReminderRules.isEffectivelyCancelled(existing) &&
                    (existing.title != nextTitle || existing.message != nextMsg)
                ) {
                    reminderDao.upsert(existing.copy(title = nextTitle, message = nextMsg, updatedAt = now))
                }
                return
            }
            ReminderSyncAction.RESCHEDULE -> Unit
        }

        val settings = core.getOrCreateRoutineSettings(now)
        val minutes = overrideMinutesBefore
            ?: existing?.takeIf { !ReminderRules.isEffectivelyCancelled(it) }?.minutesBefore
            ?: settings.defaultTaskReminderMinutes

        val rawTrigger = NexusNotificationScheduler.computeReminderTriggerEpoch(
            dueEpoch = task.dueAt,
            hasSpecificTime = task.hasDueTime,
            minutesBefore = minutes
        )
        val triggerAt = NexusNotificationScheduler.adjustForQuietHours(rawTrigger, settings)
        if (triggerAt <= now) {
            if (existing != null && existing.status == ReminderStatus.ACTIVE) {
                notificationScheduler?.cancelAlarm(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val entity = ReminderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            sourceType = ReminderSourceType.TASK,
            sourceId = task.id,
            category = ReminderCategory.SCHEDULE,
            title = nextTitle,
            message = nextMsg,
            triggerAt = triggerAt,
            originalDueAt = task.dueAt,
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

    suspend fun syncAppointmentReminder(appointment: AppointmentEntity, overrideMinutesBefore: Int?) {
        val existing = reminderDao.getBySourceAndCategory(
            ReminderSourceType.APPOINTMENT,
            appointment.id,
            ReminderCategory.SCHEDULE
        )
        val now = DateTimeUtils.nowEpochMillis()
        val nextTitle = appointment.title
        val nextMsg = buildString {
            append(if (appointment.isAllDay) "Dia inteiro" else "${DateTimeUtils.formatTime(appointment.startAt)} - ${DateTimeUtils.formatTime(appointment.endAt)}")
            if (appointment.location.isNotBlank()) append(" · ${appointment.location}")
        }

        when (ReminderRules.resolveReminderSyncAction(existing, appointment.startAt, overrideMinutesBefore)) {
            ReminderSyncAction.DISABLE -> {
                val settings = core.getOrCreateRoutineSettings(now)
                if (existing != null) {
                    notificationScheduler?.cancelAlarm(existing.id)
                    notificationScheduler?.cancelDisplayedNotification(existing.id)
                }
                reminderDao.upsert(
                    ReminderEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        sourceType = ReminderSourceType.APPOINTMENT,
                        sourceId = appointment.id,
                        category = ReminderCategory.SCHEDULE,
                        title = nextTitle,
                        message = nextMsg,
                        triggerAt = appointment.startAt,
                        originalDueAt = appointment.startAt,
                        minutesBefore = ReminderRules.resolveDisabledMinutesBefore(
                            existing = existing,
                            fallbackDefaultMinutes = settings.defaultAppointmentReminderMinutes
                        ),
                        channelId = NexusNotificationChannels.CHANNEL_SCHEDULE,
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
                return
            }
            ReminderSyncAction.PRESERVE_UNTOUCHED -> {
                if (existing != null && !ReminderRules.isEffectivelyCancelled(existing) &&
                    (existing.title != nextTitle || existing.message != nextMsg)
                ) {
                    reminderDao.upsert(existing.copy(title = nextTitle, message = nextMsg, updatedAt = now))
                }
                return
            }
            ReminderSyncAction.RESCHEDULE -> Unit
        }

        val settings = core.getOrCreateRoutineSettings(now)
        val minutes = overrideMinutesBefore
            ?: existing?.takeIf { !ReminderRules.isEffectivelyCancelled(it) }?.minutesBefore
            ?: settings.defaultAppointmentReminderMinutes

        val rawTrigger = NexusNotificationScheduler.computeReminderTriggerEpoch(
            dueEpoch = appointment.startAt,
            hasSpecificTime = !appointment.isAllDay,
            minutesBefore = minutes
        )
        val triggerAt = NexusNotificationScheduler.adjustForQuietHours(rawTrigger, settings)
        if (triggerAt <= now) {
            if (existing != null && existing.status == ReminderStatus.ACTIVE) {
                notificationScheduler?.cancelAlarm(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val entity = ReminderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            sourceType = ReminderSourceType.APPOINTMENT,
            sourceId = appointment.id,
            category = ReminderCategory.SCHEDULE,
            title = nextTitle,
            message = nextMsg,
            triggerAt = triggerAt,
            originalDueAt = appointment.startAt,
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

    suspend fun syncEventReminder(event: EventEntity, overrideMinutesBefore: Int?) {
        val existing = reminderDao.getBySourceAndCategory(
            ReminderSourceType.EVENT,
            event.id,
            ReminderCategory.SCHEDULE
        )
        val now = DateTimeUtils.nowEpochMillis()
        if (event.eventStatus == EventLifecycleStatus.CANCELLED || event.eventStatus == EventLifecycleStatus.ATTENDED) {
            if (existing != null && existing.status != ReminderStatus.CANCELLED) {
                notificationScheduler?.cancelAlarm(existing.id)
                notificationScheduler?.cancelDisplayedNotification(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val nextTitle = "Evento: ${event.name}"
        val nextMsg = buildString {
            append(DateTimeUtils.formatDateTime(event.startAt))
            if (event.locationName.isNotBlank()) append(" · ${event.locationName}")
        }

        when (ReminderRules.resolveReminderSyncAction(existing, event.startAt, overrideMinutesBefore)) {
            ReminderSyncAction.DISABLE -> {
                val settings = core.getOrCreateRoutineSettings(now)
                if (existing != null) {
                    notificationScheduler?.cancelAlarm(existing.id)
                    notificationScheduler?.cancelDisplayedNotification(existing.id)
                }
                reminderDao.upsert(
                    ReminderEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        sourceType = ReminderSourceType.EVENT,
                        sourceId = event.id,
                        category = ReminderCategory.SCHEDULE,
                        title = nextTitle,
                        message = nextMsg,
                        triggerAt = event.startAt,
                        originalDueAt = event.startAt,
                        minutesBefore = ReminderRules.resolveDisabledMinutesBefore(
                            existing = existing,
                            fallbackDefaultMinutes = settings.defaultEventReminderMinutes
                        ),
                        channelId = NexusNotificationChannels.CHANNEL_EVENTS,
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
                return
            }
            ReminderSyncAction.PRESERVE_UNTOUCHED -> {
                if (existing != null && !ReminderRules.isEffectivelyCancelled(existing) &&
                    (existing.title != nextTitle || existing.message != nextMsg)
                ) {
                    reminderDao.upsert(existing.copy(title = nextTitle, message = nextMsg, updatedAt = now))
                }
                return
            }
            ReminderSyncAction.RESCHEDULE -> Unit
        }

        val settings = core.getOrCreateRoutineSettings(now)
        val minutes = overrideMinutesBefore
            ?: existing?.takeIf { !ReminderRules.isEffectivelyCancelled(it) }?.minutesBefore
            ?: settings.defaultEventReminderMinutes

        val rawTrigger = NexusNotificationScheduler.computeReminderTriggerEpoch(
            dueEpoch = event.startAt,
            hasSpecificTime = !event.isAllDay,
            minutesBefore = minutes
        )
        val triggerAt = NexusNotificationScheduler.adjustForQuietHours(rawTrigger, settings)
        if (triggerAt <= now) {
            if (existing != null && existing.status == ReminderStatus.ACTIVE) {
                notificationScheduler?.cancelAlarm(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val entity = ReminderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            sourceType = ReminderSourceType.EVENT,
            sourceId = event.id,
            category = ReminderCategory.SCHEDULE,
            title = nextTitle,
            message = nextMsg,
            triggerAt = triggerAt,
            originalDueAt = event.startAt,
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

    suspend fun syncTransactionReminder(tx: TransactionEntity, overrideMinutesBefore: Int?) {
        val existing = reminderDao.getBySourceAndCategory(
            ReminderSourceType.TRANSACTION,
            tx.id,
            ReminderCategory.FINANCIAL
        )
        val now = DateTimeUtils.nowEpochMillis()
        if (tx.status == FinancialStatus.SETTLED || tx.status == FinancialStatus.CANCELLED || tx.dueAt == null) {
            if (existing != null && existing.status != ReminderStatus.CANCELLED) {
                notificationScheduler?.cancelAlarm(existing.id)
                notificationScheduler?.cancelDisplayedNotification(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val nextTitle = "${tx.type.label}: ${tx.description}"
        val nextMsg = "Vencimento em ${DateTimeUtils.formatDate(tx.dueAt)} · ${DateTimeUtils.formatBrl(tx.amountCents)}"

        when (ReminderRules.resolveReminderSyncAction(existing, tx.dueAt, overrideMinutesBefore)) {
            ReminderSyncAction.DISABLE -> {
                val settings = core.getOrCreateRoutineSettings(now)
                if (existing != null) {
                    notificationScheduler?.cancelAlarm(existing.id)
                    notificationScheduler?.cancelDisplayedNotification(existing.id)
                }
                reminderDao.upsert(
                    ReminderEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        sourceType = ReminderSourceType.TRANSACTION,
                        sourceId = tx.id,
                        category = ReminderCategory.FINANCIAL,
                        title = nextTitle,
                        message = nextMsg,
                        triggerAt = tx.dueAt,
                        originalDueAt = tx.dueAt,
                        minutesBefore = ReminderRules.resolveDisabledMinutesBefore(
                            existing = existing,
                            fallbackDefaultMinutes = settings.defaultFinanceReminderMinutes
                        ),
                        channelId = NexusNotificationChannels.CHANNEL_FINANCE,
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
                return
            }
            ReminderSyncAction.PRESERVE_UNTOUCHED -> {
                if (existing != null && !ReminderRules.isEffectivelyCancelled(existing) &&
                    (existing.title != nextTitle || existing.message != nextMsg)
                ) {
                    reminderDao.upsert(existing.copy(title = nextTitle, message = nextMsg, updatedAt = now))
                }
                return
            }
            ReminderSyncAction.RESCHEDULE -> Unit
        }

        val settings = core.getOrCreateRoutineSettings(now)
        val minutes = overrideMinutesBefore
            ?: existing?.takeIf { !ReminderRules.isEffectivelyCancelled(it) }?.minutesBefore
            ?: settings.defaultFinanceReminderMinutes

        val rawTrigger = NexusNotificationScheduler.computeReminderTriggerEpoch(
            dueEpoch = tx.dueAt,
            hasSpecificTime = false,
            minutesBefore = minutes
        )
        val triggerAt = NexusNotificationScheduler.adjustForQuietHours(rawTrigger, settings)
        if (triggerAt <= now) {
            if (existing != null && existing.status == ReminderStatus.ACTIVE) {
                notificationScheduler?.cancelAlarm(existing.id)
                reminderDao.upsert(
                    existing.copy(
                        status = ReminderStatus.CANCELLED,
                        isExactScheduled = false,
                        updatedAt = now
                    )
                )
            }
            return
        }

        val entity = ReminderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            sourceType = ReminderSourceType.TRANSACTION,
            sourceId = tx.id,
            category = ReminderCategory.FINANCIAL,
            title = nextTitle,
            message = nextMsg,
            triggerAt = triggerAt,
            originalDueAt = tx.dueAt,
            minutesBefore = minutes,
            channelId = NexusNotificationChannels.CHANNEL_FINANCE,
            status = ReminderStatus.ACTIVE,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val shouldSchedule = settings.notificationsEnabled && settings.financeChannelEnabled
        val exact = if (shouldSchedule) notificationScheduler?.scheduleAlarm(entity) ?: false else false
        reminderDao.upsert(entity.copy(isExactScheduled = exact))
    }

    suspend fun cancelFinancialRemindersForSource(sourceType: ReminderSourceType, sourceId: String) {
        val existing = reminderDao.getBySourceAndCategory(sourceType, sourceId, ReminderCategory.FINANCIAL)
            ?: return
        notificationScheduler?.cancelAlarm(existing.id)
        notificationScheduler?.cancelDisplayedNotification(existing.id)
        reminderDao.updateStatusForSourceCategory(
            sourceType = sourceType,
            sourceId = sourceId,
            category = ReminderCategory.FINANCIAL,
            newStatus = ReminderStatus.CANCELLED,
            updatedAt = DateTimeUtils.nowEpochMillis()
        )
    }

    suspend fun cancelAndDeleteRemindersForSource(sourceType: ReminderSourceType, sourceId: String) {
        val items = reminderDao.getBySource(sourceType, sourceId)
        items.forEach { reminder ->
            notificationScheduler?.cancelAlarm(reminder.id)
            notificationScheduler?.cancelDisplayedNotification(reminder.id)
            reminderDao.deleteById(reminder.id)
        }
    }

    suspend fun cancelAndDeleteVirtualRemindersForRecurrence(
        sourceType: ReminderSourceType,
        recurrenceId: String
    ) {
        val matching = reminderDao.getAllOnce().filter { reminder ->
            reminder.sourceType == sourceType &&
                RecurrenceEngine.parseVirtualOccurrenceId(reminder.sourceId)?.first == recurrenceId
        }
        matching.forEach { reminder ->
            notificationScheduler?.cancelAlarm(reminder.id)
            notificationScheduler?.cancelDisplayedNotification(reminder.id)
            reminderDao.deleteById(reminder.id)
        }
    }

    suspend fun materializeNextOccurrenceIfNeededInternal(
        completedOrSkippedTask: TaskEntity,
        now: Long,
        requireCompletedStatus: Boolean = true
    ): Pair<TaskEntity, Int?>? {
        if (requireCompletedStatus && completedOrSkippedTask.status != TaskStatus.COMPLETED) return null
        val recId = completedOrSkippedTask.recurrenceId ?: return null
        val recurrence = taskRecurrenceDao.getById(recId) ?: return null
        if (!recurrence.isActive || recurrence.domain != RecurrenceDomain.TASK) return null

        val exceptions = recurrenceExceptionDao.getByRecurrenceId(recId)
        val existingTasks = taskDao.getByRecurrenceId(recId)
        val anchorDate = RecurrenceEngine.parseLocalDateOrNull(completedOrSkippedTask.occurrenceDateIso)
            ?: completedOrSkippedTask.dueAt?.let { DateTimeUtils.epochToLocalDate(it) }
            ?: DateTimeUtils.todayLocalDate()

        val nextDate = RecurrenceEngine.nextOccurrenceDateAfter(
            recurrence = recurrence,
            afterDateInclusive = anchorDate,
            exceptions = exceptions,
            materializedTasks = existingTasks
        ) ?: return null

        val nextIso = nextDate.toString()
        if (taskDao.getByRecurrenceAndDate(recId, nextIso) != null) return null

        val overrideEx = exceptions.firstOrNull {
            it.occurrenceDateIso == nextIso && it.exceptionType == RecurrenceExceptionType.OVERRIDE
        }
        val nextDueAt = overrideEx?.overrideDueAt ?: RecurrenceEngine.computeDueEpoch(
            date = nextDate,
            hasDueTime = recurrence.hasDueTime,
            dueTimeMinutesOfDay = recurrence.dueTimeMinutesOfDay
        )
        val nextTitle = overrideEx?.overrideTitle?.takeIf { it.isNotBlank() } ?: recurrence.title
        val nextDescription = overrideEx?.overrideDescription ?: recurrence.description

        val nextTask = TaskEntity(
            id = UUID.randomUUID().toString(),
            title = nextTitle,
            description = nextDescription,
            projectId = recurrence.projectId,
            categoryId = recurrence.categoryId,
            eventId = recurrence.eventId,
            goalId = recurrence.goalId,
            priority = recurrence.priority,
            status = TaskStatus.NOT_STARTED,
            dueAt = nextDueAt,
            hasDueTime = recurrence.hasDueTime,
            notes = recurrence.notes,
            completedAt = null,
            recurrenceId = recId,
            occurrenceDateIso = nextIso,
            createdAt = now,
            updatedAt = now
        )

        val rowId = taskDao.insertIgnore(nextTask)
        if (rowId == -1L) return null

        val (_, templateTitles) = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(
            recurrence = recurrence,
            occurrenceDateIso = nextIso
        )
        if (templateTitles.isNotEmpty()) {
            val clonedSubs = templateTitles.mapIndexed { index, subTitle ->
                SubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = nextTask.id,
                    title = subTitle,
                    isCompleted = false,
                    sortOrder = index,
                    createdAt = now,
                    updatedAt = now
                )
            }
            subtaskDao.insertAll(clonedSubs)
        }
        if (overrideEx != null) {
            recurrenceExceptionDao.upsert(overrideEx.copy(taskId = nextTask.id, updatedAt = now))
        }
        return nextTask to recurrence.reminderMinutesBefore
    }
}
