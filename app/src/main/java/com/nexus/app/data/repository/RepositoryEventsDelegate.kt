package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal class RepositoryEventsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives,
    private val reminderCoordinator: RepositoryReminderCoordinator
) {
    private val eventDao = database.eventDao()
    private val taskDao = database.taskDao()
    private val appointmentDao = database.appointmentDao()
    private val transactionDao = database.transactionDao()
    private val installmentPurchaseDao = database.installmentPurchaseDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val scheduleChecklistItemDao = database.scheduleChecklistItemDao()
    private val reminderDao = database.reminderDao()

    suspend fun saveEvent(
        id: String? = null,
        name: String,
        description: String = "",
        categoryId: String? = null,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean = false,
        officialLink: String = "",
        ticketLink: String = "",
        locationName: String = "",
        address: String = "",
        city: String = "",
        state: String = "",
        notes: String = "",
        eventStatus: EventLifecycleStatus = EventLifecycleStatus.PLANNED,
        ticketStatus: TicketStatus = TicketStatus.FREE,
        ticketPriceCents: Long = 0L,
        ticketQuantity: Int = 1,
        ticketFeesCents: Long = 0L,
        ticketPurchaseDate: Long? = null,
        ticketDueDate: Long? = null,
        paymentMethod: PaymentMethod = PaymentMethod.PIX,
        creditCardId: String? = null,
        installmentsCount: Int = 1,
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null
    ): Result<String> = core.safeDbCall("Eventos") {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "O nome do evento é obrigatório." }
        val cleanDescription = description.trim()
        val cleanOfficialLink = officialLink.trim()
        val cleanTicketLink = ticketLink.trim()
        val cleanLocationName = locationName.trim()
        val cleanAddress = address.trim()
        val cleanCity = city.trim()
        val cleanState = state.trim()
        val cleanNotes = notes.trim()
        val normalizedEnd = if (endAt >= startAt) endAt else startAt + 7_200_000L
        val durationMillis = (normalizedEnd - startAt).coerceAtLeast(60_000L)
        val dueMinutesOfDay = if (isAllDay) {
            null
        } else {
            RecurrenceEngine.minutesOfDayFromTime(DateTimeUtils.epochToLocalTime(startAt))
        }

        val safeQty = ticketQuantity.coerceAtLeast(1)
        val safeInstallments = if (paymentMethod == PaymentMethod.CREDIT_CARD) {
            installmentsCount.coerceIn(1, 120)
        } else {
            1
        }
        val computedTotal = if (ticketStatus == TicketStatus.FREE) {
            0L
        } else {
            (ticketPriceCents.coerceAtLeast(0L) * safeQty) + ticketFeesCents.coerceAtLeast(0L)
        }
        val now = DateTimeUtils.nowEpochMillis()

        val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(id)
        val existing = when {
            virtualPair != null -> eventDao.getByRecurrenceAndDate(virtualPair.first, virtualPair.second)
            id != null -> eventDao.getById(id)
            else -> null
        }
        val eventId = existing?.id ?: UUID.randomUUID().toString()
        val resolvedCardId = if (paymentMethod == PaymentMethod.CREDIT_CARD) creditCardId else null
        val existingRecurrenceId = existing?.recurrenceId ?: virtualPair?.first
        val existingOccurrenceIso = existing?.occurrenceDateIso ?: virtualPair?.second
        val existingRecurrence = existingRecurrenceId?.let { taskRecurrenceDao.getById(it) }

        val templateTicketStatus = if (
            ticketStatus == TicketStatus.FREE ||
            ticketStatus == TicketStatus.NOT_BOUGHT ||
            ticketStatus == TicketStatus.CANCELLED
        ) {
            ticketStatus
        } else {
            TicketStatus.NOT_BOUGHT
        }

        var finalRecurrenceId: String? = existingRecurrenceId
        var finalOccurrenceDateIso: String? = existingOccurrenceIso
        var finalStartAt: Long = startAt
        var finalEndAt: Long = normalizedEnd
        var seriesTemplateToUpsert: TaskRecurrenceEntity? = null
        var exceptionToUpsert: RecurrenceExceptionEntity? = null
        var exceptionToDeleteKey: Pair<String, String>? = null
        var eventsToDeleteIds: List<String> = emptyList()
        var recurrenceToDeleteId: String? = null
        var unlinkRecurrenceId: String? = null
        var propagateSeriesEvents: List<EventEntity> = emptyList()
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
                    scheduleChecklistItemDao.getByEventId(existing.id).sortedBy { it.sortOrder }.map { it.title }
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
                    title = cleanName,
                    description = cleanDescription,
                    categoryId = categoryId,
                    priority = TaskPriority.NORMAL,
                    notes = cleanNotes,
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
                    domain = RecurrenceDomain.EVENT,
                    templateSubtasksJson = tmplSubJson,
                    checklistTemplateVersion = tmplVersion,
                    templateHistoryJson = tmplHistoryJson,
                    isAllDay = isAllDay,
                    durationMillis = durationMillis,
                    officialLink = cleanOfficialLink,
                    ticketLink = cleanTicketLink,
                    locationName = cleanLocationName,
                    address = cleanAddress,
                    city = cleanCity,
                    state = cleanState,
                    eventStatus = if (eventStatus == EventLifecycleStatus.ATTENDED) {
                        EventLifecycleStatus.PLANNED
                    } else {
                        eventStatus
                    },
                    ticketStatus = templateTicketStatus,
                    ticketPriceCents = if (ticketStatus == TicketStatus.FREE) 0L else ticketPriceCents.coerceAtLeast(0L),
                    ticketQuantity = safeQty,
                    ticketFeesCents = if (ticketStatus == TicketStatus.FREE) 0L else ticketFeesCents.coerceAtLeast(0L),
                    paymentMethod = paymentMethod,
                    creditCardId = resolvedCardId,
                    installmentsCount = safeInstallments,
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
                    val changedVsSeriesOrExisting = cleanName != existingRecurrence.title ||
                        cleanDescription != existingRecurrence.description ||
                        cleanLocationName != existingRecurrence.locationName ||
                        cleanOfficialLink != existingRecurrence.officialLink ||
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
                            overrideTitle = cleanName,
                            overrideDueAt = startAt,
                            overrideEndAt = normalizedEnd,
                            overrideDescription = cleanDescription,
                            overrideLocation = cleanLocationName,
                            overrideLink = cleanOfficialLink,
                            overrideIsAllDay = isAllDay,
                            eventId = eventId,
                            createdAt = existingEx?.createdAt ?: now,
                            updatedAt = now
                        )
                    }
                }

                RecurringEditScope.ENTIRE_SERIES -> {
                    if (recurrenceDraft == null) {
                        val siblingEvents = eventDao.getByRecurrenceId(existingRecurrence.id)
                            .filter { it.id != eventId }
                        eventsToDeleteIds = siblingEvents.filter { sib ->
                            sib.eventStatus != EventLifecycleStatus.ATTENDED &&
                                transactionDao.getTicketObligationsByEvent(sib.id).none { it.status == FinancialStatus.SETTLED }
                        }.map { it.id }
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
                            title = cleanName,
                            description = cleanDescription,
                            categoryId = categoryId,
                            notes = cleanNotes,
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
                            officialLink = cleanOfficialLink,
                            ticketLink = cleanTicketLink,
                            locationName = cleanLocationName,
                            address = cleanAddress,
                            city = cleanCity,
                            state = cleanState,
                            eventStatus = if (eventStatus == EventLifecycleStatus.ATTENDED) {
                                existingRecurrence.eventStatus
                            } else {
                                eventStatus
                            },
                            ticketStatus = templateTicketStatus,
                            ticketPriceCents = if (ticketStatus == TicketStatus.FREE) 0L else ticketPriceCents.coerceAtLeast(0L),
                            ticketQuantity = safeQty,
                            ticketFeesCents = if (ticketStatus == TicketStatus.FREE) 0L else ticketFeesCents.coerceAtLeast(0L),
                            paymentMethod = paymentMethod,
                            creditCardId = resolvedCardId,
                            installmentsCount = safeInstallments,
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
                        propagateSeriesEvents = eventDao.getByRecurrenceId(existingRecurrence.id)
                            .filter {
                                it.id != eventId &&
                                    it.eventStatus != EventLifecycleStatus.ATTENDED &&
                                    it.eventStatus != EventLifecycleStatus.CANCELLED
                            }
                            .mapNotNull { linked ->
                                val linkedIso = linked.occurrenceDateIso
                                    ?: DateTimeUtils.toLocalDate(linked.startAt).toString()
                                if (allExByDate[linkedIso]?.exceptionType == RecurrenceExceptionType.OVERRIDE) {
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
                                    name = cleanName,
                                    description = cleanDescription,
                                    categoryId = categoryId,
                                    startAt = nextLinkedStart,
                                    endAt = nextLinkedEnd,
                                    isAllDay = isAllDay,
                                    officialLink = cleanOfficialLink,
                                    ticketLink = cleanTicketLink,
                                    locationName = cleanLocationName,
                                    address = cleanAddress,
                                    city = cleanCity,
                                    state = cleanState,
                                    notes = cleanNotes,
                                    updatedAt = now
                                )
                            }
                    }
                }
            }
        }

        val savedEvent = EventEntity(
            id = eventId,
            name = cleanName,
            description = cleanDescription,
            categoryId = categoryId,
            startAt = finalStartAt,
            endAt = finalEndAt,
            isAllDay = isAllDay,
            officialLink = cleanOfficialLink,
            ticketLink = cleanTicketLink,
            locationName = cleanLocationName,
            address = cleanAddress,
            city = cleanCity,
            state = cleanState,
            notes = cleanNotes,
            eventStatus = eventStatus,
            ticketStatus = ticketStatus,
            ticketPriceCents = if (ticketStatus == TicketStatus.FREE) 0L else ticketPriceCents.coerceAtLeast(0L),
            ticketQuantity = safeQty,
            ticketFeesCents = if (ticketStatus == TicketStatus.FREE) 0L else ticketFeesCents.coerceAtLeast(0L),
            ticketTotalCents = computedTotal,
            ticketPurchaseDate = ticketPurchaseDate,
            ticketDueDate = ticketDueDate,
            paymentMethod = paymentMethod,
            creditCardId = resolvedCardId,
            installmentsCount = safeInstallments,
            recurrenceId = finalRecurrenceId,
            occurrenceDateIso = finalOccurrenceDateIso,
            coverUri = existing?.coverUri,
            coverTintMonochrome = existing?.coverTintMonochrome ?: true,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        var affectedTicketTransactions: List<TransactionEntity> = emptyList()
        var removedTicketTransactionIds: List<String> = emptyList()

        eventsToDeleteIds.forEach { delId ->
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.EVENT, delId)
            transactionDao.getTicketObligationsByEvent(delId).forEach { tx ->
                syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, tx.id)
            }
        }
        if (virtualPair != null) {
            syncPrimitives.cancelAndDeleteRemindersForSource(
                ReminderSourceType.EVENT,
                RecurrenceEngine.virtualOccurrenceId(virtualPair.first, virtualPair.second)
            )
        }
        if (recurrenceToDeleteId != null) {
            syncPrimitives.cancelAndDeleteVirtualRemindersForRecurrence(ReminderSourceType.EVENT, recurrenceToDeleteId)
        }

        database.withTransaction {
            if (unlinkRecurrenceId != null) {
                eventsToDeleteIds.forEach { delId ->
                    deleteSingleEventInternal(delId, now)
                }
                recurrenceExceptionDao.deleteByRecurrenceId(unlinkRecurrenceId)
                eventDao.unlinkRecurrence(unlinkRecurrenceId, now)
                recurrenceToDeleteId?.let { taskRecurrenceDao.deleteById(it) }
            }
            seriesTemplateToUpsert?.let { taskRecurrenceDao.upsert(it) }
            eventDao.upsert(savedEvent)
            propagateSeriesEvents.forEach { eventDao.update(it) }
            exceptionToDeleteKey?.let { (recId, occIso) ->
                recurrenceExceptionDao.getByRecurrenceAndDate(recId, occIso)
                    ?.takeIf { it.exceptionType == RecurrenceExceptionType.OVERRIDE }
                    ?.let { recurrenceExceptionDao.deleteById(it.id) }
            }
            exceptionToUpsert?.let { recurrenceExceptionDao.upsert(it) }

            if (checklistDrafts != null) {
                val existingItems = scheduleChecklistItemDao.getByEventId(eventId).associateBy { it.id }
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
                        appointmentId = null,
                        eventId = eventId,
                        title = cleanItem,
                        isCompleted = isDone,
                        sortOrder = index,
                        templateVersion = old?.templateVersion ?: fallbackVersion,
                        createdAt = old?.createdAt ?: now,
                        updatedAt = now
                    )
                }
                scheduleChecklistItemDao.deleteByEventId(eventId)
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
                                    appointmentId = null,
                                    eventId = eventId,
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

            val syncResult = syncEventTicketObligationsInternal(
                database = database,
                core = core,
                syncPrimitives = syncPrimitives,
                eventId = eventId,
                cleanName = cleanName,
                categoryId = categoryId,
                ticketStatus = ticketStatus,
                computedTotal = computedTotal,
                safeInstallments = safeInstallments,
                ticketPurchaseDate = ticketPurchaseDate,
                ticketDueDate = ticketDueDate,
                finalStartAt = finalStartAt,
                paymentMethod = paymentMethod,
                resolvedCardId = resolvedCardId,
                existingCreatedAt = existing?.createdAt,
                now = now
            )
            affectedTicketTransactions = syncResult.affectedTicketTransactions
            removedTicketTransactionIds = syncResult.removedTicketTransactionIds
        }

        syncPrimitives.syncEventReminder(savedEvent, reminderMinutesBefore ?: recurrenceReminderMinutes)
        propagateSeriesEvents.forEach {
            syncPrimitives.syncEventReminder(it, overrideMinutesBefore = recurrenceReminderMinutes)
        }
        removedTicketTransactionIds.forEach { txId ->
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, txId)
        }
        affectedTicketTransactions.forEach { tx ->
            syncPrimitives.syncTransactionReminder(tx, overrideMinutesBefore = null)
        }
        reminderCoordinator.syncRecurringScheduleRemindersInternal()
        core.notifyWidgetsChanged()
        eventId
    }

    suspend fun openOrMaterializeRecurringEventOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String
    ): Result<String> = core.safeDbCall("Eventos Recorrentes") {
        val existing = eventDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso)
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
        val effectiveName = if (isOverride && !exception?.overrideTitle.isNullOrBlank()) {
            exception!!.overrideTitle!!
        } else {
            recurrence.title
        }
        val effectiveDescription = if (isOverride && exception?.overrideDescription != null) {
            exception.overrideDescription
        } else {
            recurrence.description
        }
        val effectiveLocationName = if (isOverride && exception?.overrideLocation != null) {
            exception.overrideLocation
        } else {
            recurrence.locationName
        }
        val effectiveOfficialLink = if (isOverride && exception?.overrideLink != null) {
            exception.overrideLink
        } else {
            recurrence.officialLink
        }
        val safeTicketStatus = when (recurrence.ticketStatus) {
            TicketStatus.FREE -> TicketStatus.FREE
            TicketStatus.CANCELLED -> TicketStatus.CANCELLED
            else -> TicketStatus.NOT_BOUGHT
        }

        val candidate = EventEntity(
            id = UUID.randomUUID().toString(),
            name = effectiveName,
            description = effectiveDescription,
            categoryId = recurrence.categoryId,
            startAt = startAt,
            endAt = endAt,
            isAllDay = effectiveAllDay,
            officialLink = effectiveOfficialLink,
            ticketLink = recurrence.ticketLink,
            locationName = effectiveLocationName,
            address = recurrence.address,
            city = recurrence.city,
            state = recurrence.state,
            notes = recurrence.notes,
            eventStatus = if (recurrence.eventStatus == EventLifecycleStatus.ATTENDED) {
                EventLifecycleStatus.PLANNED
            } else {
                recurrence.eventStatus
            },
            ticketStatus = safeTicketStatus,
            ticketPriceCents = if (safeTicketStatus == TicketStatus.FREE) 0L else recurrence.ticketPriceCents,
            ticketQuantity = recurrence.ticketQuantity.coerceAtLeast(1),
            ticketFeesCents = if (safeTicketStatus == TicketStatus.FREE) 0L else recurrence.ticketFeesCents,
            ticketTotalCents = 0L,
            ticketPurchaseDate = null,
            ticketDueDate = null,
            paymentMethod = recurrence.paymentMethod,
            creditCardId = recurrence.creditCardId,
            installmentsCount = recurrence.installmentsCount.coerceIn(1, 120),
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
            val insertedId = eventDao.insertIgnore(candidate)
            if (insertedId != -1L) {
                if (templateTitles.isNotEmpty()) {
                    scheduleChecklistItemDao.insertAll(
                        templateTitles.mapIndexed { index, itemTitle ->
                            ScheduleChecklistItemEntity(
                                id = UUID.randomUUID().toString(),
                                appointmentId = null,
                                eventId = candidate.id,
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
                    recurrenceExceptionDao.upsert(exception.copy(eventId = candidate.id, updatedAt = now))
                }
            }
            insertedId
        }
        val persisted = if (rowId != -1L) {
            candidate
        } else {
            eventDao.getByRecurrenceAndDate(recurrenceId, occurrenceDateIso) ?: candidate
        }
        if (rowId != -1L) {
            val virtualId = RecurrenceEngine.virtualOccurrenceId(recurrenceId, occurrenceDateIso)
            val virtualReminder = reminderDao.getBySourceAndCategory(
                ReminderSourceType.EVENT,
                virtualId,
                ReminderCategory.SCHEDULE
            )
            val effectiveRemMinutes = virtualReminder?.minutesBefore?.takeIf { it >= 0 }
                ?: recurrence.reminderMinutesBefore
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.EVENT, virtualId)
            if (virtualReminder?.status != ReminderStatus.DISMISSED) {
                syncPrimitives.syncEventReminder(persisted, overrideMinutesBefore = effectiveRemMinutes)
            }
            core.notifyWidgetsChanged()
        }
        persisted.id
    }

    suspend fun countAppointmentsForEvent(eventId: String): Int = withContext(Dispatchers.IO) {
        appointmentDao.countByEvent(eventId)
    }

    suspend fun updateEventCover(
        eventId: String,
        coverUri: String?,
        coverTintMonochrome: Boolean = true
    ): Result<Unit> = core.safeDbCall("Eventos") {
        val now = DateTimeUtils.nowEpochMillis()
        eventDao.updateCover(
            eventId = eventId,
            coverUri = coverUri?.takeIf { it.isNotBlank() },
            monochrome = coverTintMonochrome,
            updatedAt = now
        )
    }

    suspend fun deleteEvent(
        eventId: String,
        scope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY
    ): Result<Unit> = core.safeDbCall("Eventos") {
        val now = DateTimeUtils.nowEpochMillis()
        val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(eventId)
        val existing = if (virtualPair != null) {
            eventDao.getByRecurrenceAndDate(virtualPair.first, virtualPair.second)
        } else {
            eventDao.getById(eventId)
        }
        val recId = existing?.recurrenceId ?: virtualPair?.first

        if (recId != null) {
            if (scope == RecurringEditScope.ENTIRE_SERIES) {
                val seriesEvents = eventDao.getByRecurrenceId(recId)
                val deletableIds = mutableListOf<String>()
                for (ev in seriesEvents) {
                    val evTicketTxs = transactionDao.getTicketObligationsByEvent(ev.id)
                    val hasSettled = evTicketTxs.any { it.status == FinancialStatus.SETTLED }
                    if (ev.eventStatus != EventLifecycleStatus.ATTENDED && !hasSettled) {
                        deletableIds += ev.id
                        syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.EVENT, ev.id)
                        evTicketTxs.forEach { tx ->
                            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, tx.id)
                        }
                    }
                }
                syncPrimitives.cancelAndDeleteVirtualRemindersForRecurrence(ReminderSourceType.EVENT, recId)
                database.withTransaction {
                    deletableIds.forEach { delId ->
                        deleteSingleEventInternal(delId, now)
                    }
                    recurrenceExceptionDao.deleteByRecurrenceId(recId)
                    eventDao.unlinkRecurrence(recId, now)
                    taskRecurrenceDao.deleteById(recId)
                }
            } else {
                val occIso = existing?.occurrenceDateIso
                    ?: virtualPair?.second
                    ?: existing?.let { DateTimeUtils.toLocalDate(it.startAt).toString() }
                if (existing != null) {
                    val ticketTxs = transactionDao.getTicketObligationsByEvent(existing.id)
                    syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.EVENT, existing.id)
                    ticketTxs.filter { it.status != FinancialStatus.SETTLED }.forEach { tx ->
                        syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, tx.id)
                    }
                }
                if (occIso != null) {
                    syncPrimitives.cancelAndDeleteRemindersForSource(
                        ReminderSourceType.EVENT,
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
                                eventId = null,
                                createdAt = existingEx?.createdAt ?: now,
                                updatedAt = now
                            )
                        )
                    }
                    existing?.let { deleteSingleEventInternal(it.id, now) }
                }
            }
        } else if (existing != null) {
            val ticketTxs = transactionDao.getTicketObligationsByEvent(existing.id)
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.EVENT, existing.id)
            ticketTxs.filter { it.status != FinancialStatus.SETTLED }.forEach { tx ->
                syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, tx.id)
            }
            database.withTransaction {
                deleteSingleEventInternal(existing.id, now)
            }
        }
        reminderCoordinator.syncRecurringScheduleRemindersInternal()
        core.notifyWidgetsChanged()
    }

    private suspend fun deleteSingleEventInternal(eventId: String, now: Long) {
        val ticketTxs = transactionDao.getTicketObligationsByEvent(eventId)
        val purchaseId = ticketTxs.firstNotNullOfOrNull { it.installmentPurchaseId }
        taskDao.unlinkEvent(eventId, now)
        appointmentDao.unlinkEvent(eventId, now)
        ticketTxs.filter { it.status != FinancialStatus.SETTLED }.forEach { tx ->
            transactionDao.deleteById(tx.id)
        }
        if (purchaseId != null) {
            val remainingPurchaseTxs = transactionDao.getByInstallmentPurchaseId(purchaseId)
            if (remainingPurchaseTxs.isEmpty()) {
                installmentPurchaseDao.deleteById(purchaseId)
            }
        }
        transactionDao.unlinkEvent(eventId, now)
        scheduleChecklistItemDao.deleteByEventId(eventId)
        eventDao.deleteById(eventId)
    }
}
