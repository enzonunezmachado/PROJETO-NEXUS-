package com.nexus.app.data.backup

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import java.util.UUID

internal data class CoreAndScheduleRestoreEntities(
    val settings: List<SettingsEntity>,
    val categories: List<CategoryEntity>,
    val personalGoals: List<PersonalGoalEntity>,
    val projects: List<ProjectEntity>,
    val creditCards: List<CreditCardEntity>,
    val eventEntities: List<EventEntity>,
    val taskRecurrences: List<TaskRecurrenceEntity>,
    val tasks: List<TaskEntity>,
    val subtasks: List<SubtaskEntity>,
    val appointments: List<AppointmentEntity>,
    val recurrenceExceptions: List<RecurrenceExceptionEntity>,
    val scheduleChecklistItems: List<ScheduleChecklistItemEntity>,
    val validCategoryIds: Set<String>,
    val validPersonalGoalIds: Set<String>,
    val validProjectIds: Set<String>,
    val validCardIds: Set<String>,
    val validRecurrenceIds: Set<String>,
    val validEventIds: Set<String>,
    val validTaskIds: Set<String>,
    val validAppointmentIds: Set<String>
)

internal fun mapCoreAndScheduleForRestore(
    payload: NexusBackupPayload,
    now: Long
): CoreAndScheduleRestoreEntities {
    val settingsEntities = if (payload.settings.isNotEmpty()) {
        payload.settings.take(1).map { dto ->
            SettingsEntity(
                id = SettingsEntity.SINGLETON_ID,
                userName = dto.userName.ifBlank { "Enzo" },
                darkTheme = dto.darkTheme,
                declaredBalanceCents = dto.declaredBalanceCents,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }
    } else {
        listOf(
            SettingsEntity(
                id = SettingsEntity.SINGLETON_ID,
                userName = "Enzo",
                darkTheme = true,
                declaredBalanceCents = 0L,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    val categoryEntities = payload.categories
        .filter { it.name.isNotBlank() }
        .map { dto ->
            CategoryEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                name = dto.name.trim(),
                colorHex = dto.colorHex.ifBlank { "#9A9A9A" },
                scope = CategoryScope.fromStringOrDefault(dto.scope),
                isDefault = dto.isDefault,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validCategoryIds = categoryEntities.map { it.id }.toSet()

    val personalGoalEntities = payload.personalGoals
        .filter { it.title.isNotBlank() }
        .map { dto ->
            PersonalGoalEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                title = dto.title.trim(),
                description = dto.description,
                categoryId = dto.categoryId?.takeIf { it in validCategoryIds },
                targetDateAt = dto.targetDateAt,
                status = GoalStatus.fromStringOrDefault(dto.status),
                progressMode = GoalProgressMode.fromStringOrDefault(dto.progressMode),
                manualProgressPercent = dto.manualProgressPercent.coerceIn(0, 100),
                completedAt = dto.completedAt,
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validPersonalGoalIds = personalGoalEntities.map { it.id }.toSet()

    val projectEntities = payload.projects
        .filter { it.name.isNotBlank() }
        .map { dto ->
            ProjectEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                name = dto.name.trim(),
                description = dto.description,
                deadlineAt = dto.deadlineAt,
                status = ProjectStatus.fromStringOrDefault(dto.status),
                priority = TaskPriority.fromStringOrDefault(dto.priority),
                goalId = dto.goalId?.takeIf { it in validPersonalGoalIds },
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validProjectIds = projectEntities.map { it.id }.toSet()

    val cardEntities = payload.creditCards
        .filter { it.name.isNotBlank() }
        .map { dto ->
            CreditCardEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                name = dto.name.trim(),
                institution = dto.institution,
                totalLimitCents = dto.totalLimitCents,
                availableLimitCents = dto.availableLimitCents,
                closingDay = dto.closingDay.coerceIn(1, 31),
                dueDay = dto.dueDay.coerceIn(1, 31),
                colorHex = dto.colorHex.ifBlank { "#9A9A9A" },
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validCardIds = cardEntities.map { it.id }.toSet()

    val nonRecurringEventEntities = payload.events
        .filter { it.name.isNotBlank() && it.recurrenceId.isNullOrBlank() }
        .map { dto ->
            val start = if (dto.startAt > 0L) dto.startAt else now
            val end = if (dto.endAt >= start) dto.endAt else start + 3_600_000L
            EventEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                name = dto.name.trim(),
                description = dto.description,
                categoryId = dto.categoryId?.takeIf { it in validCategoryIds },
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
                creditCardId = dto.creditCardId?.takeIf { it in validCardIds },
                installmentsCount = dto.installmentsCount.coerceAtLeast(1),
                recurrenceId = null,
                occurrenceDateIso = null,
                coverUri = dto.coverUri,
                coverTintMonochrome = dto.coverTintMonochrome,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validParentEventIds = nonRecurringEventEntities.map { it.id }.toSet()

    val rawTaskRecurrenceEntities = payload.recurrences
        .filter { it.title.isNotBlank() }
        .map { dto ->
            TaskRecurrenceEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                title = dto.title.trim(),
                description = dto.description,
                projectId = dto.projectId?.takeIf { it in validProjectIds },
                categoryId = dto.categoryId?.takeIf { it in validCategoryIds },
                eventId = dto.eventId?.takeIf { it in validParentEventIds },
                goalId = dto.goalId?.takeIf { it in validPersonalGoalIds },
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
                creditCardId = dto.creditCardId?.takeIf { it in validCardIds },
                installmentsCount = dto.installmentsCount.coerceAtLeast(1),
                templateSubtasksJson = dto.templateSubtasksJson.ifBlank { "[]" },
                checklistTemplateVersion = dto.checklistTemplateVersion.coerceAtLeast(1),
                templateHistoryJson = dto.templateHistoryJson.ifBlank { "[]" },
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validRecurrenceIds = rawTaskRecurrenceEntities.map { it.id }.toSet()

    val seenEventRecurrenceKeys = mutableSetOf<Pair<String, String>>()
    val recurringEventEntities = payload.events
        .filter { it.name.isNotBlank() && !it.recurrenceId.isNullOrBlank() }
        .map { dto ->
            val rawRecId = dto.recurrenceId?.takeIf { it in validRecurrenceIds }
            val rawOccIso = dto.occurrenceDateIso?.takeIf { it.isNotBlank() }
            val keepRecLink = if (rawRecId != null && rawOccIso != null) {
                seenEventRecurrenceKeys.add(rawRecId to rawOccIso)
            } else {
                rawRecId != null
            }
            val start = if (dto.startAt > 0L) dto.startAt else now
            val end = if (dto.endAt >= start) dto.endAt else start + 3_600_000L
            EventEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                name = dto.name.trim(),
                description = dto.description,
                categoryId = dto.categoryId?.takeIf { it in validCategoryIds },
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
                creditCardId = dto.creditCardId?.takeIf { it in validCardIds },
                installmentsCount = dto.installmentsCount.coerceAtLeast(1),
                recurrenceId = if (keepRecLink) rawRecId else null,
                occurrenceDateIso = if (keepRecLink) rawOccIso else null,
                coverUri = dto.coverUri,
                coverTintMonochrome = dto.coverTintMonochrome,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val eventEntities = (nonRecurringEventEntities + recurringEventEntities).distinctBy { it.id }
    val validEventIds = eventEntities.map { it.id }.toSet()

    val seenTaskRecurrenceKeys = mutableSetOf<Pair<String, String>>()
    val taskEntities = payload.tasks
        .filter { it.title.isNotBlank() }
        .map { dto ->
            val rawRecId = dto.recurrenceId?.takeIf { it in validRecurrenceIds }
            val rawOccIso = dto.occurrenceDateIso?.takeIf { it.isNotBlank() }
            val keepRecLink = if (rawRecId != null && rawOccIso != null) {
                seenTaskRecurrenceKeys.add(rawRecId to rawOccIso)
            } else {
                rawRecId != null
            }
            TaskEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                title = dto.title.trim(),
                description = dto.description,
                projectId = dto.projectId?.takeIf { it in validProjectIds },
                categoryId = dto.categoryId?.takeIf { it in validCategoryIds },
                eventId = dto.eventId?.takeIf { it in validEventIds },
                goalId = dto.goalId?.takeIf { it in validPersonalGoalIds },
                priority = TaskPriority.fromStringOrDefault(dto.priority),
                status = TaskStatus.fromStringOrDefault(dto.status),
                dueAt = dto.dueAt,
                hasDueTime = dto.hasDueTime,
                notes = dto.notes,
                completedAt = dto.completedAt,
                recurrenceId = if (keepRecLink) rawRecId else null,
                occurrenceDateIso = if (keepRecLink) rawOccIso else null,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validTaskIds = taskEntities.map { it.id }.toSet()

    val subtaskEntities = payload.subtasks
        .filter { it.title.isNotBlank() && it.taskId in validTaskIds }
        .map { dto ->
            SubtaskEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                taskId = dto.taskId,
                title = dto.title.trim(),
                isCompleted = dto.isCompleted,
                sortOrder = dto.sortOrder,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    val subtasksByTaskId = subtaskEntities.groupBy { it.taskId }
    val taskRecurrenceEntities = rawTaskRecurrenceEntities.map { rec ->
        if (rec.domain == RecurrenceDomain.TASK &&
            (rec.templateSubtasksJson.isBlank() || rec.templateSubtasksJson.trim() == "[]")
        ) {
            val latestTask = taskEntities
                .filter { it.recurrenceId == rec.id }
                .maxWithOrNull(compareBy<TaskEntity> { it.occurrenceDateIso ?: "" }.thenBy { it.updatedAt })
            val templateTitles = latestTask
                ?.let { subtasksByTaskId[it.id] }
                .orEmpty()
                .sortedBy { it.sortOrder }
                .map { it.title }
            if (templateTitles.isNotEmpty()) {
                rec.copy(templateSubtasksJson = RecurrenceEngine.serializeChecklistTemplate(templateTitles))
            } else {
                rec
            }
        } else {
            rec
        }
    }

    val seenAppointmentRecurrenceKeys = mutableSetOf<Pair<String, String>>()
    val appointmentEntities = payload.appointments
        .filter { it.title.isNotBlank() }
        .map { dto ->
            val rawRecId = dto.recurrenceId?.takeIf { it in validRecurrenceIds }
            val rawOccIso = dto.occurrenceDateIso?.takeIf { it.isNotBlank() }
            val keepRecLink = if (rawRecId != null && rawOccIso != null) {
                seenAppointmentRecurrenceKeys.add(rawRecId to rawOccIso)
            } else {
                rawRecId != null
            }
            val start = if (dto.startAt > 0L) dto.startAt else now
            val end = if (dto.endAt >= start) dto.endAt else start + 3_600_000L
            AppointmentEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                title = dto.title.trim(),
                description = dto.description,
                categoryId = dto.categoryId?.takeIf { it in validCategoryIds },
                eventId = dto.eventId?.takeIf { it in validEventIds },
                startAt = start,
                endAt = end,
                isAllDay = dto.isAllDay,
                location = dto.location,
                link = dto.link,
                recurrenceId = if (keepRecLink) rawRecId else null,
                occurrenceDateIso = if (keepRecLink) rawOccIso else null,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validAppointmentIds = appointmentEntities.map { it.id }.toSet()

    val recurrenceExceptionEntities = payload.recurrenceExceptions
        .filter { it.recurrenceId in validRecurrenceIds && it.occurrenceDateIso.isNotBlank() }
        .map { dto ->
            RecurrenceExceptionEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                recurrenceId = dto.recurrenceId,
                occurrenceDateIso = dto.occurrenceDateIso,
                exceptionType = RecurrenceExceptionType.fromStringOrDefault(dto.exceptionType),
                overrideTitle = dto.overrideTitle,
                overrideDueAt = dto.overrideDueAt,
                overrideEndAt = dto.overrideEndAt,
                overrideDescription = dto.overrideDescription,
                overrideLocation = dto.overrideLocation,
                overrideLink = dto.overrideLink,
                overrideIsAllDay = dto.overrideIsAllDay,
                taskId = dto.taskId?.takeIf { it in validTaskIds },
                appointmentId = dto.appointmentId?.takeIf { it in validAppointmentIds },
                eventId = dto.eventId?.takeIf { it in validEventIds },
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }
        .distinctBy { it.id }
        .distinctBy { it.recurrenceId to it.occurrenceDateIso }

    val scheduleChecklistEntities = payload.scheduleChecklistItems
        .filter { dto ->
            if (dto.title.isBlank()) return@filter false
            val validAppt = dto.appointmentId?.takeIf { it in validAppointmentIds }
            val validEvent = dto.eventId?.takeIf { it in validEventIds }
            (validAppt != null) xor (validEvent != null)
        }
        .map { dto ->
            ScheduleChecklistItemEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                appointmentId = dto.appointmentId?.takeIf { it in validAppointmentIds },
                eventId = dto.eventId?.takeIf { it in validEventIds },
                title = dto.title.trim(),
                isCompleted = dto.isCompleted,
                sortOrder = dto.sortOrder.coerceAtLeast(0),
                templateVersion = dto.templateVersion.coerceAtLeast(1),
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    return CoreAndScheduleRestoreEntities(
        settings = settingsEntities,
        categories = categoryEntities,
        personalGoals = personalGoalEntities,
        projects = projectEntities,
        creditCards = cardEntities,
        eventEntities = eventEntities,
        taskRecurrences = taskRecurrenceEntities,
        tasks = taskEntities,
        subtasks = subtaskEntities,
        appointments = appointmentEntities,
        recurrenceExceptions = recurrenceExceptionEntities,
        scheduleChecklistItems = scheduleChecklistEntities,
        validCategoryIds = validCategoryIds,
        validPersonalGoalIds = validPersonalGoalIds,
        validProjectIds = validProjectIds,
        validCardIds = validCardIds,
        validRecurrenceIds = validRecurrenceIds,
        validEventIds = validEventIds,
        validTaskIds = validTaskIds,
        validAppointmentIds = validAppointmentIds
    )
}
