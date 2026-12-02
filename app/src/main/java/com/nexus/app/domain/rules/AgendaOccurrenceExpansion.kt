package com.nexus.app.domain.rules

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TransactionType
import java.time.LocalDate

internal fun expandAgendaOccurrences(
    window: DateRange,
    sources: AgendaSources,
    filters: AgendaFilters,
    today: LocalDate,
    nowEpoch: Long
): List<AgendaOccurrence> {
    val categoryMap = sources.categories.associateBy { it.id }
    val projectMap = sources.projects.associateBy { it.id }
    val eventMap = sources.events.associateBy { it.id }
    val cardMap = sources.creditCards.associateBy { it.id }
    val conflictMap = AgendaEngine.computeAppointmentConflicts(
        appointments = sources.appointments,
        taskRecurrences = sources.taskRecurrences,
        recurrenceExceptions = sources.recurrenceExceptions,
        window = window
    )
    val startOfToday = DateTimeUtils.startOfDayEpoch(today)
    val txByStatement = sources.transactions.groupBy { it.statementId }
    val txByEvent = sources.transactions.groupBy { it.eventId }

    val occurrences = mutableListOf<AgendaOccurrence>()

    if (filters.kindFilter == null || filters.kindFilter == AgendaOccurrenceKind.APPOINTMENT) {
        appendAppointmentOccurrences(window, sources, categoryMap, eventMap, conflictMap, occurrences)
    }
    if (filters.kindFilter == null || filters.kindFilter == AgendaOccurrenceKind.TASK) {
        appendTaskOccurrences(window, sources, categoryMap, projectMap, eventMap, today, nowEpoch, occurrences)
    }
    if (filters.kindFilter == null || filters.kindFilter == AgendaOccurrenceKind.EVENT) {
        appendEventOccurrences(window, sources, categoryMap, txByEvent, occurrences)
    }
    if (filters.kindFilter == null || filters.kindFilter == AgendaOccurrenceKind.FINANCE) {
        appendFinanceOccurrences(window, sources, filters, categoryMap, cardMap, txByStatement, today, startOfToday, occurrences)
    }
    if (filters.kindFilter == null || filters.kindFilter == AgendaOccurrenceKind.PROJECT) {
        appendProjectOccurrences(window, sources, today, occurrences)
    }

    val cleanQuery = filters.searchQuery.trim().lowercase()
    return occurrences
        .filter { occ ->
            val matchesCategory = filters.categoryId == null || occ.categoryId == filters.categoryId
            val matchesQuery = cleanQuery.isEmpty() ||
                occ.title.lowercase().contains(cleanQuery) ||
                occ.subtitle.lowercase().contains(cleanQuery) ||
                occ.searchableText.contains(cleanQuery)
            matchesCategory && matchesQuery
        }
        .sortedWith(
            compareBy<AgendaOccurrence> { it.occurrenceDateIso }
                .thenByDescending { it.kind == AgendaOccurrenceKind.EVENT && it.isAllDay }
                .thenByDescending { it.isAllDay }
                .thenBy { it.sortEpochMillis }
                .thenBy { it.title }
        )
}

