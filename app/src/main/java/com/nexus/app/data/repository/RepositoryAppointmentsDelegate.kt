package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal class RepositoryAppointmentsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives,
    private val reminderCoordinator: RepositoryReminderCoordinator
) {
    private val appointmentDao = database.appointmentDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val scheduleChecklistItemDao = database.scheduleChecklistItemDao()
    private val reminderDao = database.reminderDao()

    suspend fun saveAppointment(
        id: String? = null,
        title: String,
        description: String = "",
        categoryId: String? = null,
        eventId: String? = null,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean = false,
        location: String = "",
        link: String = "",
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null
    ): Result<String> = core.safeDbCall("Agenda") {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "O título do compromisso é obrigatório." }
        val cleanDescription = description.trim()
        val cleanLocation = location.trim()
        val cleanLink = link.trim()
        val normalizedEnd = if (endAt >= startAt) endAt else startAt + 3_600_000L
        val durationMillis = (normalizedEnd - startAt).coerceAtLeast(60_000L)
        val dueMinutesOfDay = if (isAllDay) {
            null
        } else {
            RecurrenceEngine.minutesOfDayFromTime(DateTimeUtils.epochToLocalTime(startAt))
        }
        val now = DateTimeUtils.nowEpochMillis()

        val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(id)
        val existing = when {
            virtualPair != null -> appointmentDao.getByRecurrenceAndDate(virtualPair.first, virtualPair.second)
            id != null -> appointmentDao.getById(id)
            else -> null
        }
        val appointmentId = existing?.id ?: UUID.randomUUID().toString()
        val existingRecurrenceId = existing?.recurrenceId ?: virtualPair?.first
        val existingOccurrenceIso = existing?.occurrenceDateIso ?: virtualPair?.second
        val existingRecurrence = existingRecurrenceId?.let { taskRecurrenceDao.getById(it) }

        var finalRecurrenceId: String? = existingRecurrenceId
        var finalOccurrenceDateIso: String? = existingOccurrenceIso
        var finalStartAt: Long = startAt
        var finalEndAt: Long = normalizedEnd
        var seriesTemplateToUpsert: TaskRecurrenceEntity? = null
        var exceptionToUpsert: RecurrenceExceptionEntity? = null
        var exceptionToDeleteKey: Pair<String, String>? = null
        var apptsToDeleteIds: List<String> = emptyList()
        var recurrenceToDeleteId: String? = null
        var unlinkRecurrenceId: String? = null
        var propagateSeriesAppointments: List<AppointmentEntity> = emptyList()
        var recurrenceReminderMinutes: Int? = reminderMinutesBefore

        if (existingRecurrence == null) {
            if (recurrenceDraft != null) {
                val newRecId = UUID.randomUUID().toString()
                val startDateIso = recurrenceDraft.startDateIso.ifBlank {
                    DateTimeUtils.toLocalDate(startAt).toString()
                }
                val startDate = RecurrenceEngine.parseLocalDateOrNull(startDateIso)
                    ?: DateTimeUtils.toLocalDate(startAt)
                val initialTemplateTitles = if (checklistDrafts != null) {
                    checklistDrafts.mapNotNull { (_, itemTitle, _) -> itemTitle.trim().takeIf(String::isNotBlank) }
                } else if (recurrenceDraft.templateSubtasks != null) {
                    recurrenceDraft.templateSubtasks.mapNotNull { it.trim().takeIf(String::isNotBlank) }
                } else if (existing != null) {
                    scheduleChecklistItemDao.getByAppointmentId(existing.id).sortedBy { it.sortOrder }.map { it.title }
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
                    description = cleanDescription,
                    categoryId = categoryId,
                    eventId = eventId,
                    priority = TaskPriority.NORMAL,
                    notes = "",
                    hasDueTime = !isAllDay,
                    dueTimeMinutesOfDay = dueMinutesOfDay,
                    reminderMinutesBefore = reminderMinutesBefore,
                    frequency = recurrenceDraft.frequency,
                    customIntervalDays = recurrenceDraft.customIntervalDays.coerceAtLeast(1),
                    weekdaysMask = recurrenceDraft.weekdaysMask,
                    startDateIso = startDate.toString(),
                    endDateIso = recurrenceDraft.endDateIso?.takeIf { it.isNotBlank() },
                    maxOccurrences = recurrenceDraft.maxOccurrences?.takeIf { it > 0 },
                    isActive = true,
                    domain = RecurrenceDomain.APPOINTMENT,
                    templateSubtasksJson = tmplSubJson,
                    checklistTemplateVersion = tmplVersion,
                    templateHistoryJson = tmplHistoryJson,
                    isAllDay = isAllDay,
                    durationMillis = durationMillis,
                    location = cleanLocation,
                    link = cleanLink,
                    createdAt = now,
                    updatedAt = now
                )
                val firstScheduledDate = RecurrenceEngine.generateScheduledDates(
                    recurrence = newRec,
                    upToDateInclusive = startDate.plusDays(400),
                    hardCap = 1
                ).firstOrNull() ?: startDate
                val userStartDate = DateTimeUtils.toLocalDate(startAt)
                finalOccurrenceDateIso = firstScheduledDate.toString()
                if (userStartDate == firstScheduledDate) {
                    finalStartAt = startAt
                    finalEndAt = normalizedEnd
                } else {
                    finalStartAt = RecurrenceEngine.computeScheduleStartEpoch(
                        date = firstScheduledDate,
                        isAllDay = isAllDay,
                        dueTimeMinutesOfDay = dueMinutesOfDay
                    )
                    finalEndAt = if (isAllDay) {
                        val spanEndDate = DateTimeUtils.toLocalDate(finalStartAt + durationMillis - 60_000L)
                            .coerceAtLeast(firstScheduledDate)
                        DateTimeUtils.localDateToEndOfDayEpoch(spanEndDate)
                    } else {
                        finalStartAt + durationMillis
                    }
                }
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
                    val occIso = existingOccurrenceIso ?: DateTimeUtils.toLocalDate(startAt).toString()
                    finalRecurrenceId = existingRecurrence.id
                    finalOccurrenceDateIso = occIso
                    val changedVsSeriesOrExisting = cleanTitle != existingRecurrence.title ||
                        cleanDescription != existingRecurrence.description ||
                        cleanLocation != existingRecurrence.location ||
                        cleanLink != existingRecurrence.link ||
                        isAllDay != existingRecurrence.isAllDay ||
                        (existing != null && (startAt != existing.startAt || normalizedEnd != existing.endAt)) ||
                        virtualPair != null
                    if (changedVsSeriesOrExisting) {
                        val existingEx = recurrenceExceptionDao.getByRecurrenceAndDate(existingRecurrence.id, occIso)
                        exceptionToUpsert = RecurrenceExceptionEntity(
                            id = existingEx?.id ?: UUID.randomUUID().toString(),
                            recurrenceId = existingRecurrence.id,
                            occurrenceDateIso = occIso,
                            exceptionType = RecurrenceExceptionType.OVERRIDE,
                            overrideTitle = cleanTitle,
                            overrideDueAt = startAt,
                            overrideEndAt = normalizedEnd,
                            overrideDescription = cleanDescription,
                            overrideLocation = cleanLocation,
                            overrideLink = cleanLink,
                            overrideIsAllDay = isAllDay,
                            appointmentId = appointmentId,
                            createdAt = existingEx?.createdAt ?: now,
                            updatedAt = now
                        )
                    }
                }

                RecurringEditScope.ENTIRE_SERIES -> {
                    if (recurrenceDraft == null) {
                        val otherAppts = appointmentDao.getByRecurrenceId(existingRecurrence.id)
                            .filter { it.id != appointmentId }
                        apptsToDeleteIds = otherAppts.map { it.id }
                        unlinkRecurrenceId = existingRecurrence.id
                        recurrenceToDeleteId = existingRecurrence.id
                        finalRecurrenceId = null
                        finalOccurrenceDateIso = null
                    } else {
                        val resolvedReminderPref = reminderMinutesBefore ?: existingRecurrence.reminderMinutesBefore
                        val resolvedTemplateTitles = if (checklistDrafts != null) {
                            checklistDrafts.mapNotNull { (_, itemTitle, _) -> itemTitle.trim().takeIf(String::isNotBlank) }
                        } else if (recurrenceDraft.templateSubtasks != null) {
                            recurrenceDraft.templateSubtasks.mapNotNull { it.trim().takeIf(String::isNotBlank) }
                        } else {
                            RecurrenceEngine.deserializeChecklistTemplate(existingRecurrence.templateSubtasksJson)
                        }
                        val effectiveFromIso = existingOccurrenceIso ?: DateTimeUtils.toLocalDate(startAt).toString()
                        val (tmplSubJson, tmplVersion, tmplHistoryJson) = RecurrenceEngine.buildUpdatedChecklistTemplate(
                            existing = existingRecurrence,
                            newTitles = resolvedTemplateTitles,
                            effectiveFromDateIso = effectiveFromIso
                        )
                        val updatedRec = existingRecurrence.copy(
                            title = cleanTitle,
                            description = cleanDescription,
                            categoryId = categoryId,
                            eventId = eventId,
                            hasDueTime = !isAllDay,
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
                            isAllDay = isAllDay,
                            durationMillis = durationMillis,
                            location = cleanLocation,
                            link = cleanLink,
                            updatedAt = now
                        )
                        seriesTemplateToUpsert = updatedRec
                        recurrenceReminderMinutes = resolvedReminderPref
                        finalRecurrenceId = updatedRec.id
                        finalOccurrenceDateIso = existingOccurrenceIso ?: DateTimeUtils.toLocalDate(startAt).toString()
                        if (existingOccurrenceIso != null) {
                            exceptionToDeleteKey = updatedRec.id to existingOccurrenceIso
                        }
                        val allExByDate = recurrenceExceptionDao.getByRecurrenceId(existingRecurrence.id)
                            .associateBy { it.occurrenceDateIso }
                        propagateSeriesAppointments = appointmentDao.getByRecurrenceId(existingRecurrence.id)
                            .filter { it.id != appointmentId }
                            .mapNotNull { linked ->
                                val linkedIso = linked.occurrenceDateIso
                                    ?: DateTimeUtils.toLocalDate(linked.startAt).toString()
                                val linkedEx = allExByDate[linkedIso]
                                if (linkedEx?.exceptionType == RecurrenceExceptionType.OVERRIDE) {
                                    return@mapNotNull null
                                }
                                val linkedDate = RecurrenceEngine.parseLocalDateOrNull(linkedIso)
                                    ?: DateTimeUtils.toLocalDate(linked.startAt)
                                val nextLinkedStart = RecurrenceEngine.computeScheduleStartEpoch(
                                    date = linkedDate,
                                    isAllDay = isAllDay,
                                    dueTimeMinutesOfDay = dueMinutesOfDay
                                )
                                val nextLinkedEnd = if (isAllDay) {
                                    val spanEndDate = DateTimeUtils.toLocalDate(nextLinkedStart + durationMillis - 60_000L)
                                        .coerceAtLeast(linkedDate)
                                    DateTimeUtils.localDateToEndOfDayEpoch(spanEndDate)
                                } else {
                                    nextLinkedStart + durationMillis
                                }
                                linked.copy(
                                    title = cleanTitle,
                                    description = cleanDescription,
                                    categoryId = categoryId,
                                    eventId = eventId,
                                    startAt = nextLinkedStart,
                                    endAt = nextLinkedEnd,
                                    isAllDay = isAllDay,
                                    location = cleanLocation,
                                    link = cleanLink,
                                    updatedAt = now
                                )
                            }
                    }
                }
            }
        }

        val appointment = AppointmentEntity(
            id = appointmentId,
            title = cleanTitle,
            description = cleanDescription,
            categoryId = categoryId,
            eventId = eventId,
            startAt = finalStartAt,
            endAt = finalEndAt,
            isAllDay = isAllDay,
            location = cleanLocation,
            link = cleanLink,
            recurrenceId = finalRecurrenceId,
            occurrenceDateIso = finalOccurrenceDateIso,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        apptsToDeleteIds.forEach { delId ->
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.APPOINTMENT, delId)
        }
        if (virtualPair != null) {
            syncPrimitives.cancelAndDeleteRemindersForSource(
                ReminderSourceType.APPOINTMENT,
                RecurrenceEngine.virtualOccurrenceId(virtualPair.first, virtualPair.second)
            )
        }
        if (recurrenceToDeleteId != null) {
            syncPrimitives.cancelAndDeleteVirtualRemindersForRecurrence(ReminderSourceType.APPOINTMENT, recurrenceToDeleteId)
        }

        database.withTransaction {
            if (unlinkRecurrenceId != null) {
                apptsToDeleteIds.forEach { delId ->
                    scheduleChecklistItemDao.deleteByAppointmentId(delId)
                    appointmentDao.deleteById(delId)
                }
                recurrenceExceptionDao.deleteByRecurrenceId(unlinkRecurrenceId)
                appointmentDao.unlinkRecurrence(unlinkRecurrenceId, now)
                recurrenceToDeleteId?.let { taskRecurrenceDao.deleteById(it) }
            }
            seriesTemplateToUpsert?.let { taskRecurrenceDao.upsert(it) }
            appointmentDao.upsert(appointment)
            propagateSeriesAppointments.forEach { appointmentDao.update(it) }
            exceptionToDeleteKey?.let { (recId, occIso) ->
                recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                    ?.takeIf { it.exceptionType == RecurrenceExceptionType.OVERRIDE }
                    ?.let { recurrenceExceptionDao.deleteById(it.id) }
            }
            exceptionToUpsert?.let { recurrenceExceptionDao.upsert(it) }

            if (checklistDrafts != null) {
                val existingItems = scheduleChecklistItemDao.getByAppointmentId(appointmentId).associateBy { it.id }
                val fallbackVersion = existingItems.values.firstOrNull()?.templateVersion
                    ?: seriesTemplateToUpsert?.checklistTemplateVersion
                    ?: existingRecurrence?.checklistTemplateVersion
                    ?: 1
                val newEntities = checklistDrafts.mapIndexedNotNull { index, (itemId, itemTitle, isDone) ->
                    val cleanItem = itemTitle.trim()
                    if (cleanItem.isEmpty()) return@mapIndexedNotNull null
                    val old = itemId?.let { existingItems[it] }
                    ScheduleChecklistItemEntity(
                        id = old?.id ?: UUID.randomUUID().toString(),
                        appointmentId = appointmentId,
                        eventId = null,
                        title = cleanItem,
                        isCompleted = isDone,
                        sortOrder = index,
                        templateVersion = old?.templateVersion ?: fallbackVersion,
                        createdAt = old?.createdAt ?: now,
                        updatedAt = now
                    )
                }
                scheduleChecklistItemDao.deleteByAppointmentId(appointmentId)
                if (newEntities.isNotEmpty()) {
                    scheduleChecklistItemDao.insertAll(newEntities)
                }
            } else if (existing == null && finalRecurrenceId != null && finalOccurrenceDateIso != null) {
                val targetRec = seriesTemplateToUpsert ?: existingRecurrence
                if (targetRec != null) {
                    val (resolvedVer, tmplTitles) = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(
                        targetRec,
                        finalOccurrenceDateIso
                    )
                    if (tmplTitles.isNotEmpty()) {
                        scheduleChecklistItemDao.insertAll(
                            tmplTitles.mapIndexed { index, itemTitle ->
                                ScheduleChecklistItemEntity(
                                    id = UUID.randomUUID().toString(),
                                    appointmentId = appointmentId,
                                    eventId = null,
                                    title = itemTitle,
                                    isCompleted = false,
                                    sortOrder = index,
                                    templateVersion = resolvedVer,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            }
                        )
                    }
                }
            }
        }
        syncPrimitives.syncAppointmentReminder(appointment, reminderMinutesBefore ?: recurrenceReminderMinutes)
        propagateSeriesAppointments.forEach { syncPrimitives.syncAppointmentReminder(it, overrideMinutesBefore = recurrenceReminderMinutes) }
        reminderCoordinator.syncRecurringScheduleRemindersInternal()
        core.notifyWidgetsChanged()
        appointmentId
    }

    suspend fun getAppointmentById(id: String): AppointmentEntity? = withContext(Dispatchers.IO) {
        appointmentDao.getById(id)
    }

    suspend fun openOrMaterializeRecurringAppointmentOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String
    ): Result<String> = core.safeDbCall("Compromissos Recorrentes") {
        val existing = appointmentDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso)
        if (existing != null) return@safeDbCall existing.id

        val recurrence = taskRecurrenceDao.getById(recurrenceId)
            ?: throw IllegalStateException("Série recorrente não encontrada.")
        val occDate = RecurrenceEngine.parseLocalDateOrNull(occurrenceDateIso)
            ?: throw IllegalArgumentException("Data de ocorrência inválida: $occurrenceDateIso")
        val now = DateTimeUtils.nowEpochMillis()
        val exception = recurrenceExceptionDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso)
        val isOverride = exception?.exceptionType == RecurrenceExceptionType.OVERRIDE
        val effectiveAllDay = if (isOverride && exception?.overrideIsAllDay != null) {
            exception.overrideIsAllDay
        } else {
            recurrence.isAllDay
        }
        val baseDuration = recurrence.durationMillis.coerceAtLeast(60_000L)
        val startAt = if (isOverride && exception?.overrideDueAt != null) {
            exception.overrideDueAt
        } else {
            RecurrenceEngine.computeScheduleStartEpoch(
                date = occDate,
                isAllDay = effectiveAllDay,
                dueTimeMinutesOfDay = recurrence.dueTimeMinutesOfDay
            )
        }
        val endAt = if (isOverride && exception?.overrideEndAt != null) {
            exception.overrideEndAt.coerceAtLeast(startAt + 60_000L)
        } else if (effectiveAllDay) {
            val spanEndDate = DateTimeUtils.toLocalDate(startAt + baseDuration - 60_000L)
                .coerceAtLeast(DateTimeUtils.toLocalDate(startAt))
            DateTimeUtils.localDateToEndOfDayEpoch(spanEndDate)
        } else {
            startAt + baseDuration
        }
        val effectiveTitle = if (isOverride && !exception?.overrideTitle.isNullOrBlank()) {
            exception!!.overrideTitle!!
        } else {
            recurrence.title
        }
        val effectiveDescription = if (isOverride && exception?.overrideDescription != null) {
            exception.overrideDescription
        } else {
            recurrence.description
        }
        val effectiveLocation = if (isOverride && exception?.overrideLocation != null) {
            exception.overrideLocation
        } else {
            recurrence.location
        }
        val effectiveLink = if (isOverride && exception?.overrideLink != null) {
            exception.overrideLink
        } else {
            recurrence.link
        }

        val candidate = AppointmentEntity(
            id = UUID.randomUUID().toString(),
            title = effectiveTitle,
            description = effectiveDescription,
            categoryId = recurrence.categoryId,
            eventId = recurrence.eventId,
            startAt = startAt,
            endAt = endAt,
            isAllDay = effectiveAllDay,
            location = effectiveLocation,
            link = effectiveLink,
            recurrenceId = recurrence.id,
            occurrenceDateIso = occurrenceDateIso,
            createdAt = now,
            updatedAt = now
        )
        val (resolvedTemplateVersion, templateTitles) = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(
            recurrence = recurrence,
            occurrenceDateIso = occurrenceDateIso
        )
        val rowId = database.withTransaction {
            val insertedId = appointmentDao.insertIgnore(candidate)
            if (insertedId != -1L) {
                if (templateTitles.isNotEmpty()) {
                    scheduleChecklistItemDao.insertAll(
                        templateTitles.mapIndexed { index, itemTitle ->
                            ScheduleChecklistItemEntity(
                                id = UUID.randomUUID().toString(),
                                appointmentId = candidate.id,
                                eventId = null,
                                title = itemTitle,
                                isCompleted = false,
                                sortOrder = index,
                                templateVersion = resolvedTemplateVersion,
                                createdAt = now,
                                updatedAt = now
                            )
                        }
                    )
                }
                if (exception != null) {
                    recurrenceExceptionDao.upsert(exception.copy(appointmentId = candidate.id, updatedAt = now))
                }
            }
            insertedId
        }
        val persisted = if (rowId != -1L) {
            candidate
        } else {
            appointmentDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso) ?: candidate
        }
        if (rowId != -1L) {
            val virtualId = RecurrenceEngine.virtualOccurrenceId(recurrenceId, occurrenceDateIso)
            val virtualReminder = reminderDao.getBySourceAndCategory(
                ReminderSourceType.APPOINTMENT,
                virtualId,
                ReminderCategory.SCHEDULE
            )
            val effectiveRemMinutes = virtualReminder?.minutesBefore?.takeIf { it >= 0 }
                ?: recurrence.reminderMinutesBefore
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.APPOINTMENT, virtualId)
            if (virtualReminder?.status != ReminderStatus.DISMISSED) {
                syncPrimitives.syncAppointmentReminder(persisted, overrideMinutesBefore = effectiveRemMinutes)
            }
            core.notifyWidgetsChanged()
        }
        persisted.id
    }

    suspend fun deleteAppointment(
        appointmentId: String,
        scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<Unit> = core.safeDbCall("Agenda") {
        val now = DateTimeUtils.nowEpochMillis()
        val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(appointmentId)
        val existing = if (virtualPair != null) {
            appointmentDao.getByRecurrenceAndDate(virtualPair.first, virtualPair.second)
        } else {
            appointmentDao.getById(appointmentId)
        }
        val recId = existing?.recurrenceId ?: virtualPair?.first

        if (recId != null) {
            if (scope == RecurringEditScope.ENTIRE_SERIES) {
                val seriesAppts = appointmentDao.getByRecurrenceId(recId)
                seriesAppts.forEach { appt ->
                    syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.APPOINTMENT, appt.id)
                }
                syncPrimitives.cancelAndDeleteVirtualRemindersForRecurrence(ReminderSourceType.APPOINTMENT, recId)
                database.withTransaction {
                    seriesAppts.forEach { scheduleChecklistItemDao.deleteByAppointmentId(it.id) }
                    appointmentDao.deleteByRecurrenceId(recId)
                    recurrenceExceptionDao.deleteByRecurrenceId(recId)
                    taskRecurrenceDao.deleteById(recId)
                }
            } else {
                val occIso = existing?.occurrenceDateIso
                    ?: virtualPair?.second
                    ?: existing?.let { DateTimeUtils.toLocalDate(it.startAt).toString() }
                if (existing != null) {
                    syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.APPOINTMENT, existing.id)
                }
                if (occIso != null) {
                    syncPrimitives.cancelAndDeleteRemindersForSource(
                        ReminderSourceType.APPOINTMENT,
                        RecurrenceEngine.virtualOccurrenceId(recId, occIso)
                    )
                }
                database.withTransaction {
                    if (occIso != null) {
                        val existingEx = recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                        recurrenceExceptionDao.upsert(
                            RecurrenceExceptionEntity(
                                id = existingEx?.id ?: UUID.randomUUID().toString(),
                                recurrenceId = recId,
                                occurrenceDateIso = occIso,
                                exceptionType = RecurrenceExceptionType.SKIP,
                                appointmentId = null,
                                createdAt = existingEx?.createdAt ?: now,
                                updatedAt = now
                            )
                        )
                    }
                    existing?.let {
                        scheduleChecklistItemDao.deleteByAppointmentId(it.id)
                        appointmentDao.deleteById(it.id)
                    }
                }
            }
        } else if (existing != null) {
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.APPOINTMENT, existing.id)
            database.withTransaction {
                scheduleChecklistItemDao.deleteByAppointmentId(existing.id)
                appointmentDao.deleteById(existing.id)
            }
        }
        reminderCoordinator.syncRecurringScheduleRemindersInternal()
        core.notifyWidgetsChanged()
    }
}
