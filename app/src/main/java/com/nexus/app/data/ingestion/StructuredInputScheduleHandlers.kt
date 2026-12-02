package com.nexus.app.data.ingestion

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TicketStatus
import kotlinx.serialization.json.JsonElement

internal suspend fun prepareAndApplyTask(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredTaskData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, err)
    }
    val title = dto.title.trim()
    if (title.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Título da tarefa é obrigatório.", title)
    }
    val priority = parseEnumStrict<TaskPriority>(dto.priority, "priority")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Prioridade inválida: '${dto.priority}'.", title)
    val status = parseEnumStrict<TaskStatus>(dto.status, "status")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Status de tarefa inválido: '${dto.status}'.", title)

    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-task-$opId"
    val existingById = activeGateway.getTaskById(entityId)

    val projectId = dto.projectId?.trim()?.takeIf { it.isNotEmpty() }
    if (projectId != null && !activeGateway.projectExists(projectId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Projeto vinculado '$projectId' não existe localmente.", title)
    }
    val categoryId = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
    if (categoryId != null && !activeGateway.categoryExists(categoryId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Categoria vinculada '$categoryId' não existe localmente.", title)
    }
    val eventId = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
    if (eventId != null && !activeGateway.eventExists(eventId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Evento vinculado '$eventId' não existe localmente.", title)
    }
    val goalId = dto.goalId?.trim()?.takeIf { it.isNotEmpty() }
    if (goalId != null && !activeGateway.personalGoalExists(goalId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Objetivo vinculado '$goalId' não existe localmente.", title)
    }
    val recurrenceId = dto.recurrenceId?.trim()?.takeIf { it.isNotEmpty() }
    if (recurrenceId != null && !activeGateway.taskRecurrenceExists(recurrenceId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, "Série recorrente '$recurrenceId' não existe localmente.", title)
    }
    val occurrenceDateIso = dto.occurrenceDateIso?.trim()?.takeIf { it.isNotEmpty() }
    val existingByRecurrence = if (existingById == null && recurrenceId != null && occurrenceDateIso != null) {
        activeGateway.getTaskByRecurrenceAndDate(recurrenceId, occurrenceDateIso)
    } else {
        null
    }
    val existing = existingById ?: existingByRecurrence

    when {
        existing != null && opAction == StructuredOperationAction.CREATE -> {
            val msg = if (existingById != null) {
                "Tarefa '$entityId' já existe localmente; versão local preservada."
            } else {
                "Ocorrência ($recurrenceId, $occurrenceDateIso) já existe localmente; versão local preservada."
            }
            return recordLocalConflict(
                activeGateway, opId, operation, StructuredEntityType.TASK, existing.id, effectiveSource, effectiveCreatedAt, now, msg, existing.title
            )
        }
        existing == null && opAction == StructuredOperationAction.UPDATE -> {
            return rejectReceipt(
                opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt,
                "Tarefa '$entityId' não encontrada localmente para atualização.", title
            )
        }
    }

    val resolvedTaskId = existing?.id ?: entityId
    val existingSubtasks = activeGateway.getSubtasksByTaskId(resolvedTaskId)
    val builtSubtasks = buildSubtaskEntities(
        taskId = resolvedTaskId,
        items = dto.subtasks,
        existingSubtasks = existingSubtasks,
        now = now
    ).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.TASK, effectiveSource, effectiveCreatedAt, err, title)
    }

    val entity = TaskEntity(
        id = resolvedTaskId,
        title = title,
        description = dto.description.trim(),
        projectId = projectId,
        categoryId = categoryId,
        eventId = eventId,
        goalId = goalId,
        priority = priority,
        status = status,
        dueAt = dto.dueAt,
        hasDueTime = dto.hasDueTime,
        notes = dto.notes.trim(),
        completedAt = if (status == TaskStatus.COMPLETED) (dto.completedAt ?: existing?.completedAt ?: now) else null,
        recurrenceId = recurrenceId,
        occurrenceDateIso = occurrenceDateIso,
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )
    val isUpdate = existing != null
    val checklistSuffix = if (builtSubtasks.isNotEmpty()) " (${builtSubtasks.size} item(ns) no checklist)" else ""
    val detail = if (isUpdate) {
        "Tarefa '$title' atualizada via entrada estruturada$checklistSuffix."
    } else {
        "Tarefa '$title' criada via entrada estruturada$checklistSuffix."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.TASK,
        plan = OperationPlan.UpsertTaskWithSubtasks(entity, builtSubtasks),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = title,
        checklistItemsCount = builtSubtasks.size
    )
}

internal suspend fun prepareAndApplyChecklist(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredChecklistData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt, err)
    }
    val taskId = dto.taskId.trim()
    if (taskId.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt, "Campo 'taskId' é obrigatório para checklist.")
    }
    val parentTask = activeGateway.getTaskById(taskId)
        ?: return rejectReceipt(opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt, "Tarefa vinculada '$taskId' não existe localmente.")

    val requestedItems = when {
        dto.items.isNotEmpty() -> dto.items
        !dto.title.isNullOrBlank() -> listOf(
            StructuredSubtaskItem(
                id = dto.id,
                title = dto.title,
                isCompleted = dto.isCompleted,
                sortOrder = dto.sortOrder
            )
        )
        else -> emptyList()
    }
    if (requestedItems.isEmpty()) {
        return rejectReceipt(
            opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt,
            "Informe 'items' ou 'title' para o checklist da tarefa '${parentTask.title}'.",
            parentTask.title
        )
    }

    val existingSubtasks = activeGateway.getSubtasksByTaskId(taskId)
    val existingById = existingSubtasks.associateBy { it.id }
    val existingByTitle = existingSubtasks.associateBy { it.title.trim().lowercase() }
    val nextSortBase = (existingSubtasks.maxOfOrNull { it.sortOrder } ?: -1) + 1

    val resolvedEntities = mutableListOf<SubtaskEntity>()
    var updatedExistingCount = 0
    var createdNewCount = 0

    for ((index, item) in requestedItems.withIndex()) {
        val cleanTitle = item.title.trim()
        if (cleanTitle.isEmpty()) {
            return rejectReceipt(
                opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt,
                "Todos os itens do checklist precisam de título não vazio.",
                parentTask.title
            )
        }
        val explicitId = item.id?.trim()?.takeIf { it.isNotEmpty() }
        val matchedExisting = when {
            explicitId != null -> existingById[explicitId] ?: activeGateway.getSubtaskById(explicitId)
            opAction != StructuredOperationAction.CREATE -> existingByTitle[cleanTitle.lowercase()]
            else -> null
        }

        if (matchedExisting != null && matchedExisting.taskId != taskId) {
            return rejectReceipt(
                opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt,
                "Subtarefa '${matchedExisting.id}' pertence a outra tarefa (${matchedExisting.taskId}).",
                parentTask.title
            )
        }

        if (matchedExisting != null && opAction == StructuredOperationAction.CREATE) {
            return recordLocalConflict(
                activeGateway, opId, operation, StructuredEntityType.CHECKLIST, matchedExisting.id,
                effectiveSource, effectiveCreatedAt, now,
                "Item de checklist '${matchedExisting.title}' já existe localmente na tarefa '${parentTask.title}'; versão local preservada.",
                parentTask.title
            )
        }
        if (matchedExisting == null && opAction == StructuredOperationAction.UPDATE) {
            return rejectReceipt(
                opId, operation, StructuredEntityType.CHECKLIST, effectiveSource, effectiveCreatedAt,
                "Item de checklist '$cleanTitle' não encontrado localmente na tarefa '${parentTask.title}' para atualização.",
                parentTask.title
            )
        }

        val resolvedId = matchedExisting?.id ?: explicitId ?: "ing-sub-$opId-$index"
        val resolvedOrder = item.sortOrder ?: matchedExisting?.sortOrder ?: (nextSortBase + index)
        if (matchedExisting != null) updatedExistingCount++ else createdNewCount++

        resolvedEntities.add(
            SubtaskEntity(
                id = resolvedId,
                taskId = taskId,
                title = cleanTitle,
                isCompleted = item.isCompleted,
                sortOrder = resolvedOrder,
                createdAt = matchedExisting?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    val isUpdate = true
    val label = if (resolvedEntities.size == 1) {
        "${resolvedEntities.first().title} (${parentTask.title})"
    } else {
        "${resolvedEntities.size} itens em ${parentTask.title}"
    }
    val detail = if (isUpdate) {
        "Checklist de '${parentTask.title}' atualizado ($updatedExistingCount atualizado(s), $createdNewCount adicionado(s))."
    } else {
        "Checklist de '${parentTask.title}' adicionado ($createdNewCount item(ns))."
    }

    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.CHECKLIST,
        plan = OperationPlan.UpsertChecklist(taskId = taskId, subtasks = resolvedEntities),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = label,
        checklistItemsCount = resolvedEntities.size
    )
}

private fun buildSubtaskEntities(
    taskId: String,
    items: List<StructuredSubtaskItem>,
    existingSubtasks: List<SubtaskEntity>,
    now: Long
): Result<List<SubtaskEntity>> {
    if (items.isEmpty()) return Result.success(emptyList())
    val existingById = existingSubtasks.associateBy { it.id }
    val existingByTitle = existingSubtasks.associateBy { it.title.trim().lowercase() }
    val nextSortBase = (existingSubtasks.maxOfOrNull { it.sortOrder } ?: -1) + 1

    val entities = mutableListOf<SubtaskEntity>()
    items.forEachIndexed { index, item ->
        val cleanTitle = item.title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Item #${index + 1} do checklist está sem título."))
        }
        val explicitId = item.id?.trim()?.takeIf { it.isNotEmpty() }
        val existing = explicitId?.let { existingById[it] } ?: existingByTitle[cleanTitle.lowercase()]
        val resolvedId = existing?.id ?: explicitId ?: "ing-sub-$taskId-$index"
        entities.add(
            SubtaskEntity(
                id = resolvedId,
                taskId = taskId,
                title = cleanTitle,
                isCompleted = item.isCompleted,
                sortOrder = item.sortOrder ?: existing?.sortOrder ?: (nextSortBase + index),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }
    return Result.success(entities)
}

internal suspend fun prepareAndApplyAppointment(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredAppointmentData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, err)
    }
    val title = dto.title.trim()
    if (title.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, "Título do compromisso é obrigatório.")
    }
    if (dto.startAt <= 0L || dto.endAt < dto.startAt) {
        return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, "Intervalo de datas inválido no compromisso (startAt/endAt).", title)
    }
    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-appt-$opId"
    val existing = activeGateway.getAppointmentById(entityId)
    when {
        existing != null && opAction == StructuredOperationAction.CREATE ->
            return recordLocalConflict(activeGateway, opId, operation, StructuredEntityType.APPOINTMENT, entityId, effectiveSource, effectiveCreatedAt, now, "Compromisso '$entityId' já existe localmente; versão local preservada.", existing.title)
        existing == null && opAction == StructuredOperationAction.UPDATE ->
            return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, "Compromisso '$entityId' não encontrado localmente para atualização.", title)
    }

    val categoryId = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
    if (categoryId != null && !activeGateway.categoryExists(categoryId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, "Categoria vinculada '$categoryId' não existe localmente.", title)
    }
    val eventId = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
    if (eventId != null && !activeGateway.eventExists(eventId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, "Evento vinculado '$eventId' não existe localmente.", title)
    }

    val existingChecklist = activeGateway.getScheduleChecklistItemsByAppointmentId(entityId)
    val builtChecklist = buildScheduleChecklistEntities(
        appointmentId = entityId,
        eventId = null,
        items = dto.checklist,
        existingItems = existingChecklist,
        now = now
    ).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.APPOINTMENT, effectiveSource, effectiveCreatedAt, err, title)
    }

    val entity = AppointmentEntity(
        id = entityId,
        title = title,
        description = dto.description.trim(),
        categoryId = categoryId,
        eventId = eventId,
        startAt = dto.startAt,
        endAt = dto.endAt,
        isAllDay = dto.isAllDay,
        location = dto.location.trim(),
        link = dto.link.trim(),
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )
    val isUpdate = existing != null
    val checklistSuffix = if (builtChecklist.isNotEmpty()) " (${builtChecklist.size} item(ns) no checklist)" else ""
    val detail = if (isUpdate) {
        "Compromisso '$title' atualizado via entrada estruturada$checklistSuffix."
    } else {
        "Compromisso '$title' criado via entrada estruturada$checklistSuffix."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.APPOINTMENT,
        plan = OperationPlan.UpsertAppointment(entity, builtChecklist),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = title,
        checklistItemsCount = builtChecklist.size
    )
}