private fun appendAppointmentOccurrences(
    window: DateRange,
    sources: AgendaSources,
    categoryMap: Map<String, CategoryEntity>,
    eventMap: Map<String, EventEntity>,
    conflictMap: Map<String, List<String>>,
    occurrences: MutableList<AgendaOccurrence>
) {
    sources.appointments.forEach { appt ->
        val spanStart = DateTimeUtils.toLocalDate(appt.startAt)
        val spanEnd = maxOf(spanStart, DateTimeUtils.toLocalDate(appt.endAt))
        val iterStart = maxOf(spanStart, window.startInclusive)
        val iterEnd = minOf(spanEnd, window.endInclusive)
        if (!iterStart.isAfter(iterEnd)) {
            val cat = appt.categoryId?.let { categoryMap[it] }
            val conflicts = conflictMap[appt.id].orEmpty()
            val linkedEvent = appt.eventId?.let { eventMap[it] }
            val timeLabel = if (appt.isAllDay || spanStart != spanEnd) {
                "Dia inteiro"
            } else {
                "${DateTimeUtils.formatTime(appt.startAt)}–${DateTimeUtils.formatTime(appt.endAt)}"
            }
            val subtitle = buildList {
                add(timeLabel)
                cat?.let { add(it.name) }
                if (appt.location.isNotBlank()) add(appt.location)
                linkedEvent?.let { add("Evento: ${it.name}") }
            }.joinToString(" · ")
            val searchText = listOfNotNull(
                appt.title, appt.description, appt.location, cat?.name, linkedEvent?.name
            ).joinToString(" ").lowercase()

            val apptChecklistCounts = sources.checklistCountsByAppointmentId[appt.id] ?: (0 to 0)
            var day = iterStart
            while (!day.isAfter(iterEnd)) {
                occurrences += AgendaOccurrence(
                    sourceType = AgendaSourceType.APPOINTMENT,
                    sourceId = appt.id,
                    occurrenceDateIso = day.toString(),
                    startAt = appt.startAt,
                    endAt = appt.endAt,
                    isAllDay = appt.isAllDay || spanStart != spanEnd,
                    spanStartDateIso = spanStart.toString(),
                    spanEndDateIso = spanEnd.toString(),
                    title = appt.title,
                    subtitle = subtitle,
                    status = if (conflicts.isNotEmpty()) "CONFLICT" else "SCHEDULED",
                    kind = AgendaOccurrenceKind.APPOINTMENT,
                    categoryId = appt.categoryId,
                    colorHex = cat?.colorHex,
                    isOverdue = false,
                    isDoneOrSettled = false,
                    hasConflict = conflicts.isNotEmpty(),
                    conflictTitles = conflicts,
                    sortEpochMillis = appt.startAt,
                    searchableText = searchText,
                    recurrenceId = appt.recurrenceId,
                    seriesOccurrenceDateIso = appt.occurrenceDateIso ?: spanStart.toString(),
                    isVirtualRecurrence = false,
                    checklistDoneCount = apptChecklistCounts.first,
                    checklistTotalCount = apptChecklistCounts.second
                )
                day = day.plusDays(1)
            }
        }
    }

    if (sources.taskRecurrences.isNotEmpty()) {
        val virtualAppointments = RecurrenceEngine.projectVirtualAppointments(
            window = window,
            recurrences = sources.taskRecurrences,
            exceptions = sources.recurrenceExceptions,
            materializedAppointments = sources.appointments
        )
        virtualAppointments.forEach { projOcc ->
            val rec = projOcc.recurrence
            val spanStart = DateTimeUtils.toLocalDate(projOcc.startAt)
            val spanEnd = maxOf(spanStart, DateTimeUtils.toLocalDate(projOcc.endAt))
            val iterStart = maxOf(spanStart, window.startInclusive)
            val iterEnd = minOf(spanEnd, window.endInclusive)
            if (!iterStart.isAfter(iterEnd)) {
                val cat = rec.categoryId?.let { categoryMap[it] }
                val conflicts = conflictMap[AgendaEngine.virtualAppointmentConflictKey(rec.id, projOcc.occurrenceDateIso)].orEmpty()
                val linkedEvent = rec.eventId?.let { eventMap[it] }
                val allDayOcc = projOcc.isAllDay || spanStart != spanEnd
                val timeLabel = if (allDayOcc) {
                    "Dia inteiro"
                } else {
                    "${DateTimeUtils.formatTime(projOcc.startAt)}–${DateTimeUtils.formatTime(projOcc.endAt)}"
                }
                val subtitle = buildList {
                    add(timeLabel)
                    add("Recorrente (${rec.frequency.label})")
                    cat?.let { add(it.name) }
                    if (projOcc.effectiveLocation.isNotBlank()) add(projOcc.effectiveLocation)
                    linkedEvent?.let { add("Evento: ${it.name}") }
                }.joinToString(" · ")
                val searchText = listOfNotNull(
                    projOcc.effectiveTitle, projOcc.effectiveDescription, projOcc.effectiveLocation, cat?.name, linkedEvent?.name
                ).joinToString(" ").lowercase()

                val virtualTemplateTotal = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(
                    recurrence = rec,
                    occurrenceDateIso = projOcc.occurrenceDateIso
                ).second.size
                var day = iterStart
                while (!day.isAfter(iterEnd)) {
                    occurrences += AgendaOccurrence(
                        sourceType = AgendaSourceType.APPOINTMENT,
                        sourceId = rec.id,
                        occurrenceDateIso = day.toString(),
                        startAt = projOcc.startAt,
                        endAt = projOcc.endAt,
                        isAllDay = allDayOcc,
                        spanStartDateIso = spanStart.toString(),
                        spanEndDateIso = spanEnd.toString(),
                        title = projOcc.effectiveTitle,
                        subtitle = subtitle,
                        status = if (conflicts.isNotEmpty()) "CONFLICT" else "SCHEDULED",
                        kind = AgendaOccurrenceKind.APPOINTMENT,
                        categoryId = rec.categoryId,
                        colorHex = cat?.colorHex,
                        isOverdue = false,
                        isDoneOrSettled = false,
                        hasConflict = conflicts.isNotEmpty(),
                        conflictTitles = conflicts,
                        sortEpochMillis = projOcc.startAt,
                        searchableText = searchText,
                        recurrenceId = rec.id,
                        seriesOccurrenceDateIso = projOcc.occurrenceDateIso,
                        isVirtualRecurrence = true,
                        checklistDoneCount = 0,
                        checklistTotalCount = virtualTemplateTotal
                    )
                    day = day.plusDays(1)
                }
            }
        }
    }
}

