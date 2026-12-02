package com.nexus.app.domain.rules

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.TransactionType
import java.time.LocalDate

object AgendaEngine {

    fun isTaskOverdue(
        task: TaskEntity,
        nowEpoch: Long = DateTimeUtils.nowEpochMillis(),
        today: LocalDate = DateTimeUtils.todayLocalDate()
    ): Boolean {
        val due = task.dueAt ?: return false
        if (task.status.isTerminal) return false
        return if (task.hasDueTime) {
            due < nowEpoch
        } else {
            DateTimeUtils.epochToLocalDate(due).isBefore(today)
        }
    }

    fun isAppointmentOnDate(
        appointment: AppointmentEntity,
        date: LocalDate
    ): Boolean {
        val spanStart = DateTimeUtils.toLocalDate(appointment.startAt)
        val spanEnd = maxOf(spanStart, DateTimeUtils.toLocalDate(appointment.endAt))
        return !date.isBefore(spanStart) && !date.isAfter(spanEnd)
    }

    fun isDirectAgendaBill(transaction: TransactionEntity): Boolean {
        return transaction.type == TransactionType.EXPENSE &&
            transaction.statementId == null &&
            transaction.status != FinancialStatus.SETTLED &&
            transaction.status != FinancialStatus.CANCELLED &&
            transaction.dueAt != null
    }

    fun virtualAppointmentConflictKey(recurrenceId: String, occurrenceDateIso: String): String =
        RecurrenceEngine.virtualOccurrenceId(recurrenceId, occurrenceDateIso)

    fun computeAppointmentConflicts(appointments: List<AppointmentEntity>): Map<String, List<String>> {
        val timed = appointments.filter { !it.isAllDay }
        val result = mutableMapOf<String, MutableList<String>>()
        for (i in timed.indices) {
            for (j in (i + 1) until timed.size) {
                val a = timed[i]
                val b = timed[j]
                val overlaps = a.startAt < b.endAt && b.startAt < a.endAt
                if (overlaps) {
                    result.getOrPut(a.id) { mutableListOf() }.add(b.title)
                    result.getOrPut(b.id) { mutableListOf() }.add(a.title)
                }
            }
        }
        return result
    }

    fun computeAppointmentConflicts(
        appointments: List<AppointmentEntity>,
        taskRecurrences: List<TaskRecurrenceEntity>,
        recurrenceExceptions: List<RecurrenceExceptionEntity>,
        window: DateRange
    ): Map<String, List<String>> {
        if (taskRecurrences.isEmpty()) return computeAppointmentConflicts(appointments)
        val virtualAppts = RecurrenceEngine.projectVirtualAppointments(
            window = window,
            recurrences = taskRecurrences,
            exceptions = recurrenceExceptions,
            materializedAppointments = appointments
        )
        data class TimedSlot(val key: String, val title: String, val startAt: Long, val endAt: Long)
        val slots = buildList {
            appointments.forEach { appt ->
                if (!appt.isAllDay) {
                    add(TimedSlot(appt.id, appt.title, appt.startAt, appt.endAt))
                }
            }
            virtualAppts.forEach { v ->
                if (!v.isAllDay) {
                    add(
                        TimedSlot(
                            key = virtualAppointmentConflictKey(v.recurrence.id, v.occurrenceDateIso),
                            title = v.effectiveTitle,
                            startAt = v.startAt,
                            endAt = v.endAt
                        )
                    )
                }
            }
        }
        val result = mutableMapOf<String, MutableList<String>>()
        for (i in slots.indices) {
            for (j in (i + 1) until slots.size) {
                val a = slots[i]
                val b = slots[j]
                if (a.startAt < b.endAt && b.startAt < a.endAt) {
                    result.getOrPut(a.key) { mutableListOf() }.add(b.title)
                    result.getOrPut(b.key) { mutableListOf() }.add(a.title)
                }
            }
        }
        return result
    }

