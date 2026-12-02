package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal class RepositoryTasksDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives
) {
    private val taskDao = database.taskDao()
    private val subtaskDao = database.subtaskDao()
    private val transactionDao = database.transactionDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()

    suspend fun saveTask(
        id: String? = null,
        title: String,
        description: String = "",
        projectId: String? = null,
        categoryId: String? = null,
        eventId: String? = null,
        goalId: String? = null,
        priority: TaskPriority = TaskPriority.NORMAL,
        status: TaskStatus = TaskStatus.NOT_STARTED,
        dueAt: Long? = null,
        hasDueTime: Boolean = false,
        notes: String = "",
        subtaskDrafts: List<Triple<String?, String, Boolean>>? = null,
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<String> = core.safeDbCall("Tarefas") {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "O título da tarefa é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { taskDao.getById(it) }
        val taskId = existing?.id ?: UUID.randomUUID().toString()

        val resolvedCompletedAt = when {
            status == TaskStatus.COMPLETED -> existing?.completedAt ?: now
            else -> null
        }

        val effectiveHasDueTime = dueAt != null && hasDueTime
        val dueMinutesOfDay = if (effectiveHasDueTime && dueAt != null) {
            RecurrenceEngine.minutesOfDayFromTime(DateTimeUtils.epochToLocalTime(dueAt))
        } else {
            null
        }

        val existingRecurrence = existing?.recurrenceId?.let { taskRecurrenceDao.getById(it) }
        var finalRecurrenceId: String? = existing?.recurrenceId
        var finalOccurrenceDateIso: String? = existing?.occurrenceDateIso
        var finalDueAt: Long? = dueAt
        var finalHasDueTime: Boolean = effectiveHasDueTime
        var seriesTemplateToUpsert: TaskRecurrenceEntity? = null
        var exceptionToUpsert: RecurrenceExceptionEntity? = null
        var tasksToDeleteIds: List<String> = emptyList()
        var recurrenceToDeleteId: String? = null
        var unlinkRecurrenceId: String? = null
        var propagateSeriesTasks: List<TaskEntity> = emptyList()
        var recurrenceReminderMinutes: Int? = reminderMinutesBefore

        if (existing == null || existingRecurrence == null) {
            if (recurrenceDraft != null) {
                val newRecId = UUID.randomUUID().toString()
                val startDateIso = recurrenceDraft.startDateIso.ifBlank {
                    dueAt?.let { DateTimeUtils.epochToLocalDate(it).toString() }
                        ?: DateTimeUtils.todayLocalDate().toString()
                }
                val startDate = RecurrenceEngine.parseLocalDateOrNull(startDateIso)
                    ?: DateTimeUtils.todayLocalDate()
                val initialTemplateTitles = if (subtaskDrafts != null) {
                    subtaskDrafts.mapNotNull { (_, subTitle, _) -> subTitle.trim().takeIf(String::isNotBlank) }
                } else if (recurrenceDraft.templateSubtasks != null) {
                    recurrenceDraft.templateSubtasks.mapNotNull { it.trim().takeIf(String::isNotBlank) }
                } else if (existing != null) {
                    subtaskDao.getByTaskId(existing.id).sortedBy { it.sortOrder }.map { it.title }
                } else {
                    emptyList()
                }
                val (tmplSubJson, tmplVersion, tmplHistoryJson) = RecurrenceEngine.buildUpdatedChecklistTemplate(
                    existing = null,
                    newTitles = initialTemplateTitles,
                    effectiveFromDateIso = startDate.toString()
                )
                val newRec = TaskRecurrenceEntity(
                    id = newRecId,
                    title = cleanTitle,
                    description = description.trim(),
                    projectId = projectId,
                    categoryId = categoryId,
                    eventId = eventId,
                    goalId = goalId,
                    priority = priority,
                    notes = notes.trim(),
                    hasDueTime = effectiveHasDueTime,
                    dueTimeMinutesOfDay = dueMinutesOfDay,
                    reminderMinutesBefore = reminderMinutesBefore,
                    frequency = recurrenceDraft.frequency,
                    customIntervalDays = recurrenceDraft.customIntervalDays.coerceAtLeast(1),
                    weekdaysMask = recurrenceDraft.weekdaysMask,
                    startDateIso = startDate.toString(),
                    endDateIso = recurrenceDraft.endDateIso?.takeIf { it.isNotBlank() },
                    maxOccurrences = recurrenceDraft.maxOccurrences?.takeIf { it > 0 },
                    isActive = true,
                    domain = RecurrenceDomain.TASK,
                    templateSubtasksJson = tmplSubJson,
                    checklistTemplateVersion = tmplVersion,
                    templateHistoryJson = tmplHistoryJson,
                    createdAt = now,
                    updatedAt = now
                )
                val firstScheduledDate = RecurrenceEngine.generateScheduledDates(
                    recurrence = newRec,
                    upToDateInclusive = startDate.plusDays(45),
                    hardCap = 1
                ).firstOrNull() ?: startDate
                val userDueDate = dueAt?.let { DateTimeUtils.epochToLocalDate(it) }
                finalOccurrenceDateIso = firstScheduledDate.toString()
                finalDueAt = if (userDueDate == firstScheduledDate && dueAt != null) {
                    dueAt
                } else {
                    RecurrenceEngine.computeDueEpoch(firstScheduledDate, effectiveHasDueTime, dueMinutesOfDay)
                }
                finalHasDueTime = effectiveHasDueTime
                finalRecurrenceId = newRecId
                seriesTemplateToUpsert = newRec
                recurrenceReminderMinutes = newRec.reminderMinutesBefore
            } else {
                finalRecurrenceId = null
                finalOccurrenceDateIso = null
            }
        } else {
            recurrenceReminderMinutes = existingRecurrence.reminderMinutesBefore
            when (recurringEditScope) {
                RecurringEditScope.THIS_OCCURRENCE_ONLY -> {
                    val occIso = existing.occurrenceDateIso
                        ?: existing.dueAt?.let { DateTimeUtils.epochToLocalDate(it).toString() }
                    finalRecurrenceId = existing.recurrenceId
                    finalOccurrenceDateIso = occIso
                    if (occIso != null && (cleanTitle != existingRecurrence.title || dueAt != existing.dueAt || description.trim() != existingRecurrence.description)) {
                        val existingEx = recurrenceExceptionDao.getByRecurrenceAndDate(existingRecurrence.id, occIso)
                        exceptionToUpsert = RecurrenceExceptionEntity(
                            id = existingEx?.id ?: UUID.randomUUID().toString(),
                            recurrenceId = existingRecurrence.id,
                            occurrenceDateIso = occIso,
                            exceptionType = RecurrenceExceptionType.OVERRIDE,
                            overrideTitle = cleanTitle,
                            overrideDueAt = dueAt,
                            overrideDescription = description.trim(),
                            taskId = taskId,
                            createdAt = existingEx?.createdAt ?: now,
                            updatedAt = now
                        )
                    }
                }
                RecurringEditScope.ENTIRE_SERIES -> {
                    if (recurrenceDraft == null) {
                        val otherTasks = taskDao.getByRecurrenceId(existingRecurrence.id)
                            .filter { it.id != taskId && it.status != TaskStatus.COMPLETED }
                        tasksToDeleteIds = otherTasks.map { it.id }
                        unlinkRecurrenceId = existingRecurrence.id
                        recurrenceToDeleteId = existingRecurrence.id
                        finalRecurrenceId = null
                        finalOccurrenceDateIso = null
                    } else {
                        val resolvedReminderPref = reminderMinutesBefore ?: existingRecurrence.reminderMinutesBefore
                        val resolvedTemplateTitles = if (subtaskDrafts != null) {
                            subtaskDrafts.mapNotNull { (_, subTitle, _) -> subTitle.trim().takeIf(String::isNotBlank) }
                        } else if (recurrenceDraft.templateSubtasks != null) {
                            recurrenceDraft.templateSubtasks.mapNotNull { it.trim().takeIf(String::isNotBlank) }
                        } else {
                            RecurrenceEngine.deserializeChecklistTemplate(existingRecurrence.templateSubtasksJson)
                        }
                        val effectiveFromIso = existing.occurrenceDateIso
                            ?: dueAt?.let { DateTimeUtils.epochToLocalDate(it).toString() }
                            ?: DateTimeUtils.todayLocalDate().toString()
                        val (tmplSubJson, tmplVersion, tmplHistoryJson) = RecurrenceEngine.buildUpdatedChecklistTemplate(
                            existing = existingRecurrence,
                            newTitles = resolvedTemplateTitles,
                            effectiveFromDateIso = effectiveFromIso
                        )
                        val updatedRec = existingRecurrence.copy(
                            title = cleanTitle,
                            description = description.trim(),
                            projectId = projectId,
                            categoryId = categoryId,
                            eventId = eventId,
                            goalId = goalId,
                            priority = priority,
                            notes = notes.trim(),
                            hasDueTime = effectiveHasDueTime,
                            dueTimeMinutesOfDay = dueMinutesOfDay,
                            reminderMinutesBefore = resolvedReminderPref,
                            frequency = recurrenceDraft.frequency,
                            customIntervalDays = recurrenceDraft.customIntervalDays.coerceAtLeast(1),
                            weekdaysMask = recurrenceDraft.weekdaysMask,
                            startDateIso = recurrenceDraft.startDateIso.ifBlank { existingRecurrence.startDateIso },
                            endDateIso = recurrenceDraft.endDateIso?.takeIf { it.isNotBlank() },
                            maxOccurrences = recurrenceDraft.maxOccurrences?.takeIf { it > 0 },
                            templateSubtasksJson = tmplSubJson,
                            checklistTemplateVersion = tmplVersion,
                            templateHistoryJson = tmplHistoryJson,
                            updatedAt = now
                        )
                        seriesTemplateToUpsert = updatedRec
                        recurrenceReminderMinutes = resolvedReminderPref
                        finalRecurrenceId = updatedRec.id
                        finalOccurrenceDateIso = existing.occurrenceDateIso
                            ?: dueAt?.let { DateTimeUtils.epochToLocalDate(it).toString() }

                        propagateSeriesTasks = taskDao.getByRecurrenceId(existingRecurrence.id)
                            .filter { it.id != taskId && !it.status.isTerminal }
                            .map { linked ->
                                linked.copy(
                                    title = cleanTitle,
                                    description = description.trim(),
                                    projectId = projectId,
                                    categoryId = categoryId,
                                    eventId = eventId,
                                    goalId = goalId,
                                    priority = priority,
                                    notes = notes.trim(),
                                    updatedAt = now
                                )
                            }
                    }
                }
            }
        }

        val savedTask = TaskEntity(
            id = taskId,
            title = cleanTitle,
            description = description.trim(),
            projectId = projectId,
            categoryId = categoryId,
            eventId = eventId,
            goalId = goalId,
            priority = priority,
            status = status,
            dueAt = finalDueAt,
            hasDueTime = finalDueAt != null && finalHasDueTime,
            notes = notes.trim(),
            completedAt = resolvedCompletedAt,
            recurrenceId = finalRecurrenceId,
            occurrenceDateIso = finalOccurrenceDateIso,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        tasksToDeleteIds.forEach { delId ->
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TASK, delId)
        }

        var materializedNext: Pair<TaskEntity, Int?>? = null
        database.withTransaction {
            if (unlinkRecurrenceId != null) {
                tasksToDeleteIds.forEach { delId ->
                    transactionDao.unlinkTask(delId, now)
                    taskDao.deleteById(delId)
                }
                recurrenceExceptionDao.deleteByRecurrenceId(unlinkRecurrenceId)
                taskDao.unlinkRecurrence(unlinkRecurrenceId, now)
                recurrenceToDeleteId?.let { taskRecurrenceDao.deleteById(it) }
            }
            seriesTemplateToUpsert?.let { taskRecurrenceDao.upsert(it) }
            taskDao.upsert(savedTask)
            propagateSeriesTasks.forEach { taskDao.update(it) }
            exceptionToUpsert?.let { recurrenceExceptionDao.upsert(it) }

            if (subtaskDrafts != null) {
                val existingSubtasks = subtaskDao.getByTaskId(taskId).associateBy { it.id }
                val newEntities = subtaskDrafts.mapIndexedNotNull { index, (subId, subTitle, isDone) ->
                    val cleanSub = subTitle.trim()
                    if (cleanSub.isEmpty()) return@mapIndexedNotNull null
                    val old = subId?.let { existingSubtasks[it] }
                    SubtaskEntity(
                        id = old?.id ?: UUID.randomUUID().toString(),
                        taskId = taskId,
                        title = cleanSub,
                        isCompleted = isDone,
                        sortOrder = index,
                        createdAt = old?.createdAt ?: now,
                        updatedAt = now
                    )
                }
                subtaskDao.deleteByTaskId(taskId)
                if (newEntities.isNotEmpty()) {
                    subtaskDao.insertAll(newEntities)
                }
            }

            if (savedTask.status == TaskStatus.COMPLETED && existing?.status != TaskStatus.COMPLETED) {
                materializedNext = syncPrimitives.materializeNextOccurrenceIfNeededInternal(savedTask, now)
            }
        }
        syncPrimitives.syncTaskReminder(savedTask, reminderMinutesBefore)
        materializedNext?.let { (nextTask, recRemMins) ->
            syncPrimitives.syncTaskReminder(nextTask, overrideMinutesBefore = recRemMins)
        }
        core.notifyWidgetsChanged()
        taskId
    }

    suspend fun toggleTaskCompletion(taskId: String): Result<TaskStatus> =
        core.safeDbCall("Tarefas") {
            val existing = taskDao.getById(taskId)
                ?: throw IllegalStateException("Tarefa não encontrada.")
            val now = DateTimeUtils.nowEpochMillis()
            val nextStatus = if (existing.status == TaskStatus.COMPLETED) {
                TaskStatus.IN_PROGRESS
            } else {
                TaskStatus.COMPLETED
            }
            val nextCompletedAt = if (nextStatus == TaskStatus.COMPLETED) now else null
            val updated = existing.copy(
                status = nextStatus,
                completedAt = nextCompletedAt,
                updatedAt = now
            )
            var materializedNext: Pair<TaskEntity, Int?>? = null
            database.withTransaction {
                taskDao.update(updated)
                if (nextStatus == TaskStatus.COMPLETED) {
                    materializedNext = syncPrimitives.materializeNextOccurrenceIfNeededInternal(updated, now)
                }
            }
            syncPrimitives.syncTaskReminder(updated, overrideMinutesBefore = null)
            materializedNext?.let { (nextTask, recRemMins) ->
                syncPrimitives.syncTaskReminder(nextTask, overrideMinutesBefore = recRemMins)
            }
            core.notifyWidgetsChanged()
            nextStatus
        }

    suspend fun updateTaskStatus(taskId: String, status: TaskStatus): Result<Unit> =
        core.safeDbCall("Tarefas") {
            val existing = taskDao.getById(taskId)
                ?: throw IllegalStateException("Tarefa não encontrada.")
            val now = DateTimeUtils.nowEpochMillis()
            val completedAt = if (status == TaskStatus.COMPLETED) existing.completedAt ?: now else null
            val updated = existing.copy(
                status = status,
                completedAt = completedAt,
                updatedAt = now
            )
            var materializedNext: Pair<TaskEntity, Int?>? = null
            database.withTransaction {
                taskDao.update(updated)
                if (status == TaskStatus.COMPLETED && existing.status != TaskStatus.COMPLETED) {
                    materializedNext = syncPrimitives.materializeNextOccurrenceIfNeededInternal(updated, now)
                }
            }
            syncPrimitives.syncTaskReminder(updated, overrideMinutesBefore = null)
            materializedNext?.let { (nextTask, recRemMins) ->
                syncPrimitives.syncTaskReminder(nextTask, overrideMinutesBefore = recRemMins)
            }
            core.notifyWidgetsChanged()
        }

    suspend fun toggleSubtask(subtask: SubtaskEntity): Result<Unit> =
        core.safeDbCall("Subtarefas") {
            subtaskDao.upsert(
                subtask.copy(
                    isCompleted = !subtask.isCompleted,
                    updatedAt = DateTimeUtils.nowEpochMillis()
                )
            )
        }

    suspend fun countTransactionsForTask(taskId: String): Int = withContext(Dispatchers.IO) {
        transactionDao.countByTask(taskId)
    }

    suspend fun deleteTask(
        taskId: String,
        scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<Unit> =
        core.safeDbCall("Tarefas") {
            val now = DateTimeUtils.nowEpochMillis()
            val existing = taskDao.getById(taskId)
            val recId = existing?.recurrenceId

            if (existing != null && recId != null) {
                if (scope == RecurringEditScope.ENTIRE_SERIES) {
                    val seriesTasks = taskDao.getByRecurrenceId(recId)
                    val nonCompletedIds = seriesTasks
                        .filter { it.status != TaskStatus.COMPLETED || it.id == taskId }
                        .map { it.id }
                    nonCompletedIds.forEach { idToCancel ->
                        syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TASK, idToCancel)
                    }
                    database.withTransaction {
                        nonCompletedIds.forEach { idToDelete ->
                            transactionDao.unlinkTask(idToDelete, now)
                        }
                        taskDao.deleteNonCompletedByRecurrence(recId)
                        if (existing.status == TaskStatus.COMPLETED) {
                            taskDao.deleteById(taskId)
                        }
                        recurrenceExceptionDao.deleteByRecurrenceId(recId)
                        taskDao.unlinkRecurrence(recId, now)
                        taskRecurrenceDao.deleteById(recId)
                    }
                } else {
                    syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TASK, taskId)
                    var materializedNext: Pair<TaskEntity, Int?>? = null
                    database.withTransaction {
                        val occIso = existing.occurrenceDateIso
                            ?: existing.dueAt?.let { DateTimeUtils.epochToLocalDate(it).toString() }
                        if (occIso != null) {
                            val existingEx = recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                            recurrenceExceptionDao.upsert(
                                RecurrenceExceptionEntity(
                                    id = existingEx?.id ?: UUID.randomUUID().toString(),
                                    recurrenceId = recId,
                                    occurrenceDateIso = occIso,
                                    exceptionType = RecurrenceExceptionType.SKIP,
                                    overrideTitle = null,
                                    overrideDueAt = null,
                                    taskId = null,
                                    createdAt = existingEx?.createdAt ?: now,
                                    updatedAt = now
                                )
                            )
                        }
                        transactionDao.unlinkTask(taskId, now)
                        taskDao.deleteById(taskId)
                        if (!existing.status.isTerminal) {
                            val otherActive = taskDao.getByRecurrenceId(recId).any { !it.status.isTerminal }
                            if (!otherActive) {
                                materializedNext = syncPrimitives.materializeNextOccurrenceIfNeededInternal(
                                    completedOrSkippedTask = existing,
                                    now = now,
                                    requireCompletedStatus = false
                                )
                            }
                        }
                    }
                    materializedNext?.let { (nextTask, recRemMins) ->
                        syncPrimitives.syncTaskReminder(nextTask, overrideMinutesBefore = recRemMins)
                    }
                }
            } else {
                syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TASK, taskId)
                database.withTransaction {
                    transactionDao.unlinkTask(taskId, now)
                    taskDao.deleteById(taskId)
                }
            }
            core.notifyWidgetsChanged()
        }

    suspend fun openOrMaterializeRecurringOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String
    ): Result<String> = core.safeDbCall("Tarefas Recorrentes") {
        val existing = taskDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso)
        if (existing != null) return@safeDbCall existing.id

        val recurrence = taskRecurrenceDao.getById(recurrenceId)
            ?: throw IllegalStateException("Série recorrente não encontrada.")
        val occDate = RecurrenceEngine.parseLocalDateOrNull(occurrenceDateIso)
            ?: throw IllegalArgumentException("Data de ocorrência inválida: $occurrenceDateIso")
        val now = DateTimeUtils.nowEpochMillis()
        val exception = recurrenceExceptionDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso)
        val effectiveTitle = exception
            ?.takeIf { it.exceptionType == RecurrenceExceptionType.OVERRIDE && !it.overrideTitle.isNullOrBlank() }
            ?.overrideTitle
            ?: recurrence.title
        val effectiveDescription = exception
            ?.takeIf { it.exceptionType == RecurrenceExceptionType.OVERRIDE && it.overrideDescription != null }
            ?.overrideDescription
            ?: recurrence.description
        val effectiveDueAt = exception
            ?.takeIf { it.exceptionType == RecurrenceExceptionType.OVERRIDE && it.overrideDueAt != null }
            ?.overrideDueAt
            ?: RecurrenceEngine.computeDueEpoch(
                date = occDate,
                hasDueTime = recurrence.hasDueTime,
                dueTimeMinutesOfDay = recurrence.dueTimeMinutesOfDay
            )
        val candidate = TaskEntity(
            id = UUID.randomUUID().toString(),
            title = effectiveTitle,
            description = effectiveDescription,
            projectId = recurrence.projectId,
            categoryId = recurrence.categoryId,
            eventId = recurrence.eventId,
            goalId = recurrence.goalId,
            priority = recurrence.priority,
            status = TaskStatus.NOT_STARTED,
            dueAt = effectiveDueAt,
            hasDueTime = recurrence.hasDueTime,
            notes = recurrence.notes,
            completedAt = null,
            recurrenceId = recurrence.id,
            occurrenceDateIso = occurrenceDateIso,
            createdAt = now,
            updatedAt = now
        )
        val (_, templateTitles) = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(
            recurrence = recurrence,
            occurrenceDateIso = occurrenceDateIso
        )
        val rowId = database.withTransaction {
            val insertedId = taskDao.insertIgnore(candidate)
            if (insertedId != -1L) {
                if (templateTitles.isNotEmpty()) {
                    val clonedSubs = templateTitles.mapIndexed { index, subTitle ->
                        SubtaskEntity(
                            id = UUID.randomUUID().toString(),
                            taskId = candidate.id,
                            title = subTitle,
                            isCompleted = false,
                            sortOrder = index,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                    subtaskDao.insertAll(clonedSubs)
                }
                if (exception != null) {
                    recurrenceExceptionDao.upsert(exception.copy(taskId = candidate.id, updatedAt = now))
                }
            }
            insertedId
        }
        val persisted = if (rowId != -1L) {
            candidate
        } else {
            taskDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso) ?: candidate
        }
        if (rowId != -1L) {
            syncPrimitives.syncTaskReminder(persisted, overrideMinutesBefore = recurrence.reminderMinutesBefore)
            core.notifyWidgetsChanged()
        }
        persisted.id
    }
}