private fun appendTaskOccurrences(
    window: DateRange,
    sources: AgendaSources,
    categoryMap: Map<String, CategoryEntity>,
    projectMap: Map<String, ProjectEntity>,
    eventMap: Map<String, EventEntity>,
    today: LocalDate,
    nowEpoch: Long,
    occurrences: MutableList<AgendaOccurrence>
) {
    sources.tasks.forEach { task ->
        val due = task.dueAt ?: return@forEach
        val dueDate = DateTimeUtils.toLocalDate(due)
        if (dueDate !in window) return@forEach

        val cat = task.categoryId?.let { categoryMap[it] }
        val proj = task.projectId?.let { projectMap[it] }
        val linkedEv = task.eventId?.let { eventMap[it] }
        val overdue = AgendaEngine.isTaskOverdue(task, nowEpoch, today)
        val done = task.status == TaskStatus.COMPLETED || task.status == TaskStatus.CANCELLED
        val whenLabel = if (task.hasDueTime) DateTimeUtils.formatTime(due) else DateTimeUtils.formatDate(due)
        val subtitle = buildList {
            add(whenLabel)
            add(task.status.label)
            proj?.let { add(it.name) }
            linkedEv?.let { add("Evento: ${it.name}") }
        }.joinToString(" · ")
        val searchText = listOfNotNull(
            task.title, task.description, task.notes, cat?.name, proj?.name, linkedEv?.name
        ).joinToString(" ").lowercase()

        occurrences += AgendaOccurrence(
            sourceType = AgendaSourceType.TASK,
            sourceId = task.id,
            occurrenceDateIso = dueDate.toString(),
            startAt = due,
            endAt = null,
            isAllDay = !task.hasDueTime,
            spanStartDateIso = dueDate.toString(),
            spanEndDateIso = dueDate.toString(),
            title = task.title,
            subtitle = subtitle,
            status = task.status.name,
            kind = AgendaOccurrenceKind.TASK,
            categoryId = task.categoryId,
            colorHex = cat?.colorHex,
            isOverdue = overdue,
            isDoneOrSettled = done,
            sortEpochMillis = due,
            searchableText = searchText,
            recurrenceId = task.recurrenceId,
            isVirtualRecurrence = false
        )
    }

    if (sources.taskRecurrences.isNotEmpty()) {
        val virtualProjections = RecurrenceEngine.projectVirtualOccurrences(
            window = window,
            recurrences = sources.taskRecurrences,
            exceptions = sources.recurrenceExceptions,
            materializedTasks = sources.tasks
        )
        virtualProjections.forEach { projOcc ->
            val rec = projOcc.recurrence
            val cat = rec.categoryId?.let { categoryMap[it] }
            val proj = rec.projectId?.let { projectMap[it] }
            val linkedEv = rec.eventId?.let { eventMap[it] }
            val whenLabel = if (projOcc.hasDueTime) {
                DateTimeUtils.formatTime(projOcc.dueAtEpoch)
            } else {
                DateTimeUtils.formatDate(projOcc.dueAtEpoch)
            }
            val subtitle = buildList {
                add(whenLabel)
                add("Recorrente (${rec.frequency.label})")
                proj?.let { add(it.name) }
                linkedEv?.let { add("Evento: ${it.name}") }
            }.joinToString(" · ")
            val searchText = listOfNotNull(
                projOcc.effectiveTitle, rec.description, rec.notes, cat?.name, proj?.name, linkedEv?.name
            ).joinToString(" ").lowercase()

            occurrences += AgendaOccurrence(
                sourceType = AgendaSourceType.TASK,
                sourceId = rec.id,
                occurrenceDateIso = projOcc.occurrenceDate.toString(),
                startAt = projOcc.dueAtEpoch,
                endAt = null,
                isAllDay = !projOcc.hasDueTime,
                spanStartDateIso = projOcc.occurrenceDate.toString(),
                spanEndDateIso = projOcc.occurrenceDate.toString(),
                title = projOcc.effectiveTitle,
                subtitle = subtitle,
                status = TaskStatus.NOT_STARTED.name,
                kind = AgendaOccurrenceKind.TASK,
                categoryId = rec.categoryId,
                colorHex = cat?.colorHex,
                isOverdue = false,
                isDoneOrSettled = false,
                sortEpochMillis = projOcc.dueAtEpoch,
                searchableText = searchText,
                recurrenceId = rec.id,
                isVirtualRecurrence = true
            )
        }
    }
}

