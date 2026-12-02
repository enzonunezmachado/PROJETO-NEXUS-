package com.nexus.app.data.ingestion

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.serialization.json.JsonElement

internal suspend fun prepareAndApplyRecurrence(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredRecurrenceData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, err)
    }
    val title = dto.title.trim()
    if (title.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Título da série recorrente é obrigatório.")
    }
    val domain = parseEnumStrict<RecurrenceDomain>(dto.domain, "domain")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Domínio de recorrência inválido: '${dto.domain}'. Use TASK, APPOINTMENT ou EVENT.", title)
    val frequency = parseEnumStrict<TaskRecurrenceFrequency>(dto.frequency, "frequency")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Frequência de recorrência inválida: '${dto.frequency}'.", title)
    val priority = parseEnumStrict<TaskPriority>(dto.priority, "priority")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Prioridade inválida: '${dto.priority}'.", title)

    val startDate = RecurrenceEngine.parseLocalDateOrNull(dto.startDateIso)
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "startDateIso inválido (use YYYY-MM-DD): '${dto.startDateIso}'.", title)
    val cleanEndDateIso = dto.endDateIso?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanEndDateIso != null) {
        val endDate = RecurrenceEngine.parseLocalDateOrNull(cleanEndDateIso)
            ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "endDateIso inválido (use YYYY-MM-DD): '$cleanEndDateIso'.", title)
        if (endDate.isBefore(startDate)) {
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "endDateIso ($cleanEndDateIso) não pode ser anterior a startDateIso (${dto.startDateIso}).", title)
        }
    }
    if (dto.maxOccurrences != null && dto.maxOccurrences <= 0) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "maxOccurrences deve ser maior que zero.", title)
    }
    if (dto.customIntervalDays < 1) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "customIntervalDays deve ser >= 1.", title)
    }
    if (dto.weekdaysMask != null && dto.weekdaysMask !in 0..0b1111111) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "weekdaysMask inválido (${dto.weekdaysMask}).", title)
    }
    val weekdaysMask = if (dto.weekdays.isNotEmpty()) {
        RecurrenceEngine.parseWeekdaysStrict(dto.weekdays, null).getOrElse { ex ->
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, ex.message ?: "Dias da semana inválidos.", title)
        }
    } else {
        RecurrenceEngine.parseWeekdaysStrict(null, dto.weekdaysMask).getOrElse { ex ->
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, ex.message ?: "weekdaysMask inválido (${dto.weekdaysMask}).", title)
        }
    }
    if (frequency == TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS && weekdaysMask == 0) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Para SPECIFIC_WEEKDAYS informe 'weekdays' ou 'weekdaysMask' válido.", title)
    }

    val parsedStartTime: Int? = dto.startTime?.trim()?.takeIf { it.isNotEmpty() }?.let { rawTime ->
        RecurrenceEngine.parseTimeOfDayMinutesStrict(rawTime).getOrElse { ex ->
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, ex.message ?: "startTime inválido (use HH:mm): '$rawTime'.", title)
        }
    }
    if (dto.dueTimeMinutesOfDay != null && dto.dueTimeMinutesOfDay !in 0..1439) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "dueTimeMinutesOfDay deve estar entre 0 e 1439.", title)
    }
    val effectiveIsAllDay = if (domain == RecurrenceDomain.TASK) false else dto.isAllDay
    val effectiveDueMinutes = if (effectiveIsAllDay) null else (parsedStartTime ?: dto.dueTimeMinutesOfDay)
    val effectiveHasDueTime = if (effectiveIsAllDay) {
        false
    } else if (domain == RecurrenceDomain.TASK) {
        dto.hasDueTime || effectiveDueMinutes != null
    } else {
        true
    }
    if (effectiveHasDueTime && effectiveDueMinutes == null) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Informe 'startTime' (HH:mm) ou 'dueTimeMinutesOfDay' para série com horário.", title)
    }
    if (domain != RecurrenceDomain.TASK && dto.durationMillis < 60_000L) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "durationMillis deve ser >= 60000 ms para compromissos e eventos.", title)
    }
    if (dto.reminderMinutesBefore != null && dto.reminderMinutesBefore < 0) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "reminderMinutesBefore não pode ser negativo.", title)
    }

    val eventStatus = parseEnumStrict<EventLifecycleStatus>(dto.eventStatus, "eventStatus")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "eventStatus inválido: '${dto.eventStatus}'.", title)
    val ticketStatus = parseEnumStrict<TicketStatus>(dto.ticketStatus, "ticketStatus")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "ticketStatus inválido: '${dto.ticketStatus}'.", title)
    val paymentMethod = parseEnumStrict<PaymentMethod>(dto.paymentMethod, "paymentMethod")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "paymentMethod inválido: '${dto.paymentMethod}'.", title)
    if (dto.ticketPriceCents < 0L || dto.ticketFeesCents < 0L || dto.ticketQuantity < 1 || dto.installmentsCount !in 1..120) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Parâmetros financeiros de ingresso inválidos na recorrência.", title)
    }

    val projectId = dto.projectId?.trim()?.takeIf { it.isNotEmpty() }
    if (projectId != null && !activeGateway.projectExists(projectId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Projeto vinculado '$projectId' não existe localmente.", title)
    }
    val categoryId = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
    if (categoryId != null && !activeGateway.categoryExists(categoryId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Categoria vinculada '$categoryId' não existe localmente.", title)
    }
    val eventId = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
    if (eventId != null && !activeGateway.eventExists(eventId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Evento vinculado '$eventId' não existe localmente.", title)
    }
    val goalId = dto.goalId?.trim()?.takeIf { it.isNotEmpty() }
    if (goalId != null && !activeGateway.personalGoalExists(goalId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Objetivo vinculado '$goalId' não existe localmente.", title)
    }
    val creditCardId = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
    if (creditCardId != null && !activeGateway.creditCardExists(creditCardId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Cartão vinculado '$creditCardId' não existe localmente.", title)
    }

    val cleanTemplateChecklist = mutableListOf<String>()
    dto.templateChecklist.forEachIndexed { idx, rawItem ->
        val trimmedItem = rawItem.trim()
        if (trimmedItem.isEmpty()) {
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Item #${idx + 1} de templateChecklist está vazio.", title)
        }
        cleanTemplateChecklist += trimmedItem
    }

    val effectiveFromIso = dto.effectiveFromDateIso?.trim()?.takeIf { it.isNotEmpty() }?.let { rawDate ->
        RecurrenceEngine.parseLocalDateOrNull(rawDate)?.toString()
            ?: return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "effectiveFromDateIso inválido (use YYYY-MM-DD): '$rawDate'.", title)
    } ?: DateTimeUtils.epochToLocalDate(now).toString()

    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-rec-$opId"
    val existing = activeGateway.getTaskRecurrenceById(entityId)
    when {
        existing != null && opAction == StructuredOperationAction.CREATE ->
            return recordLocalConflict(activeGateway, opId, operation, StructuredEntityType.RECURRENCE, entityId, effectiveSource, effectiveCreatedAt, now, "Série recorrente '$entityId' já existe localmente; versão local preservada.", existing.title)
        existing == null && opAction == StructuredOperationAction.UPDATE ->
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Série recorrente '$entityId' não encontrada localmente para atualização.", title)
        existing != null && existing.domain != domain ->
            return rejectReceipt(opId, operation, StructuredEntityType.RECURRENCE, effectiveSource, effectiveCreatedAt, "Domínio da série '$entityId' (${existing.domain}) não pode ser alterado para $domain.", title)
    }

    val entity = if (existing == null) {
        val (initialTemplateJson, initialTemplateVersion, initialHistory) =
            RecurrenceEngine.buildUpdatedChecklistTemplate(
                existing = null,
                newTitles = cleanTemplateChecklist,
                effectiveFromDateIso = startDate.toString()
            )
        TaskRecurrenceEntity(
            id = entityId,
            title = title,
            description = dto.description.trim(),
            projectId = if (domain == RecurrenceDomain.TASK) projectId else null,
            categoryId = categoryId,
            eventId = if (domain == RecurrenceDomain.EVENT) null else eventId,
            goalId = if (domain == RecurrenceDomain.TASK) goalId else null,
            priority = priority,
            notes = dto.notes.trim(),
            hasDueTime = effectiveHasDueTime,
            dueTimeMinutesOfDay = effectiveDueMinutes,
            reminderMinutesBefore = dto.reminderMinutesBefore,
            frequency = frequency,
            customIntervalDays = dto.customIntervalDays,
            weekdaysMask = weekdaysMask,
            startDateIso = startDate.toString(),
            endDateIso = cleanEndDateIso,
            maxOccurrences = dto.maxOccurrences,
            isActive = dto.isActive,
            domain = domain,
            isAllDay = effectiveIsAllDay,
            durationMillis = dto.durationMillis.coerceAtLeast(60_000L),
            location = dto.location.trim(),
            link = dto.link.trim(),
            officialLink = dto.officialLink.trim(),
            ticketLink = dto.ticketLink.trim(),
            locationName = dto.locationName.trim(),
            address = dto.address.trim(),
            city = dto.city.trim(),
            state = dto.state.trim(),
            eventStatus = if (eventStatus == EventLifecycleStatus.ATTENDED) EventLifecycleStatus.PLANNED else eventStatus,
            ticketStatus = if (ticketStatus == TicketStatus.PAID || ticketStatus == TicketStatus.BOUGHT || ticketStatus == TicketStatus.PARTIALLY_PAID) TicketStatus.NOT_BOUGHT else ticketStatus,
            ticketPriceCents = if (ticketStatus == TicketStatus.FREE) 0L else dto.ticketPriceCents,
            ticketQuantity = dto.ticketQuantity,
            ticketFeesCents = if (ticketStatus == TicketStatus.FREE) 0L else dto.ticketFeesCents,
            paymentMethod = paymentMethod,
            creditCardId = creditCardId,
            installmentsCount = dto.installmentsCount,
            templateSubtasksJson = initialTemplateJson,
            checklistTemplateVersion = initialTemplateVersion,
            templateHistoryJson = initialHistory,
            createdAt = now,
            updatedAt = now
        )
    } else {
        val baseUpdated = existing.copy(
            title = title,
            description = dto.description.trim(),
            projectId = if (domain == RecurrenceDomain.TASK) projectId else existing.projectId,
            categoryId = categoryId,
            eventId = if (domain == RecurrenceDomain.EVENT) null else eventId,
            goalId = if (domain == RecurrenceDomain.TASK) goalId else existing.goalId,
            priority = priority,
            notes = dto.notes.trim(),
            hasDueTime = effectiveHasDueTime,
            dueTimeMinutesOfDay = effectiveDueMinutes,
            reminderMinutesBefore = dto.reminderMinutesBefore,
            frequency = frequency,
            customIntervalDays = dto.customIntervalDays,
            weekdaysMask = weekdaysMask,
            startDateIso = startDate.toString(),
            endDateIso = cleanEndDateIso,
            maxOccurrences = dto.maxOccurrences,
            isActive = dto.isActive,
            isAllDay = effectiveIsAllDay,
            durationMillis = dto.durationMillis.coerceAtLeast(60_000L),
            location = dto.location.trim(),
            link = dto.link.trim(),
            officialLink = dto.officialLink.trim(),
            ticketLink = dto.ticketLink.trim(),
            locationName = dto.locationName.trim(),
            address = dto.address.trim(),
            city = dto.city.trim(),
            state = dto.state.trim(),
            eventStatus = if (eventStatus == EventLifecycleStatus.ATTENDED) existing.eventStatus else eventStatus,
            ticketStatus = if (ticketStatus == TicketStatus.PAID || ticketStatus == TicketStatus.BOUGHT || ticketStatus == TicketStatus.PARTIALLY_PAID) TicketStatus.NOT_BOUGHT else ticketStatus,
            ticketPriceCents = if (ticketStatus == TicketStatus.FREE) 0L else dto.ticketPriceCents,
            ticketQuantity = dto.ticketQuantity,
            ticketFeesCents = if (ticketStatus == TicketStatus.FREE) 0L else dto.ticketFeesCents,
            paymentMethod = paymentMethod,
            creditCardId = creditCardId,
            installmentsCount = dto.installmentsCount,
            updatedAt = now
        )
        val (updatedTemplateJson, updatedVersion, updatedHistoryJson) =
            RecurrenceEngine.buildUpdatedChecklistTemplate(
                existing = baseUpdated,
                newTitles = cleanTemplateChecklist,
                effectiveFromDateIso = effectiveFromIso
            )
        baseUpdated.copy(
            templateSubtasksJson = updatedTemplateJson,
            checklistTemplateVersion = updatedVersion,
            templateHistoryJson = updatedHistoryJson
        )
    }

    val isUpdate = existing != null
    val checklistSuffix = if (cleanTemplateChecklist.isNotEmpty()) " (${cleanTemplateChecklist.size} item(ns) no template)" else ""
    val detail = if (isUpdate) {
        "Série recorrente '$title' (${domain.label}) atualizada via entrada estruturada$checklistSuffix."
    } else {
        "Série recorrente '$title' (${domain.label}) criada via entrada estruturada$checklistSuffix."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.RECURRENCE,
        plan = OperationPlan.UpsertTaskRecurrence(entity),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = title,
        checklistItemsCount = cleanTemplateChecklist.size
    )
}

internal suspend fun prepareAndApplyProject(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredProjectData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.PROJECT, effectiveSource, effectiveCreatedAt, err)
    }
    val name = dto.name.trim()
    if (name.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.PROJECT, effectiveSource, effectiveCreatedAt, "Nome do projeto é obrigatório.")
    }
    val status = parseEnumStrict<ProjectStatus>(dto.status, "status")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.PROJECT, effectiveSource, effectiveCreatedAt, "Status de projeto inválido: '${dto.status}'.", name)
    val priority = parseEnumStrict<TaskPriority>(dto.priority, "priority")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.PROJECT, effectiveSource, effectiveCreatedAt, "Prioridade de projeto inválida: '${dto.priority}'.", name)

    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-proj-$opId"
    val existing = activeGateway.getProjectById(entityId)
    when {
        existing != null && opAction == StructuredOperationAction.CREATE ->
            return recordLocalConflict(activeGateway, opId, operation, StructuredEntityType.PROJECT, entityId, effectiveSource, effectiveCreatedAt, now, "Projeto '$entityId' já existe localmente; versão local preservada.", existing.name)
        existing == null && opAction == StructuredOperationAction.UPDATE ->
            return rejectReceipt(opId, operation, StructuredEntityType.PROJECT, effectiveSource, effectiveCreatedAt, "Projeto '$entityId' não encontrado localmente para atualização.", name)
    }

    val goalId = dto.goalId?.trim()?.takeIf { it.isNotEmpty() }
    if (goalId != null && !activeGateway.personalGoalExists(goalId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.PROJECT, effectiveSource, effectiveCreatedAt, "Objetivo pessoal vinculado '$goalId' não existe localmente.", name)
    }

    val entity = ProjectEntity(
        id = entityId,
        name = name,
        description = dto.description.trim(),
        deadlineAt = dto.deadlineAt,
        status = status,
        priority = priority,
        goalId = goalId,
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )
    val isUpdate = existing != null
    val detail = if (isUpdate) {
        "Projeto '$name' atualizado via entrada estruturada."
    } else {
        "Projeto '$name' criado via entrada estruturada."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.PROJECT,
        plan = OperationPlan.UpsertProject(entity),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = name
    )
}

