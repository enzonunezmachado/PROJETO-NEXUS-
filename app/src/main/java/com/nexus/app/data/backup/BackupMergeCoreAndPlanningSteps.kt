package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.GoalProgressLogEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TicketStatus

internal fun mergePersonalGoals(
    dtos: List<PersonalGoalBackupDto>,
    localItems: List<PersonalGoalEntity>,
    validCategoryIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<PersonalGoalEntity> {
    val table = "personal_goals"
    val stats = TableStatsBuilder(table, "Objetivos pessoais", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, PersonalGoalEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.title.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Objetivo sem ID estável ou título."))
            return@forEach
        }
        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val sanitizedRef = rawCat != null && resolvedCat == null

        val candidate = PersonalGoalEntity(
            id = id,
            title = dto.title.trim(),
            description = dto.description,
            categoryId = resolvedCat,
            targetDateAt = dto.targetDateAt,
            status = GoalStatus.fromStringOrDefault(dto.status),
            progressMode = GoalProgressMode.fromStringOrDefault(dto.progressMode),
            manualProgressPercent = dto.manualProgressPercent.coerceIn(0, 100),
            completedAt = dto.completedAt,
            notes = dto.notes,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Objetivo já existente com alterações locais; mantido local."))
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Categoria ($rawCat) ausente; vínculo opcional removido."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeProjects(
    dtos: List<ProjectBackupDto>,
    localItems: List<ProjectEntity>,
    validPersonalGoalIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<ProjectEntity> {
    val table = "projects"
    val stats = TableStatsBuilder(table, "Projetos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, ProjectEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.name.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Projeto sem ID estável ou nome."))
            return@forEach
        }
        val rawGoal = dto.goalId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedGoal = rawGoal?.takeIf { it in validPersonalGoalIds }
        val sanitizedRef = rawGoal != null && resolvedGoal == null

        val candidate = ProjectEntity(
            id = id,
            name = dto.name.trim(),
            description = dto.description,
            deadlineAt = dto.deadlineAt,
            status = ProjectStatus.fromStringOrDefault(dto.status),
            priority = TaskPriority.fromStringOrDefault(dto.priority),
            goalId = resolvedGoal,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Projeto já existe com dados diferentes; mantido local."))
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Objetivo ($rawGoal) ausente; vínculo opcional removido."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun createEventMergeState(
    totalDtosCount: Int,
    localItems: List<EventEntity>
): EventMergeState = EventMergeState(
    stats = TableStatsBuilder("events", "Eventos", totalDtosCount),
    localById = localItems.associateBy { it.id },
    localByRecurrenceOccurrence = localItems
        .filter { it.recurrenceId != null && it.occurrenceDateIso != null }
        .associateBy { it.recurrenceId!! to it.occurrenceDateIso!! }
)

internal fun mergeEventDtosIntoState(
    state: EventMergeState,
    dtos: List<EventBackupDto>,
    validCategoryIds: Set<String>,
    validCardIds: Set<String>,
    validRecurrenceIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>
) {
    val table = "events"
    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.name.isBlank()) {
            state.stats.invalid++
            state.stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Evento sem ID estável ou nome."))
            return@forEach
        }
        val rawCard = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawCard != null && rawCard !in validCardIds) {
            if (id in state.localById) state.seenLocal.add(id)
            state.stats.invalid++
            state.stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Evento referencia cartão de crédito inexistente ($rawCard)."))
            return@forEach
        }
        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val rawRec = dto.recurrenceId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedRec = rawRec?.takeIf { it in validRecurrenceIds }
        val occIso = dto.occurrenceDateIso?.trim()?.takeIf { it.isNotEmpty() }
        val sanitizedRef = (rawCat != null && resolvedCat == null) ||
            (rawRec != null && resolvedRec == null)

        val start = if (dto.startAt > 0L) dto.startAt else now
        val end = if (dto.endAt >= start) dto.endAt else start + 3_600_000L
        val candidate = EventEntity(
            id = id,
            name = dto.name.trim(),
            description = dto.description,
            categoryId = resolvedCat,
            startAt = start,
            endAt = end,
            isAllDay = dto.isAllDay,
            officialLink = dto.officialLink,
            ticketLink = dto.ticketLink,
            locationName = dto.locationName,
            address = dto.address,
            city = dto.city,
            state = dto.state,
            notes = dto.notes,
            eventStatus = EventLifecycleStatus.fromStringOrDefault(dto.eventStatus),
            ticketStatus = TicketStatus.fromStringOrDefault(dto.ticketStatus),
            ticketPriceCents = dto.ticketPriceCents,
            ticketQuantity = dto.ticketQuantity.coerceAtLeast(1),
            ticketFeesCents = dto.ticketFeesCents,
            ticketTotalCents = dto.ticketTotalCents,
            ticketPurchaseDate = dto.ticketPurchaseDate,
            ticketDueDate = dto.ticketDueDate,
            paymentMethod = PaymentMethod.fromStringOrDefault(dto.paymentMethod),
            creditCardId = rawCard,
            installmentsCount = dto.installmentsCount.coerceAtLeast(1),
            recurrenceId = resolvedRec,
            occurrenceDateIso = if (resolvedRec != null) occIso else null,
            coverUri = dto.coverUri,
            coverTintMonochrome = dto.coverTintMonochrome,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        val local = state.localById[id]
        if (local != null) {
            state.seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                state.stats.alreadyExisting++
            } else {
                state.stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Evento já existe com diferenças; mantido local."))
            }
            return@forEach
        }
        if (candidate.recurrenceId != null && candidate.occurrenceDateIso != null) {
            val recKey = candidate.recurrenceId to candidate.occurrenceDateIso
            val colliding = state.localByRecurrenceOccurrence[recKey]
            if (colliding != null) {
                state.seenLocal.add(colliding.id)
                state.stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Ocorrência de evento recorrente (${recKey.second}) já existe no banco local; mantida local."))
                return@forEach
            }
            if (recKey in state.acceptedRecurrenceKeys) {
                state.stats.alreadyExisting++
                return@forEach
            }
            state.acceptedRecurrenceKeys.add(recKey)
        }
        if (id in state.accepted) {
            state.stats.alreadyExisting++
            return@forEach
        }
        state.accepted[id] = candidate
        state.stats.newRecords++
        state.stats.inserted++
        if (sanitizedRef) {
            state.stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Referência opcional de evento não encontrada; vínculo removido."))
        }
    }
}