private fun appendEventOccurrences(
    window: DateRange,
    sources: AgendaSources,
    categoryMap: Map<String, CategoryEntity>,
    txByEvent: Map<String?, List<TransactionEntity>>,
    occurrences: MutableList<AgendaOccurrence>
) {
    sources.events.forEach { ev ->
        val spanStart = DateTimeUtils.toLocalDate(ev.startAt)
        val spanEnd = maxOf(spanStart, DateTimeUtils.toLocalDate(ev.endAt))
        val iterStart = maxOf(spanStart, window.startInclusive)
        val iterEnd = minOf(spanEnd, window.endInclusive)
        if (!iterStart.isAfter(iterEnd)) {
            val cat = ev.categoryId?.let { categoryMap[it] }
            val isMultiDay = spanStart != spanEnd
            val allDayOccurrence = ev.isAllDay || isMultiDay
            val totalCostCents = txByEvent[ev.id].orEmpty()
                .filter { it.type == TransactionType.EXPENSE && it.status != FinancialStatus.CANCELLED }
                .sumOf { it.amountCents }
            val timeLabel = when {
                isMultiDay -> "${DateTimeUtils.formatDayMonth(spanStart)} – ${DateTimeUtils.formatDayMonth(spanEnd)} · Dia inteiro"
                ev.isAllDay -> "Dia inteiro"
                else -> "${DateTimeUtils.formatTime(ev.startAt)}–${DateTimeUtils.formatTime(ev.endAt)}"
            }
            val subtitle = buildList {
                add(timeLabel)
                add("Ingresso: ${ev.ticketStatus.label}")
                if (ev.locationName.isNotBlank()) add(ev.locationName)
                if (totalCostCents > 0L) add(DateTimeUtils.formatBrl(totalCostCents))
            }.joinToString(" · ")
            val searchText = listOfNotNull(
                ev.name, ev.description, ev.locationName, ev.city, cat?.name
            ).joinToString(" ").lowercase()

            val evChecklistCounts = sources.checklistCountsByEventId[ev.id] ?: (0 to 0)
            var day = iterStart
            while (!day.isAfter(iterEnd)) {
                occurrences += AgendaOccurrence(
                    sourceType = AgendaSourceType.EVENT,
                    sourceId = ev.id,
                    occurrenceDateIso = day.toString(),
                    startAt = ev.startAt,
                    endAt = ev.endAt,
                    isAllDay = allDayOccurrence,
                    spanStartDateIso = spanStart.toString(),
                    spanEndDateIso = spanEnd.toString(),
                    title = ev.name,
                    subtitle = subtitle,
                    status = ev.eventStatus.name,
                    kind = AgendaOccurrenceKind.EVENT,
                    categoryId = ev.categoryId,
                    colorHex = cat?.colorHex,
                    isOverdue = false,
                    isDoneOrSettled = ev.eventStatus.name == "ATTENDED" || ev.eventStatus.name == "CANCELLED",
                    amountCents = totalCostCents.takeIf { it > 0L },
                    sortEpochMillis = ev.startAt,
                    searchableText = searchText,
                    recurrenceId = ev.recurrenceId,
                    seriesOccurrenceDateIso = ev.occurrenceDateIso ?: spanStart.toString(),
                    isVirtualRecurrence = false,
                    checklistDoneCount = evChecklistCounts.first,
                    checklistTotalCount = evChecklistCounts.second
                )
                day = day.plusDays(1)
            }
        }
    }

    if (sources.taskRecurrences.isNotEmpty()) {
        val virtualEvents = RecurrenceEngine.projectVirtualEvents(
            window = window,
            recurrences = sources.taskRecurrences,
            exceptions = sources.recurrenceExceptions,
            materializedEvents = sources.events
        )
        virtualEvents.forEach { projOcc ->
            val rec = projOcc.recurrence
            val spanStart = DateTimeUtils.toLocalDate(projOcc.startAt)
            val spanEnd = maxOf(spanStart, DateTimeUtils.toLocalDate(projOcc.endAt))
            val iterStart = maxOf(spanStart, window.startInclusive)
            val iterEnd = minOf(spanEnd, window.endInclusive)
            if (!iterStart.isAfter(iterEnd)) {
                val cat = rec.categoryId?.let { categoryMap[it] }
                val isMultiDay = spanStart != spanEnd
                val allDayOccurrence = projOcc.isAllDay || isMultiDay
                val timeLabel = when {
                    isMultiDay -> "${DateTimeUtils.formatDayMonth(spanStart)} – ${DateTimeUtils.formatDayMonth(spanEnd)} · Dia inteiro"
                    projOcc.isAllDay -> "Dia inteiro"
                    else -> "${DateTimeUtils.formatTime(projOcc.startAt)}–${DateTimeUtils.formatTime(projOcc.endAt)}"
                }
                val subtitle = buildList {
                    add(timeLabel)
                    add("Recorrente (${rec.frequency.label})")
                    add("Ingresso: ${rec.ticketStatus.label}")
                    if (projOcc.effectiveLocationName.isNotBlank()) add(projOcc.effectiveLocationName)
                }.joinToString(" · ")
                val searchText = listOfNotNull(
                    projOcc.effectiveTitle, projOcc.effectiveDescription, projOcc.effectiveLocationName, projOcc.effectiveCity, cat?.name
                ).joinToString(" ").lowercase()

                val virtualTemplateTotal = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(
                    recurrence = rec,
                    occurrenceDateIso = projOcc.occurrenceDateIso
                ).second.size
                var day = iterStart
                while (!day.isAfter(iterEnd)) {
                    occurrences += AgendaOccurrence(
                        sourceType = AgendaSourceType.EVENT,
                        sourceId = rec.id,
                        occurrenceDateIso = day.toString(),
                        startAt = projOcc.startAt,
                        endAt = projOcc.endAt,
                        isAllDay = allDayOccurrence,
                        spanStartDateIso = spanStart.toString(),
                        spanEndDateIso = spanEnd.toString(),
                        title = projOcc.effectiveTitle,
                        subtitle = subtitle,
                        status = rec.eventStatus.name,
                        kind = AgendaOccurrenceKind.EVENT,
                        categoryId = rec.categoryId,
                        colorHex = cat?.colorHex,
                        isOverdue = false,
                        isDoneOrSettled = rec.eventStatus.name == "ATTENDED" || rec.eventStatus.name == "CANCELLED",
                        amountCents = null,
                        sortEpochMillis = projOcc.startAt,
                        searchableText = searchText,
                        recurrenceId = rec.id,
                        seriesOccurrenceDateIso = projOcc.occurrenceDateIso,
                        isVirtualRecurrence = true,
                        checklistDoneCount = 0,
                        checklistTotalCount = virtualTemplateTotal
                    )
                    day = day.plusDays(1)
                }
            }
        }
    }
}