internal suspend fun prepareAndApplyEvent(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredEventData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, err)
    }
    val name = dto.name.trim()
    if (name.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "Nome do evento é obrigatório.")
    }
    if (dto.startAt <= 0L || dto.endAt < dto.startAt) {
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "Intervalo de datas inválido no evento (startAt/endAt).", name)
    }
    if (dto.ticketPriceCents < 0L || dto.ticketFeesCents < 0L || dto.ticketTotalCents < 0L || dto.ticketQuantity < 1 || dto.installmentsCount < 1) {
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "Valores de ingresso/parcelas inválidos no evento.", name)
    }

    val eventStatus = parseEnumStrict<EventLifecycleStatus>(dto.eventStatus, "eventStatus")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "eventStatus inválido: '${dto.eventStatus}'.", name)
    val ticketStatus = parseEnumStrict<TicketStatus>(dto.ticketStatus, "ticketStatus")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "ticketStatus inválido: '${dto.ticketStatus}'.", name)
    val paymentMethod = parseEnumStrict<PaymentMethod>(dto.paymentMethod, "paymentMethod")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "paymentMethod inválido: '${dto.paymentMethod}'.", name)

    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-event-$opId"
    val existing = activeGateway.getEventById(entityId)
    when {
        existing != null && opAction == StructuredOperationAction.CREATE ->
            return recordLocalConflict(activeGateway, opId, operation, StructuredEntityType.EVENT, entityId, effectiveSource, effectiveCreatedAt, now, "Evento '$entityId' já existe localmente; versão local preservada.", existing.name)
        existing == null && opAction == StructuredOperationAction.UPDATE ->
            return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "Evento '$entityId' não encontrado localmente para atualização.", name)
    }

    val categoryId = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
    if (categoryId != null && !activeGateway.categoryExists(categoryId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "Categoria vinculada '$categoryId' não existe localmente.", name)
    }
    val creditCardId = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
    if (creditCardId != null && !activeGateway.creditCardExists(creditCardId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, "Cartão vinculado '$creditCardId' não existe localmente.", name)
    }

    val existingChecklist = activeGateway.getScheduleChecklistItemsByEventId(entityId)
    val builtChecklist = buildScheduleChecklistEntities(
        appointmentId = null,
        eventId = entityId,
        items = dto.checklist,
        existingItems = existingChecklist,
        now = now
    ).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.EVENT, effectiveSource, effectiveCreatedAt, err, name)
    }

    val entity = EventEntity(
        id = entityId,
        name = name,
        description = dto.description.trim(),
        categoryId = categoryId,
        startAt = dto.startAt,
        endAt = dto.endAt,
        isAllDay = dto.isAllDay,
        officialLink = dto.officialLink.trim(),
        ticketLink = dto.ticketLink.trim(),
        locationName = dto.locationName.trim(),
        address = dto.address.trim(),
        city = dto.city.trim(),
        state = dto.state.trim(),
        notes = dto.notes.trim(),
        eventStatus = eventStatus,
        ticketStatus = ticketStatus,
        ticketPriceCents = dto.ticketPriceCents,
        ticketQuantity = dto.ticketQuantity,
        ticketFeesCents = dto.ticketFeesCents,
        ticketTotalCents = dto.ticketTotalCents,
        ticketPurchaseDate = dto.ticketPurchaseDate,
        ticketDueDate = dto.ticketDueDate,
        paymentMethod = paymentMethod,
        creditCardId = creditCardId,
        installmentsCount = dto.installmentsCount,
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )
    val isUpdate = existing != null
    val checklistSuffix = if (builtChecklist.isNotEmpty()) " (${builtChecklist.size} item(ns) no checklist)" else ""
    val detail = if (isUpdate) {
        "Evento '$name' atualizado via entrada estruturada$checklistSuffix."
    } else {
        "Evento '$name' criado via entrada estruturada$checklistSuffix."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.EVENT,
        plan = OperationPlan.UpsertEvent(entity, builtChecklist),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = name,
        checklistItemsCount = builtChecklist.size
    )
}