internal suspend fun prepareAndApplyPersonalGoal(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredPersonalGoalData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, err)
    }
    val title = dto.title.trim()
    if (title.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, "Título do objetivo pessoal é obrigatório.")
    }
    if (dto.manualProgressPercent !in 0..100) {
        return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, "manualProgressPercent deve estar entre 0 e 100.", title)
    }
    val status = parseEnumStrict<GoalStatus>(dto.status, "status")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, "Status do objetivo inválido: '${dto.status}'.", title)
    val progressMode = parseEnumStrict<GoalProgressMode>(dto.progressMode, "progressMode")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, "progressMode inválido: '${dto.progressMode}'.", title)

    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-goal-$opId"
    val existing = activeGateway.getPersonalGoalById(entityId)
    when {
        existing != null && opAction == StructuredOperationAction.CREATE ->
            return recordLocalConflict(activeGateway, opId, operation, StructuredEntityType.PERSONAL_GOAL, entityId, effectiveSource, effectiveCreatedAt, now, "Objetivo pessoal '$entityId' já existe localmente; versão local preservada.", existing.title)
        existing == null && opAction == StructuredOperationAction.UPDATE ->
            return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, "Objetivo pessoal '$entityId' não encontrado localmente para atualização.", title)
    }

    val categoryId = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
    if (categoryId != null && !activeGateway.categoryExists(categoryId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.PERSONAL_GOAL, effectiveSource, effectiveCreatedAt, "Categoria vinculada '$categoryId' não existe localmente.", title)
    }

    val entity = PersonalGoalEntity(
        id = entityId,
        title = title,
        description = dto.description.trim(),
        categoryId = categoryId,
        targetDateAt = dto.targetDateAt,
        status = status,
        progressMode = progressMode,
        manualProgressPercent = dto.manualProgressPercent,
        completedAt = if (status == GoalStatus.COMPLETED) (dto.completedAt ?: existing?.completedAt ?: now) else null,
        notes = dto.notes.trim(),
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )
    val isUpdate = existing != null
    val detail = if (isUpdate) {
        "Objetivo pessoal '$title' atualizado via entrada estruturada."
    } else {
        "Objetivo pessoal '$title' criado via entrada estruturada."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.PERSONAL_GOAL,
        plan = OperationPlan.UpsertPersonalGoal(entity),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = title
    )
}