    fun boundingRangeForSources(
        sources: AgendaSources,
        fallbackDate: LocalDate = DateTimeUtils.todayLocalDate()
    ): DateRange {
        val dates = mutableListOf<LocalDate>()
        sources.appointments.forEach { appt ->
            val start = DateTimeUtils.toLocalDate(appt.startAt)
            val end = maxOf(start, DateTimeUtils.toLocalDate(appt.endAt))
            dates += start
            dates += end
        }
        sources.tasks.forEach { task ->
            task.dueAt?.let { dates += DateTimeUtils.toLocalDate(it) }
        }
        sources.events.forEach { ev ->
            val start = DateTimeUtils.toLocalDate(ev.startAt)
            val end = maxOf(start, DateTimeUtils.toLocalDate(ev.endAt))
            dates += start
            dates += end
        }
        sources.transactions.forEach { tx ->
            tx.dueAt?.let { dates += DateTimeUtils.toLocalDate(it) }
        }
        sources.statements.forEach { st ->
            dates += DateTimeUtils.toLocalDate(st.dueAt)
        }
        sources.projects.forEach { proj ->
            proj.deadlineAt?.let { dates += DateTimeUtils.toLocalDate(it) }
        }
        sources.taskRecurrences.forEach { rec ->
            if (rec.isActive) {
                RecurrenceEngine.parseLocalDateOrNull(rec.startDateIso)?.let { dates += it }
                val recHorizon = fallbackDate.plusDays(60)
                val endDate = RecurrenceEngine.parseLocalDateOrNull(rec.endDateIso)
                dates += if (endDate != null && endDate.isBefore(recHorizon)) endDate else recHorizon
            }
        }
        if (dates.isEmpty()) {
            return DateRange(fallbackDate, fallbackDate)
        }
        val minDate = dates.minOrNull() ?: fallbackDate
        val maxDate = dates.maxOrNull() ?: fallbackDate
        return DateRange(minDate, maxDate)
    }

    fun expand(
        window: DateRange,
        sources: AgendaSources,
        filters: AgendaFilters = AgendaFilters(),
        today: LocalDate = DateTimeUtils.todayLocalDate(),
        nowEpoch: Long = DateTimeUtils.nowEpochMillis()
    ): List<AgendaOccurrence> = expandAgendaOccurrences(window, sources, filters, today, nowEpoch)

    fun suggestExpenseCategoryId(
        taskCategoryId: String?,
        categories: List<CategoryEntity>
    ): String? {
        if (taskCategoryId.isNullOrBlank()) return null
        val taskCategory = categories.firstOrNull { it.id == taskCategoryId } ?: return null
        val targetName = taskCategory.name.trim()
        if (targetName.isEmpty()) return null

        val financeMatch = categories.firstOrNull {
            it.scope == CategoryScope.FINANCE && it.name.trim().equals(targetName, ignoreCase = true)
        }
        if (financeMatch != null) return financeMatch.id

        if (taskCategory.scope == CategoryScope.FINANCE) return taskCategory.id
        return null
    }

    fun contextualCategoriesForKind(
        categories: List<CategoryEntity>,
        kind: AgendaOccurrenceKind?
    ): List<CategoryEntity> {
        val targetScope = when (kind) {
            null -> return categories.sortedBy { it.name.lowercase() }
            AgendaOccurrenceKind.TASK -> CategoryScope.TASK
            AgendaOccurrenceKind.APPOINTMENT -> CategoryScope.APPOINTMENT
            AgendaOccurrenceKind.EVENT -> CategoryScope.EVENT
            AgendaOccurrenceKind.FINANCE -> CategoryScope.FINANCE
            AgendaOccurrenceKind.PROJECT -> return emptyList()
        }
        return categories
            .filter { it.scope == targetScope || it.scope == CategoryScope.GENERAL }
            .sortedBy { it.name.lowercase() }
    }