private fun appendFinanceOccurrences(
    window: DateRange,
    sources: AgendaSources,
    filters: AgendaFilters,
    categoryMap: Map<String, CategoryEntity>,
    cardMap: Map<String, CreditCardEntity>,
    txByStatement: Map<String?, List<TransactionEntity>>,
    today: LocalDate,
    startOfToday: Long,
    occurrences: MutableList<AgendaOccurrence>
) {
    sources.transactions.forEach { rawTx ->
        if (rawTx.statementId != null) return@forEach
        val due = rawTx.dueAt ?: return@forEach
        val effTx = FinanceRules.effectiveTransactionStatus(rawTx, today)
        if (effTx.status == FinancialStatus.CANCELLED) return@forEach
        if (!filters.showPaid && effTx.status == FinancialStatus.SETTLED) return@forEach

        val dueDate = DateTimeUtils.toLocalDate(due)
        if (dueDate !in window) return@forEach

        val cat = effTx.categoryId?.let { categoryMap[it] }
        val isOverdue = effTx.status == FinancialStatus.OVERDUE
        val isSettled = effTx.status == FinancialStatus.SETTLED
        val subtitle = buildList {
            add(effTx.type.label)
            add(effTx.status.label)
            add(DateTimeUtils.formatDate(due))
            cat?.let { add(it.name) }
        }.joinToString(" · ")
        val searchText = listOfNotNull(effTx.description, effTx.notes, cat?.name).joinToString(" ").lowercase()

        occurrences += AgendaOccurrence(
            sourceType = AgendaSourceType.TRANSACTION,
            sourceId = effTx.id,
            occurrenceDateIso = dueDate.toString(),
            startAt = due,
            endAt = null,
            isAllDay = true,
            spanStartDateIso = dueDate.toString(),
            spanEndDateIso = dueDate.toString(),
            title = effTx.description,
            subtitle = subtitle,
            status = effTx.status.name,
            kind = AgendaOccurrenceKind.FINANCE,
            categoryId = effTx.categoryId,
            colorHex = cat?.colorHex,
            isOverdue = isOverdue,
            isDoneOrSettled = isSettled,
            amountCents = effTx.amountCents,
            isIncome = effTx.type == TransactionType.INCOME,
            sortEpochMillis = due,
            searchableText = searchText
        )
    }

    sources.statements.forEach { rawStmt ->
        val effStatus = if (rawStmt.status != StatementStatus.PAID && rawStmt.dueAt < startOfToday) {
            StatementStatus.OVERDUE
        } else {
            rawStmt.status
        }
        if (!filters.showPaid && effStatus == StatementStatus.PAID) return@forEach

        val card = cardMap[rawStmt.creditCardId] ?: return@forEach
        val totalCents = txByStatement[rawStmt.id].orEmpty()
            .filter { it.type == TransactionType.EXPENSE && it.status != FinancialStatus.CANCELLED }
            .sumOf { it.amountCents }
        if (totalCents <= 0L) return@forEach

        val dueDate = DateTimeUtils.toLocalDate(rawStmt.dueAt)
        if (dueDate !in window) return@forEach

        val title = "Fatura ${card.name} (${rawStmt.yearMonth})"
        val subtitle = "Vencimento ${DateTimeUtils.formatDate(rawStmt.dueAt)} · ${effStatus.label}"
        val searchText = "$title ${card.institution}".lowercase()

        occurrences += AgendaOccurrence(
            sourceType = AgendaSourceType.STATEMENT,
            sourceId = rawStmt.id,
            occurrenceDateIso = dueDate.toString(),
            startAt = rawStmt.dueAt,
            endAt = null,
            isAllDay = true,
            spanStartDateIso = dueDate.toString(),
            spanEndDateIso = dueDate.toString(),
            title = title,
            subtitle = subtitle,
            status = effStatus.name,
            kind = AgendaOccurrenceKind.FINANCE,
            categoryId = null,
            colorHex = null,
            isOverdue = effStatus == StatementStatus.OVERDUE,
            isDoneOrSettled = effStatus == StatementStatus.PAID,
            amountCents = totalCents,
            isIncome = false,
            sortEpochMillis = rawStmt.dueAt,
            searchableText = searchText
        )
    }
}

