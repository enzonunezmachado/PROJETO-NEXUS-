package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus

internal fun mergeTasks(
    dtos: List<TaskBackupDto>,
    localItems: List<TaskEntity>,
    validProjectIds: Set<String>,
    validCategoryIds: Set<String>,
    validEventIds: Set<String>,
    validPersonalGoalIds: Set<String>,
    validRecurrenceIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<TaskEntity> {
    val table = "tasks"
    val stats = TableStatsBuilder(table, "Tarefas", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localByRecurrenceOccurrence = localItems
        .filter { it.recurrenceId != null && it.occurrenceDateIso != null }
        .associateBy { it.recurrenceId!! to it.occurrenceDateIso!! }
    val accepted = mutableMapOf<String, TaskEntity>()
    val acceptedRecurrenceKeys = mutableSetOf<Pair<String, String>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.title.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Tarefa sem ID estável ou título."))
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
        val rawRec = dto.recurrenceId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedRec = rawRec?.takeIf { it in validRecurrenceIds }
        val occIso = dto.occurrenceDateIso?.trim()?.takeIf { it.isNotEmpty() }
        val sanitizedRef = (rawProj != null && resolvedProj == null) ||
            (rawCat != null && resolvedCat == null) ||
            (rawEvent != null && resolvedEvent == null) ||
            (rawGoal != null && resolvedGoal == null) ||
            (rawRec != null && resolvedRec == null)

        val candidate = TaskEntity(
            id = id,
            title = dto.title.trim(),
            description = dto.description,
            projectId = resolvedProj,
            categoryId = resolvedCat,
            eventId = resolvedEvent,
            goalId = resolvedGoal,
            priority = TaskPriority.fromStringOrDefault(dto.priority),
            status = TaskStatus.fromStringOrDefault(dto.status),
            dueAt = dto.dueAt,
            hasDueTime = dto.hasDueTime,
            notes = dto.notes,
            completedAt = dto.completedAt,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Tarefa já existe com diferenças; mantida local."))
            }
            return@forEach
        }

        if (candidate.recurrenceId != null && candidate.occurrenceDateIso != null) {
            val recKey = candidate.recurrenceId to candidate.occurrenceDateIso
            val colliding = localByRecurrenceOccurrence[recKey]
            if (colliding != null) {
                seenLocal.add(colliding.id)
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Ocorrência recorrente (${recKey.second}) já existe no banco local; mantida local."))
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Referência opcional de tarefa não encontrada; vínculo limpo."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeSubtasks(
    dtos: List<SubtaskBackupDto>,
    localItems: List<SubtaskEntity>,
    validTaskIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<SubtaskEntity> {
    val table = "subtasks"
    val stats = TableStatsBuilder(table, "Subtarefas", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, SubtaskEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val taskId = dto.taskId.trim()
        if (id.isEmpty() || dto.title.isBlank() || taskId.isEmpty() || taskId !in validTaskIds) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Subtarefa órfã ou inválida (tarefa $taskId inexistente)."))
            return@forEach
        }
        val candidate = SubtaskEntity(
            id = id,
            taskId = taskId,
            title = dto.title.trim(),
            isCompleted = dto.isCompleted,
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
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Subtarefa já existe com diferenças; mantida local."))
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

internal fun mergeScheduleChecklistItems(
    dtos: List<ScheduleChecklistItemBackupDto>,
    localItems: List<ScheduleChecklistItemEntity>,
    validAppointmentIds: Set<String>,
    validEventIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<ScheduleChecklistItemEntity> {
    val table = "schedule_checklist_items"
    val stats = TableStatsBuilder(table, "Checklists de compromissos/eventos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, ScheduleChecklistItemEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val apptId = dto.appointmentId?.trim()?.takeIf { it.isNotEmpty() && it in validAppointmentIds }
        val eventId = dto.eventId?.trim()?.takeIf { it.isNotEmpty() && it in validEventIds }
        val hasValidParent = (apptId != null) xor (eventId != null)
        if (id.isEmpty() || dto.title.isBlank() || !hasValidParent) {
            stats.invalid++
            stats.needsReview++
            issues.add(
                MergeIssueItem(
                    table,
                    id.ifEmpty { "(sem id)" },
                    MergeIssueKind.INVALID_REJECTED,
                    "Item de checklist órfão ou inválido (compromisso/evento inexistente)."
                )
            )
            return@forEach
        }
        val candidate = ScheduleChecklistItemEntity(
            id = id,
            appointmentId = apptId,
            eventId = eventId,
            title = dto.title.trim(),
            isCompleted = dto.isCompleted,
            sortOrder = dto.sortOrder.coerceAtLeast(0),
            templateVersion = dto.templateVersion.coerceAtLeast(1),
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
                issues.add(
                    MergeIssueItem(
                        table,
                        id,
                        MergeIssueKind.CONFLICT_KEPT_LOCAL,
                        "Item de checklist já existe com diferenças; mantido local."
                    )
                )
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
