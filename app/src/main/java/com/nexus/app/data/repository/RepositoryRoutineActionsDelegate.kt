package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.notifications.NexusNotificationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.util.UUID

internal class RepositoryRoutineActionsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives,
    private val reminderCoordinator: RepositoryReminderCoordinator,
    private val generateAllUpcomingRecurringOccurrences: suspend () -> Result<Unit>
) {
    private val settingsDao = database.settingsDao()
    private val taskDao = database.taskDao()
    private val appointmentDao = database.appointmentDao()
    private val transactionDao = database.transactionDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val reminderDao = database.reminderDao()
    private val routineSettingsDao = database.routineAssistantSettingsDao()
    private val briefingHistoryDao = database.briefingHistoryDao()
    private val notificationScheduler = core.notificationScheduler

    suspend fun saveRoutineSettings(settings: RoutineAssistantSettingsEntity): Result<Unit> =
        core.safeDbCall("Assistente de Rotina") {
            val now = DateTimeUtils.nowEpochMillis()
            val normalized = settings.copy(
                id = RoutineAssistantSettingsEntity.SINGLETON_ID,
                morningBriefingHour = settings.morningBriefingHour.coerceIn(0, 23),
                morningBriefingMinute = settings.morningBriefingMinute.coerceIn(0, 59),
                nightReviewHour = settings.nightReviewHour.coerceIn(0, 23),
                nightReviewMinute = settings.nightReviewMinute.coerceIn(0, 59),
                quietHoursStartHour = settings.quietHoursStartHour.coerceIn(0, 23),
                quietHoursStartMinute = settings.quietHoursStartMinute.coerceIn(0, 59),
                quietHoursEndHour = settings.quietHoursEndHour.coerceIn(0, 23),
                quietHoursEndMinute = settings.quietHoursEndMinute.coerceIn(0, 59),
                updatedAt = now
            )
            routineSettingsDao.upsert(normalized)
            reminderCoordinator.rescheduleAllRemindersInternal()
        }

    suspend fun postponeTaskToTomorrow(taskId: String): Result<Unit> =
        core.safeDbCall("Assistente de Rotina") {
            val task = taskDao.getById(taskId)
                ?: throw IllegalStateException("Tarefa não encontrada.")
            val tomorrow = DateTimeUtils.todayLocalDate().plusDays(1)
            val newDue = if (task.hasDueTime && task.dueAt != null) {
                val time = DateTimeUtils.epochToLocalTime(task.dueAt)
                DateTimeUtils.localDateTimeToEpoch(tomorrow, time)
            } else {
                DateTimeUtils.localDateTimeToEpoch(tomorrow, LocalTime.of(12, 0))
            }
            val now = DateTimeUtils.nowEpochMillis()
            val occIso = task.occurrenceDateIso
                ?: if (task.recurrenceId != null) task.dueAt?.let { DateTimeUtils.epochToLocalDate(it).toString() } else null
            val updated = task.copy(
                dueAt = newDue,
                occurrenceDateIso = occIso,
                updatedAt = now
            )
            database.withTransaction {
                taskDao.update(updated)
                val recId = task.recurrenceId
                if (recId != null && occIso != null) {
                    val existingEx = recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                    recurrenceExceptionDao.upsert(
                        RecurrenceExceptionEntity(
                            id = existingEx?.id ?: UUID.randomUUID().toString(),
                            recurrenceId = recId,
                            occurrenceDateIso = occIso,
                            exceptionType = RecurrenceExceptionType.OVERRIDE,
                            overrideTitle = task.title,
                            overrideDueAt = newDue,
                            taskId = task.id,
                            createdAt = existingEx?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                }
            }
            syncPrimitives.syncTaskReminder(updated, overrideMinutesBefore = null)
            core.recordAudit(
                "RoutineAssistant",
                taskId,
                "Tarefa adiada para amanhã",
                "${task.title} -> ${DateTimeUtils.formatDate(tomorrow)}"
            )
            core.notifyWidgetsChanged()
        }

    suspend fun postponeTransactionToTomorrow(transactionId: String): Result<Unit> =
        core.safeDbCall("Assistente de Rotina") {
            val tx = transactionDao.getById(transactionId)
                ?: throw IllegalStateException("Lançamento não encontrado.")
            val tomorrow = DateTimeUtils.todayLocalDate().plusDays(1)
            val newDue = DateTimeUtils.localDateTimeToEpoch(tomorrow, LocalTime.of(12, 0))
            val now = DateTimeUtils.nowEpochMillis()
            val updated = tx.copy(
                dueAt = newDue,
                status = if (tx.status == FinancialStatus.OVERDUE) FinancialStatus.PENDING else tx.status,
                updatedAt = now
            )
            transactionDao.upsert(updated)
            syncPrimitives.syncTransactionReminder(updated, overrideMinutesBefore = null)
            core.recordAudit(
                "RoutineAssistant",
                transactionId,
                "Lançamento adiado para amanhã",
                "${tx.description} -> ${DateTimeUtils.formatDate(tomorrow)}"
            )
            core.notifyWidgetsChanged()
        }

    suspend fun markBriefingReviewed(type: BriefingType): Result<Unit> =
        core.safeDbCall("Assistente de Rotina") {
            val todayIso = DateTimeUtils.todayLocalDate().toString()
            val now = DateTimeUtils.nowEpochMillis()
            val existing = briefingHistoryDao.getByTypeAndDate(type, todayIso)
            val entry = if (existing != null) {
                existing.copy(reviewedAt = now, updatedAt = now)
            } else {
                reminderCoordinator.buildBriefingHistoryEntry(type, todayIso, reviewedAt = now, now = now)
            }
            briefingHistoryDao.upsert(entry)
        }

    suspend fun snoozeReminder(reminderId: String, minutes: Int = 15): Result<Unit> =
        core.safeDbCall("Notificações") {
            val reminder = reminderDao.getById(reminderId) ?: return@safeDbCall
            if (ReminderRules.isEffectivelyCancelled(reminder)) {
                notificationScheduler?.cancelAlarm(reminderId)
                notificationScheduler?.cancelDisplayedNotification(reminderId)
                return@safeDbCall
            }
            val now = DateTimeUtils.nowEpochMillis()
            val nextTrigger = now + (minutes.coerceAtLeast(1).toLong() * 60_000L)
            val updated = reminder.copy(
                triggerAt = nextTrigger,
                snoozedUntil = nextTrigger,
                status = ReminderStatus.ACTIVE,
                updatedAt = now
            )
            val exact = notificationScheduler?.scheduleAlarm(updated) ?: false
            reminderDao.upsert(updated.copy(isExactScheduled = exact))
            notificationScheduler?.cancelDisplayedNotification(reminderId)
        }

    suspend fun dismissReminder(reminderId: String): Result<Unit> =
        core.safeDbCall("Notificações") {
            val reminder = reminderDao.getById(reminderId) ?: return@safeDbCall
            notificationScheduler?.cancelAlarm(reminderId)
            notificationScheduler?.cancelDisplayedNotification(reminderId)
            reminderDao.upsert(
                reminder.copy(
                    status = ReminderStatus.DISMISSED,
                    updatedAt = DateTimeUtils.nowEpochMillis()
                )
            )
        }

    suspend fun cancelReminder(reminderId: String): Result<Unit> =
        core.safeDbCall("Notificações") {
            val reminder = reminderDao.getById(reminderId) ?: return@safeDbCall
            notificationScheduler?.cancelAlarm(reminderId)
            notificationScheduler?.cancelDisplayedNotification(reminderId)
            reminderDao.upsert(
                reminder.copy(
                    status = ReminderStatus.CANCELLED,
                    isExactScheduled = false,
                    updatedAt = DateTimeUtils.nowEpochMillis()
                )
            )
        }

    suspend fun completeTaskFromNotification(taskId: String) {
        val task = taskDao.getById(taskId) ?: return
        if (task.status == TaskStatus.COMPLETED) return
        val now = DateTimeUtils.nowEpochMillis()
        val updated = task.copy(
            status = TaskStatus.COMPLETED,
            completedAt = now,
            updatedAt = now
        )
        var materializedNext: Pair<TaskEntity, Int?>? = null
        database.withTransaction {
            taskDao.update(updated)
            materializedNext = syncPrimitives.materializeNextOccurrenceIfNeededInternal(updated, now)
        }
        syncPrimitives.syncTaskReminder(updated, overrideMinutesBefore = null)
        materializedNext?.let { (nextTask, recRemMins) ->
            syncPrimitives.syncTaskReminder(nextTask, overrideMinutesBefore = recRemMins)
        }
        core.notifyWidgetsChanged()
    }

    suspend fun settleTransactionFromNotification(transactionId: String) {
        val tx = transactionDao.getById(transactionId) ?: return
        if (tx.status == FinancialStatus.SETTLED) return
        val now = DateTimeUtils.nowEpochMillis()
        val updated = tx.copy(
            status = FinancialStatus.SETTLED,
            settledAt = now,
            updatedAt = now
        )
        database.withTransaction {
            transactionDao.upsert(updated)
            if (tx.isTicketObligation && tx.eventId != null) {
                syncPrimitives.syncEventTicketStatusFromTransactionsInternal(tx.eventId, now)
            }
        }
        syncPrimitives.syncTransactionReminder(updated, overrideMinutesBefore = null)
        core.notifyWidgetsChanged()
    }

    suspend fun handleAlarmFired(reminderId: String) {
        withContext(Dispatchers.IO) {
            val reminder = reminderDao.getById(reminderId) ?: return@withContext
            if (!ReminderRules.isSchedulableOrFirable(reminder)) {
                notificationScheduler?.cancelAlarm(reminder.id)
                notificationScheduler?.cancelDisplayedNotification(reminder.id)
                if (reminder.minutesBefore < 0 && reminder.status != ReminderStatus.CANCELLED) {
                    reminderDao.upsert(
                        reminder.copy(
                            status = ReminderStatus.CANCELLED,
                            isExactScheduled = false,
                            updatedAt = DateTimeUtils.nowEpochMillis()
                        )
                    )
                }
                return@withContext
            }
            val now = DateTimeUtils.nowEpochMillis()
            val settings = core.getOrCreateRoutineSettings(now)
            if (!settings.notificationsEnabled || !syncPrimitives.isChannelEnabled(settings, reminder.channelId)) {
                return@withContext
            }

            val stillValid = reminderCoordinator.isSourceStillEligibleForNotification(reminder)
            if (!stillValid) {
                reminderDao.upsert(
                    reminder.copy(status = ReminderStatus.CANCELLED, updatedAt = now)
                )
                return@withContext
            }

            val userName = settingsDao.getSettings()?.userName?.ifBlank { "Enzo" } ?: "Enzo"
            var resolvedReminder = reminder

            if (reminder.sourceType == ReminderSourceType.ROUTINE_MORNING) {
                val entry = reminderCoordinator.buildBriefingHistoryEntry(
                    BriefingType.MORNING,
                    DateTimeUtils.todayLocalDate().toString(),
                    null,
                    now
                )
                briefingHistoryDao.upsert(entry)
                resolvedReminder = reminder.copy(message = entry.summaryText)
                val nextTrigger = NexusNotificationScheduler.computeNextDailyRoutineEpoch(
                    settings.morningBriefingHour,
                    settings.morningBriefingMinute,
                    now + 60_000L
                )
                val nextEntity = resolvedReminder.copy(
                    triggerAt = nextTrigger,
                    status = ReminderStatus.ACTIVE,
                    firedAt = now,
                    updatedAt = now
                )
                val exact = notificationScheduler?.scheduleAlarm(nextEntity) ?: false
                reminderDao.upsert(nextEntity.copy(isExactScheduled = exact))
            } else if (reminder.sourceType == ReminderSourceType.ROUTINE_NIGHT) {
                val entry = reminderCoordinator.buildBriefingHistoryEntry(
                    BriefingType.NIGHT_REVIEW,
                    DateTimeUtils.todayLocalDate().toString(),
                    null,
                    now
                )
                briefingHistoryDao.upsert(entry)
                resolvedReminder = reminder.copy(message = entry.summaryText)
                val nextTrigger = NexusNotificationScheduler.computeNextDailyRoutineEpoch(
                    settings.nightReviewHour,
                    settings.nightReviewMinute,
                    now + 60_000L
                )
                val nextEntity = resolvedReminder.copy(
                    triggerAt = nextTrigger,
                    status = ReminderStatus.ACTIVE,
                    firedAt = now,
                    updatedAt = now
                )
                val exact = notificationScheduler?.scheduleAlarm(nextEntity) ?: false
                reminderDao.upsert(nextEntity.copy(isExactScheduled = exact))
            } else {
                reminderDao.upsert(
                    reminder.copy(
                        status = ReminderStatus.FIRED,
                        firedAt = now,
                        updatedAt = now
                    )
                )
            }

            notificationScheduler?.showReminderNotification(resolvedReminder, userName)
        }
    }

    suspend fun rescheduleAllReminders(): Result<Unit> = core.safeDbCall("Notificações") {
        reminderCoordinator.rescheduleAllRemindersInternal()
    }

    suspend fun sendTestNotification(): Result<Boolean> = core.safeDbCall("Notificações") {
        val today = DateTimeUtils.todayLocalDate()
        val now = DateTimeUtils.nowEpochMillis()
        val tasksPending = taskDao.getAllOnce().count { !it.status.isTerminal }
        val apptsToday = AgendaEngine.expand(
            window = DateRange(today, today),
            sources = AgendaSources(
                appointments = appointmentDao.getAllOnce(),
                taskRecurrences = taskRecurrenceDao.getAllOnce(),
                recurrenceExceptions = recurrenceExceptionDao.getAllOnce()
            ),
            filters = AgendaFilters(kindFilter = AgendaOccurrenceKind.APPOINTMENT),
            today = today,
            nowEpoch = now
        ).size
        val summary = "Canal local ativo · $tasksPending tarefas pendentes · $apptsToday compromissos hoje."
        notificationScheduler?.showTestNotification(summary) ?: false
    }

    suspend fun syncPeriodicOfflineSafety() {
        withContext(Dispatchers.IO) {
            generateAllUpcomingRecurringOccurrences()
            reminderCoordinator.syncRecurringScheduleRemindersInternal()
            val now = DateTimeUtils.nowEpochMillis()
            val settings = core.getOrCreateRoutineSettings(now)
            if (!settings.notificationsEnabled) return@withContext

            val activeReminders = reminderDao.getByStatus(ReminderStatus.ACTIVE)
            activeReminders.forEach { reminder ->
                if (ReminderRules.isEffectivelyCancelled(reminder)) {
                    notificationScheduler?.cancelAlarm(reminder.id)
                    notificationScheduler?.cancelDisplayedNotification(reminder.id)
                    reminderDao.upsert(
                        reminder.copy(
                            status = ReminderStatus.CANCELLED,
                            isExactScheduled = false,
                            updatedAt = now
                        )
                    )
                } else if (reminder.triggerAt in (now - 1_800_000L)..now && reminder.firedAt == null) {
                    handleAlarmFired(reminder.id)
                } else if (reminder.triggerAt > now && syncPrimitives.isChannelEnabled(settings, reminder.channelId)) {
                    val exact = notificationScheduler?.scheduleAlarm(reminder) ?: false
                    if (exact != reminder.isExactScheduled) {
                        reminderDao.upsert(reminder.copy(isExactScheduled = exact, updatedAt = now))
                    }
                }
            }
            core.notifyWidgetsChanged()
        }
    }
}