    fun toAppointmentItem(
        occurrence: AgendaOccurrence,
        sources: AgendaSources
    ): AgendaItem.AppointmentItem? {
        if (occurrence.sourceType != AgendaSourceType.APPOINTMENT) return null
        val categoryMap = sources.categories.associateBy { it.id }
        val eventMap = sources.events.associateBy { it.id }
        return if (occurrence.isVirtualRecurrence) {
            val rec = occurrence.recurrenceId?.let { recId ->
                sources.taskRecurrences.firstOrNull { it.id == recId }
            } ?: return null
            val anchorIso = occurrence.seriesOccurrenceDateIso ?: occurrence.occurrenceDateIso
            val ex = sources.recurrenceExceptions.firstOrNull {
                it.recurrenceId == rec.id && it.occurrenceDateIso == anchorIso
            }
            val isOverride = ex?.exceptionType == RecurrenceExceptionType.OVERRIDE
            val virtualAppt = AppointmentEntity(
                id = RecurrenceEngine.virtualOccurrenceId(rec.id, anchorIso),
                title = occurrence.title,
                description = if (isOverride && ex?.overrideDescription != null) ex.overrideDescription else rec.description,
                categoryId = rec.categoryId,
                eventId = rec.eventId,
                startAt = occurrence.startAt,
                endAt = occurrence.endAt ?: (occurrence.startAt + rec.durationMillis.coerceAtLeast(60_000L)),
                isAllDay = occurrence.isAllDay,
                location = if (isOverride && ex?.overrideLocation != null) ex.overrideLocation else rec.location,
                link = if (isOverride && ex?.overrideLink != null) ex.overrideLink else rec.link,
                recurrenceId = rec.id,
                occurrenceDateIso = anchorIso,
                createdAt = rec.createdAt,
                updatedAt = rec.updatedAt
            )
            AgendaItem.AppointmentItem(
                appointment = virtualAppt,
                category = rec.categoryId?.let { categoryMap[it] },
                conflictTitles = occurrence.conflictTitles,
                date = occurrence.occurrenceDate,
                event = rec.eventId?.let { eventMap[it] },
                recurrenceId = rec.id,
                occurrenceDateIso = anchorIso,
                isVirtualRecurrence = true,
                checklistDoneCount = occurrence.checklistDoneCount,
                checklistTotalCount = occurrence.checklistTotalCount
            )
        } else {
            val appt = sources.appointments.firstOrNull { it.id == occurrence.sourceId } ?: return null
            AgendaItem.AppointmentItem(
                appointment = appt,
                category = appt.categoryId?.let { categoryMap[it] },
                conflictTitles = occurrence.conflictTitles,
                date = occurrence.occurrenceDate,
                event = appt.eventId?.let { eventMap[it] },
                recurrenceId = appt.recurrenceId,
                occurrenceDateIso = appt.occurrenceDateIso,
                isVirtualRecurrence = false,
                checklistDoneCount = occurrence.checklistDoneCount,
                checklistTotalCount = occurrence.checklistTotalCount
            )
        }
    }

    fun toVirtualEventWithDetails(
        occurrence: AgendaOccurrence,
        sources: AgendaSources
    ): EventWithDetails? {
        if (occurrence.sourceType != AgendaSourceType.EVENT || !occurrence.isVirtualRecurrence) return null
        val rec = occurrence.recurrenceId?.let { recId ->
            sources.taskRecurrences.firstOrNull { it.id == recId }
        } ?: return null
        val anchorIso = occurrence.seriesOccurrenceDateIso ?: occurrence.occurrenceDateIso
        val ex = sources.recurrenceExceptions.firstOrNull {
            it.recurrenceId == rec.id && it.occurrenceDateIso == anchorIso
        }
        val isOverride = ex?.exceptionType == RecurrenceExceptionType.OVERRIDE
        val virtualEvent = EventEntity(
            id = RecurrenceEngine.virtualOccurrenceId(rec.id, anchorIso),
            name = occurrence.title,
            description = if (isOverride && ex?.overrideDescription != null) ex.overrideDescription else rec.description,
            categoryId = rec.categoryId,
            startAt = occurrence.startAt,
            endAt = occurrence.endAt ?: (occurrence.startAt + rec.durationMillis.coerceAtLeast(60_000L)),
            isAllDay = occurrence.isAllDay,
            officialLink = if (isOverride && ex?.overrideLink != null) ex.overrideLink else rec.officialLink,
            ticketLink = rec.ticketLink,
            locationName = if (isOverride && ex?.overrideLocation != null) ex.overrideLocation else rec.locationName,
            address = rec.address,
            city = rec.city,
            state = rec.state,
            notes = rec.notes,
            eventStatus = rec.eventStatus,
            ticketStatus = rec.ticketStatus,
            ticketPriceCents = rec.ticketPriceCents,
            ticketQuantity = rec.ticketQuantity,
            ticketFeesCents = rec.ticketFeesCents,
            ticketTotalCents = 0L,
            ticketPurchaseDate = null,
            ticketDueDate = null,
            paymentMethod = rec.paymentMethod,
            creditCardId = rec.creditCardId,
            installmentsCount = rec.installmentsCount,
            recurrenceId = rec.id,
            occurrenceDateIso = anchorIso,
            createdAt = rec.createdAt,
            updatedAt = rec.updatedAt
        )
        return EventWithDetails(
            event = virtualEvent,
            category = rec.categoryId?.let { catId -> sources.categories.firstOrNull { it.id == catId } },
            creditCard = rec.creditCardId?.let { cardId -> sources.creditCards.firstOrNull { it.id == cardId } },
            linkedTasks = emptyList(),
            linkedTransactions = emptyList(),
            checklistDoneCount = occurrence.checklistDoneCount,
            checklistTotalCount = occurrence.checklistTotalCount
        )
    }
}