internal fun finalizeEventMergeState(
    state: EventMergeState,
    localItems: List<EventEntity>,
    perEntity: MutableList<EntityMergeCounts>
): List<EventEntity> {
    state.stats.preservedLocalOnly = localItems.count { it.id !in state.seenLocal }
    perEntity.add(state.stats.build())
    return state.accepted.values.toList()
}

internal fun mergeAppointments(
    dtos: List<AppointmentBackupDto>,
    localItems: List<AppointmentEntity>,
    validCategoryIds: Set<String>,
    validEventIds: Set<String>,
    validRecurrenceIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<AppointmentEntity> {
    val table = "appointments"
    val stats = TableStatsBuilder(table, "Compromissos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localByRecurrenceOccurrence = localItems
        .filter { it.recurrenceId != null && it.occurrenceDateIso != null }
        .associateBy { it.recurrenceId!! to it.occurrenceDateIso!! }
    val accepted = mutableMapOf<String, AppointmentEntity>()
    val acceptedRecurrenceKeys = mutableSetOf<Pair<String, String>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.title.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Compromisso sem ID estável ou título."))
            return@forEach
        }
        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val rawEvent = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedEvent = rawEvent?.takeIf { it in validEventIds }
        val rawRec = dto.recurrenceId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedRec = rawRec?.takeIf { it in validRecurrenceIds }
        val occIso = dto.occurrenceDateIso?.trim()?.takeIf { it.isNotEmpty() }
        val sanitizedRef = (rawCat != null && resolvedCat == null) ||
            (rawEvent != null && resolvedEvent == null) ||
            (rawRec != null && resolvedRec == null)

        val start = if (dto.startAt > 0L) dto.startAt else now
        val end = if (dto.endAt >= start) dto.endAt else start + 3_600_000L
        val candidate = AppointmentEntity(
            id = id,
            title = dto.title.trim(),
            description = dto.description,
            categoryId = resolvedCat,
            eventId = resolvedEvent,
            startAt = start,
            endAt = end,
            isAllDay = dto.isAllDay,
            location = dto.location,
            link = dto.link,
            recurrenceId = resolvedRec,
            occurrenceDateIso = if (resolvedRec != null) occIso else null,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Compromisso já existe com diferenças; mantido local."))
            }
            return@forEach
        }
        if (candidate.recurrenceId != null && candidate.occurrenceDateIso != null) {
            val recKey = candidate.recurrenceId to candidate.occurrenceDateIso
            val colliding = localByRecurrenceOccurrence[recKey]
            if (colliding != null) {
                seenLocal.add(colliding.id)
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Ocorrência de compromisso recorrente (${recKey.second}) já existe no banco local; mantida local."))
                return@forEach
            }
            if (recKey in acceptedRecurrenceKeys) {
                stats.alreadyExisting++
                return@forEach
            }
            acceptedRecurrenceKeys.add(recKey)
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Referência opcional de compromisso não encontrada; removida."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeGoalMilestones(
    dtos: List<GoalMilestoneBackupDto>,
    localItems: List<GoalMilestoneEntity>,
    validPersonalGoalIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<GoalMilestoneEntity> {
    val table = "goal_milestones"
    val stats = TableStatsBuilder(table, "Marcos de objetivos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, GoalMilestoneEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val goalId = dto.goalId.trim()
        if (id.isEmpty() || dto.title.isBlank() || goalId.isEmpty() || goalId !in validPersonalGoalIds) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Marco órfão ou inválido (objetivo $goalId inexistente)."))
            return@forEach
        }
        val candidate = GoalMilestoneEntity(
            id = id,
            goalId = goalId,
            title = dto.title.trim(),
            description = dto.description,
            dueAt = dto.dueAt,
            isCompleted = dto.isCompleted,
            completedAt = dto.completedAt,
            sortOrder = dto.sortOrder,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Marco já existe com diferenças; mantido local."))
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
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeGoalProgressLogs(
    dtos: List<GoalProgressLogBackupDto>,
    localItems: List<GoalProgressLogEntity>,
    validPersonalGoalIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<GoalProgressLogEntity> {
    val table = "goal_progress_logs"
    val stats = TableStatsBuilder(table, "Histórico de objetivos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, GoalProgressLogEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val goalId = dto.goalId.trim()
        if (id.isEmpty() || goalId.isEmpty() || goalId !in validPersonalGoalIds) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Registro de progresso órfão (objetivo $goalId inexistente)."))
            return@forEach
        }
        val candidate = GoalProgressLogEntity(
            id = id,
            goalId = goalId,
            progressPercent = dto.progressPercent.coerceIn(0, 100),
            note = dto.note,
            recordedAt = if (dto.recordedAt > 0L) dto.recordedAt else now,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Registro de progresso já existe com diferenças; mantido local."))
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
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}