private fun appendProjectOccurrences(
    window: DateRange,
    sources: AgendaSources,
    today: LocalDate,
    occurrences: MutableList<AgendaOccurrence>
) {
    sources.projects.forEach { proj ->
        val deadline = proj.deadlineAt ?: return@forEach
        if (proj.status == ProjectStatus.COMPLETED || proj.status == ProjectStatus.ARCHIVED) {
            return@forEach
        }
        val dueDate = DateTimeUtils.toLocalDate(deadline)
        if (dueDate !in window) return@forEach

        val overdue = dueDate.isBefore(today)
        val subtitle = "Prazo de projeto · ${proj.status.label} · ${DateTimeUtils.formatDate(dueDate)}"
        val searchText = "${proj.name} ${proj.description}".lowercase()

        occurrences += AgendaOccurrence(
            sourceType = AgendaSourceType.PROJECT,
            sourceId = proj.id,
            occurrenceDateIso = dueDate.toString(),
            startAt = deadline,
            endAt = null,
            isAllDay = true,
            spanStartDateIso = dueDate.toString(),
            spanEndDateIso = dueDate.toString(),
            title = proj.name,
            subtitle = subtitle,
            status = proj.status.name,
            kind = AgendaOccurrenceKind.PROJECT,
            categoryId = null,
            colorHex = null,
            isOverdue = overdue,
            isDoneOrSettled = false,
            sortEpochMillis = deadline,
            searchableText = searchText
        )
    }
}