private fun buildScheduleChecklistEntities(
    appointmentId: String?,
    eventId: String?,
    items: List<StructuredSubtaskItem>,
    existingItems: List<ScheduleChecklistItemEntity>,
    now: Long
): Result<List<ScheduleChecklistItemEntity>> {
    if (items.isEmpty()) return Result.success(emptyList())
    val existingById = existingItems.associateBy { it.id }
    val existingByTitle = existingItems.associateBy { it.title.trim().lowercase() }
    val nextSortBase = (existingItems.maxOfOrNull { it.sortOrder } ?: -1) + 1
    val prefix = if (appointmentId != null) "ing-sch-appt-$appointmentId" else "ing-sch-evt-$eventId"

    val entities = mutableListOf<ScheduleChecklistItemEntity>()
    items.forEachIndexed { index, item ->
        val cleanTitle = item.title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Item #${index + 1} do checklist está sem título."))
        }
        val explicitId = item.id?.trim()?.takeIf { it.isNotEmpty() }
        val existing = explicitId?.let { existingById[it] } ?: existingByTitle[cleanTitle.lowercase()]
        val resolvedId = existing?.id ?: explicitId ?: "$prefix-$index"
        entities.add(
            ScheduleChecklistItemEntity(
                id = resolvedId,
                appointmentId = appointmentId,
                eventId = eventId,
                title = cleanTitle,
                isCompleted = item.isCompleted,
                sortOrder = item.sortOrder ?: existing?.sortOrder ?: (nextSortBase + index),
                templateVersion = existing?.templateVersion ?: 1,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }
    return Result.success(entities)
}
