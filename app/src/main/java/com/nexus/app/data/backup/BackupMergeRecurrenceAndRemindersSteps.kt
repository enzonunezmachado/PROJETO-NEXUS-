package com.nexus.app.data.backup

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine

internal fun mergeTaskRecurrences(
    dtos: List<TaskRecurrenceBackupDto>,
    localItems: List<TaskRecurrenceEntity>,
    validProjectIds: Set<String>,
    validCategoryIds: Set<String>,
    validEventIds: Set<String>,
    validPersonalGoalIds: Set<String>,
    validCardIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<TaskRecurrenceEntity> {
    val table = "recurrences"
    val stats = TableStatsBuilder(table, "Séries recorrentes", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, TaskRecurrenceEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.title.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Série recorrente sem ID estável ou título."))
            return@forEach
        }
        val rawCard = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawCard != null && rawCard !in validCardIds) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Série recorrente referencia cartão inexistente ($rawCard)."))
            return@forEach
        }
        val rawProj = dto.projectId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedProj = rawProj?.takeIf { it in validProjectIds }
        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val rawEvent = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedEvent = rawEvent?.takeIf { it in validEventIds }
        val rawGoal = dto.goalId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedGoal = rawGoal?.takeIf { it in validPersonalGoalIds }
        val sanitizedRef = (rawProj != null && resolvedProj == null) ||
            (rawCat != null && resolvedCat == null) ||
            (rawEvent != null && resolvedEvent == null) ||
            (rawGoal != null && resolvedGoal == null)

        val candidate = TaskRecurrenceEntity(
            id = id,
            title = dto.title.trim(),
            description = dto.description,
            projectId = resolvedProj,
            categoryId = resolvedCat,
            eventId = resolvedEvent,
            goalId = resolvedGoal,
            priority = TaskPriority.fromStringOrDefault(dto.priority),
            notes = dto.notes,
            hasDueTime = dto.hasDueTime,
            dueTimeMinutesOfDay = dto.dueTimeMinutesOfDay?.coerceIn(0, 23 * 60 + 59),
            reminderMinutesBefore = dto.reminderMinutesBefore?.coerceAtLeast(-1),
            frequency = TaskRecurrenceFrequency.fromStringOrDefault(dto.frequency),
            customIntervalDays = dto.customIntervalDays.coerceAtLeast(1),
            weekdaysMask = dto.weekdaysMask,
            startDateIso = dto.startDateIso.ifBlank { DateTimeUtils.todayLocalDate().toString() },
            endDateIso = dto.endDateIso?.takeIf { it.isNotBlank() },
            maxOccurrences = dto.maxOccurrences?.takeIf { it > 0 },
            isActive = dto.isActive,
            domain = RecurrenceDomain.fromStringOrDefault(dto.domain),
            isAllDay = dto.isAllDay,
            durationMillis = dto.durationMillis.coerceAtLeast(60_000L),
            location = dto.location,
            link = dto.link,
            officialLink = dto.officialLink,
            ticketLink = dto.ticketLink,
            locationName = dto.locationName,
            address = dto.address,
            city = dto.city,
            state = dto.state,
            eventStatus = EventLifecycleStatus.fromStringOrDefault(dto.eventStatus),
            ticketStatus = TicketStatus.fromStringOrDefault(dto.ticketStatus),
            ticketPriceCents = dto.ticketPriceCents,
            ticketQuantity = dto.ticketQuantity.coerceAtLeast(1),
            ticketFeesCents = dto.ticketFeesCents,
            paymentMethod = PaymentMethod.fromStringOrDefault(dto.paymentMethod),
            creditCardId = rawCard,
            installmentsCount = dto.installmentsCount.coerceAtLeast(1),
            templateSubtasksJson = dto.templateSubtasksJson.ifBlank { "[]" },
            checklistTemplateVersion = dto.checklistTemplateVersion.coerceAtLeast(1),
            templateHistoryJson = dto.templateHistoryJson.ifBlank { "[]" },
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Série recorrente já existe com dados diferentes; mantida local."))
            }
            return@forEach
        }
        if (id in accepted) {
            stats.alreadyExisting++
            return@forEach
        }
        accepted[id] = candidate
        stats.newRecords++
        stats.inserted++
        if (sanitizedRef) {
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Referência opcional de série recorrente não encontrada; removida."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeRecurrenceExceptions(
    dtos: List<RecurrenceExceptionBackupDto>,
    localItems: List<RecurrenceExceptionEntity>,
    validRecurrenceIds: Set<String>,
    validTaskIds: Set<String>,
    validAppointmentIds: Set<String>,
    validEventIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<RecurrenceExceptionEntity> {
    val table = "recurrence_exceptions"
    val stats = TableStatsBuilder(table, "Exceções de recorrência", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localByNaturalKey = localItems.associateBy { it.recurrenceId to it.occurrenceDateIso }
    val accepted = mutableMapOf<String, RecurrenceExceptionEntity>()
    val acceptedKeys = mutableSetOf<Pair<String, String>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val recId = dto.recurrenceId.trim()
        val occIso = dto.occurrenceDateIso.trim()
        if (id.isEmpty() || recId.isEmpty() || occIso.isEmpty() || recId !in validRecurrenceIds) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Exceção de recorrência órfã ou inválida (série $recId inexistente)."))
            return@forEach
        }
        val rawTask = dto.taskId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedTask = rawTask?.takeIf { it in validTaskIds }
        val rawAppt = dto.appointmentId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedAppt = rawAppt?.takeIf { it in validAppointmentIds }
        val rawEvent = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedEvent = rawEvent?.takeIf { it in validEventIds }
        val sanitizedRef = (rawTask != null && resolvedTask == null) ||
            (rawAppt != null && resolvedAppt == null) ||
            (rawEvent != null && resolvedEvent == null)

        val candidate = RecurrenceExceptionEntity(
            id = id,
            recurrenceId = recId,
            occurrenceDateIso = occIso,
            exceptionType = RecurrenceExceptionType.fromStringOrDefault(dto.exceptionType),
            overrideTitle = dto.overrideTitle,
            overrideDueAt = dto.overrideDueAt,
            overrideEndAt = dto.overrideEndAt,
            overrideDescription = dto.overrideDescription,
            overrideLocation = dto.overrideLocation,
            overrideLink = dto.overrideLink,
            overrideIsAllDay = dto.overrideIsAllDay,
            taskId = resolvedTask,
            appointmentId = resolvedAppt,
            eventId = resolvedEvent,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Exceção de recorrência já existe com diferenças; mantida local."))
            }
            return@forEach
        }
        val colliding = localByNaturalKey[recId to occIso]
        if (colliding != null) {
            seenLocal.add(colliding.id)
            stats.conflicts++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Exceção para $recId em $occIso já existe sob outro ID; mantida local."))
            return@forEach
        }
        if (id in accepted || (recId to occIso) in acceptedKeys) {
            stats.alreadyExisting++
            return@forEach
        }
        accepted[id] = candidate
        acceptedKeys.add(recId to occIso)
        stats.newRecords++
        stats.inserted++
        if (sanitizedRef) {
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Entidade vinculada à exceção não encontrada; vínculo opcional removido."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeReminders(
    dtos: List<ReminderBackupDto>,
    localItems: List<ReminderEntity>,
    validTaskIds: Set<String>,
    validAppointmentIds: Set<String>,
    validEventIds: Set<String>,
    validTransactionIds: Set<String>,
    validStatementIds: Set<String>,
    validRecurrenceIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<ReminderEntity> {
    val table = "reminders"
    val stats = TableStatsBuilder(table, "Lembretes", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localBySourceKey = localItems.associateBy { Triple(it.sourceType, it.sourceId, it.category) }
    val accepted = mutableMapOf<String, ReminderEntity>()
    val acceptedSourceKeys = mutableSetOf<Triple<ReminderSourceType, String, ReminderCategory>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val sourceId = dto.sourceId.trim()
        if (id.isEmpty() || sourceId.isEmpty() || dto.title.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Lembrete sem ID estável, título ou origem."))
            return@forEach
        }
        val sourceType = ReminderSourceType.fromStringOrDefault(dto.sourceType)
        val virtualRecId = RecurrenceEngine.parseVirtualOccurrenceId(sourceId)?.first
        val sourceExists = when (sourceType) {
            ReminderSourceType.TASK -> sourceId in validTaskIds ||
                (virtualRecId != null && virtualRecId in validRecurrenceIds)
            ReminderSourceType.APPOINTMENT -> sourceId in validAppointmentIds ||
                (virtualRecId != null && virtualRecId in validRecurrenceIds)
            ReminderSourceType.EVENT -> sourceId in validEventIds ||
                (virtualRecId != null && virtualRecId in validRecurrenceIds)
            ReminderSourceType.TRANSACTION -> sourceId in validTransactionIds
            ReminderSourceType.STATEMENT -> sourceId in validStatementIds
            ReminderSourceType.ROUTINE_MORNING,
            ReminderSourceType.ROUTINE_NIGHT -> true
        }
        if (!sourceExists) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Lembrete órfão: origem ${sourceType.name} ($sourceId) não existe."))
            return@forEach
        }

        val category = ReminderCategory.fromStringOrDefault(dto.category)
        val candidate = ReminderEntity(
            id = id,
            sourceType = sourceType,
            sourceId = sourceId,
            category = category,
            title = dto.title,
            message = dto.message,
            triggerAt = if (dto.triggerAt > 0L) dto.triggerAt else now,
            originalDueAt = dto.originalDueAt,
            minutesBefore = dto.minutesBefore.coerceAtLeast(0),
            channelId = dto.channelId.ifBlank { "nexus_schedule" },
            status = if (dto.minutesBefore < 0) {
                ReminderStatus.CANCELLED
            } else {
                ReminderStatus.fromStringOrDefault(dto.status)
            },
            snoozedUntil = dto.snoozedUntil,
            isExactScheduled = dto.isExactScheduled,
            firedAt = dto.firedAt,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Lembrete já existe com horário/status diferente; mantido local."))
            }
            return@forEach
        }

        val sourceKey = Triple(sourceType, sourceId, category)
        val colliding = localBySourceKey[sourceKey]
        if (colliding != null) {
            seenLocal.add(colliding.id)
            stats.conflicts++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Lembrete para mesma origem ($sourceType/$sourceId) já existe localmente; mantido local."))
            return@forEach
        }
        if (id in accepted || sourceKey in acceptedSourceKeys) {
            stats.alreadyExisting++
            return@forEach
        }
        accepted[id] = candidate
        acceptedSourceKeys.add(sourceKey)
        stats.newRecords++
        stats.inserted++
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}
