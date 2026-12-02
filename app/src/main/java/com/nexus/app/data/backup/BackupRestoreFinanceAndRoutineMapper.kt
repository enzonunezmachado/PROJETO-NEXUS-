package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.BudgetEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.GoalProgressLogEntity
import com.nexus.app.data.db.entity.InstallmentPurchaseEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TransactionType
import java.util.UUID

internal data class FinanceAndRoutineRestoreEntities(
    val statements: List<CreditCardStatementEntity>,
    val installmentPurchases: List<InstallmentPurchaseEntity>,
    val recurringRules: List<RecurringRuleEntity>,
    val transactions: List<TransactionEntity>,
    val loans: List<LoanEntity>,
    val budgets: List<BudgetEntity>,
    val financialGoals: List<FinancialGoalEntity>,
    val auditHistory: List<AuditHistoryEntity>,
    val errorLogs: List<ErrorLogEntity>,
    val reminders: List<ReminderEntity>,
    val routineSettings: List<RoutineAssistantSettingsEntity>,
    val briefingHistory: List<BriefingHistoryEntity>,
    val personalizationSettings: List<PersonalizationSettingsEntity>,
    val quotes: List<QuoteEntity>,
    val goalMilestones: List<GoalMilestoneEntity>,
    val goalProgressLogs: List<GoalProgressLogEntity>
)

internal fun mapFinanceAndRoutineForRestore(
    payload: NexusBackupPayload,
    core: CoreAndScheduleRestoreEntities,
    now: Long
): FinanceAndRoutineRestoreEntities {
    val statementEntities = payload.creditCardStatements
        .filter { it.creditCardId in core.validCardIds && it.yearMonth.isNotBlank() }
        .map { dto ->
            CreditCardStatementEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                creditCardId = dto.creditCardId,
                yearMonth = dto.yearMonth,
                closingAt = dto.closingAt,
                dueAt = dto.dueAt,
                status = StatementStatus.fromStringOrDefault(dto.status),
                paidAt = dto.paidAt,
                paidAmountCents = dto.paidAmountCents,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
        .distinctBy { it.creditCardId to it.yearMonth }
    val validStatementIds = statementEntities.map { it.id }.toSet()

    val installmentPurchaseEntities = payload.installmentPurchases
        .filter { it.description.isNotBlank() }
        .map { dto ->
            InstallmentPurchaseEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                description = dto.description.trim(),
                totalAmountCents = dto.totalAmountCents,
                installmentsCount = dto.installmentsCount.coerceAtLeast(1),
                installmentAmountCents = dto.installmentAmountCents,
                firstDueAt = if (dto.firstDueAt > 0L) dto.firstDueAt else now,
                creditCardId = dto.creditCardId?.takeIf { it in core.validCardIds },
                categoryId = dto.categoryId?.takeIf { it in core.validCategoryIds },
                eventId = dto.eventId?.takeIf { it in core.validEventIds },
                projectId = dto.projectId?.takeIf { it in core.validProjectIds },
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validPurchaseIds = installmentPurchaseEntities.map { it.id }.toSet()

    val recurringRuleEntities = payload.recurringRules
        .filter { it.title.isNotBlank() }
        .map { dto ->
            RecurringRuleEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                title = dto.title.trim(),
                type = TransactionType.fromStringOrDefault(dto.type),
                amountCents = dto.amountCents,
                categoryId = dto.categoryId?.takeIf { it in core.validCategoryIds },
                paymentMethod = PaymentMethod.fromStringOrDefault(dto.paymentMethod),
                creditCardId = dto.creditCardId?.takeIf { it in core.validCardIds },
                frequency = RecurrenceFrequency.fromStringOrDefault(dto.frequency),
                customIntervalDays = dto.customIntervalDays.coerceAtLeast(1),
                startAt = if (dto.startAt > 0L) dto.startAt else now,
                endAt = dto.endAt,
                maxOccurrences = dto.maxOccurrences,
                isActive = dto.isActive,
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
    val validRuleIds = recurringRuleEntities.map { it.id }.toSet()

    val transactionEntities = payload.transactions
        .filter { it.description.isNotBlank() }
        .map { dto ->
            val validRule = dto.recurringRuleId?.takeIf { it in validRuleIds }
            TransactionEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                type = TransactionType.fromStringOrDefault(dto.type),
                description = dto.description.trim(),
                amountCents = dto.amountCents,
                categoryId = dto.categoryId?.takeIf { it in core.validCategoryIds },
                status = FinancialStatus.fromStringOrDefault(dto.status),
                paymentMethod = PaymentMethod.fromStringOrDefault(dto.paymentMethod),
                occurredAt = if (dto.occurredAt > 0L) dto.occurredAt else now,
                dueAt = dto.dueAt,
                settledAt = dto.settledAt,
                projectId = dto.projectId?.takeIf { it in core.validProjectIds },
                eventId = dto.eventId?.takeIf { it in core.validEventIds },
                taskId = dto.taskId?.takeIf { it in core.validTaskIds },
                eventCostType = dto.eventCostType?.let { EventCostType.fromStringOrDefault(it) },
                isTicketObligation = dto.isTicketObligation,
                creditCardId = dto.creditCardId?.takeIf { it in core.validCardIds },
                statementId = dto.statementId?.takeIf { it in validStatementIds },
                installmentPurchaseId = dto.installmentPurchaseId?.takeIf { it in validPurchaseIds },
                installmentNumber = dto.installmentNumber,
                installmentsTotal = dto.installmentsTotal,
                recurringRuleId = validRule,
                occurrenceIndex = if (validRule != null) dto.occurrenceIndex else null,
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    val loanEntities = payload.loans
        .filter { it.creditor.isNotBlank() }
        .map { dto ->
            LoanEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                creditor = dto.creditor.trim(),
                originalAmountCents = dto.originalAmountCents,
                contractedAmountCents = dto.contractedAmountCents,
                installmentsTotal = dto.installmentsTotal.coerceAtLeast(1),
                installmentAmountCents = dto.installmentAmountCents,
                paidInstallments = dto.paidInstallments.coerceAtLeast(0),
                nextDueAt = dto.nextDueAt,
                remainingBalanceCents = dto.remainingBalanceCents.coerceAtLeast(0L),
                finalDateAt = dto.finalDateAt,
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    val budgetEntities = payload.budgets
        .filter { it.categoryId in core.validCategoryIds && it.yearMonth.isNotBlank() }
        .map { dto ->
            BudgetEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                categoryId = dto.categoryId,
                yearMonth = dto.yearMonth,
                limitCents = dto.limitCents.coerceAtLeast(0L),
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }
        .distinctBy { it.categoryId to it.yearMonth }

    val goalEntities = payload.financialGoals
        .filter { it.name.isNotBlank() }
        .map { dto ->
            FinancialGoalEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                name = dto.name.trim(),
                targetAmountCents = dto.targetAmountCents.coerceAtLeast(1L),
                currentAmountCents = dto.currentAmountCents.coerceAtLeast(0L),
                deadlineAt = dto.deadlineAt,
                categoryId = dto.categoryId?.takeIf { it in core.validCategoryIds },
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    val auditEntities = payload.auditHistory.map { dto ->
        AuditHistoryEntity(
            id = dto.id.ifBlank { UUID.randomUUID().toString() },
            entityType = dto.entityType,
            entityId = dto.entityId,
            action = dto.action,
            summary = dto.summary,
            occurredAt = if (dto.occurredAt > 0L) dto.occurredAt else now,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
    }.distinctBy { it.id }

    val errorLogEntities = payload.errorLogs.map { dto ->
        ErrorLogEntity(
            id = dto.id.ifBlank { UUID.randomUUID().toString() },
            source = dto.source.ifBlank { "Backup" },
            message = dto.message,
            stackTrace = dto.stackTrace,
            occurredAt = if (dto.occurredAt > 0L) dto.occurredAt else now,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
    }.distinctBy { it.id }

    val reminderEntities = payload.reminders
        .filter { it.sourceId.isNotBlank() && it.title.isNotBlank() }
        .map { dto ->
            ReminderEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                sourceType = ReminderSourceType.fromStringOrDefault(dto.sourceType),
                sourceId = dto.sourceId,
                category = ReminderCategory.fromStringOrDefault(dto.category),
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
        }
        .distinctBy { it.id }
        .distinctBy { Triple(it.sourceType, it.sourceId, it.category) }

    val routineSettingsEntities = if (payload.routineSettings.isNotEmpty()) {
        payload.routineSettings.take(1).map { dto ->
            RoutineAssistantSettingsEntity(
                id = RoutineAssistantSettingsEntity.SINGLETON_ID,
                notificationsEnabled = dto.notificationsEnabled,
                scheduleChannelEnabled = dto.scheduleChannelEnabled,
                financeChannelEnabled = dto.financeChannelEnabled,
                eventsChannelEnabled = dto.eventsChannelEnabled,
                routineChannelEnabled = dto.routineChannelEnabled,
                morningBriefingEnabled = dto.morningBriefingEnabled,
                morningBriefingHour = dto.morningBriefingHour.coerceIn(0, 23),
                morningBriefingMinute = dto.morningBriefingMinute.coerceIn(0, 59),
                nightReviewEnabled = dto.nightReviewEnabled,
                nightReviewHour = dto.nightReviewHour.coerceIn(0, 23),
                nightReviewMinute = dto.nightReviewMinute.coerceIn(0, 59),
                quietHoursEnabled = dto.quietHoursEnabled,
                quietHoursStartHour = dto.quietHoursStartHour.coerceIn(0, 23),
                quietHoursStartMinute = dto.quietHoursStartMinute.coerceIn(0, 59),
                quietHoursEndHour = dto.quietHoursEndHour.coerceIn(0, 23),
                quietHoursEndMinute = dto.quietHoursEndMinute.coerceIn(0, 59),
                defaultTaskReminderMinutes = dto.defaultTaskReminderMinutes.coerceAtLeast(0),
                defaultAppointmentReminderMinutes = dto.defaultAppointmentReminderMinutes.coerceAtLeast(0),
                defaultEventReminderMinutes = dto.defaultEventReminderMinutes.coerceAtLeast(0),
                defaultFinanceReminderMinutes = dto.defaultFinanceReminderMinutes.coerceAtLeast(0),
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }
    } else {
        listOf(RoutineAssistantSettingsEntity(createdAt = now, updatedAt = now))
    }

    val briefingHistoryEntities = payload.briefingHistory
        .filter { it.dateIso.isNotBlank() }
        .map { dto ->
            BriefingHistoryEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                briefingType = BriefingType.fromStringOrDefault(dto.briefingType),
                dateIso = dto.dateIso,
                summaryText = dto.summaryText,
                tasksCount = dto.tasksCount.coerceAtLeast(0),
                appointmentsCount = dto.appointmentsCount.coerceAtLeast(0),
                billsDueCount = dto.billsDueCount.coerceAtLeast(0),
                overdueCount = dto.overdueCount.coerceAtLeast(0),
                reviewedAt = dto.reviewedAt,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }
        .distinctBy { it.id }
        .distinctBy { it.briefingType to it.dateIso }

    val personalizationEntities = if (payload.personalizationSettings.isNotEmpty()) {
        payload.personalizationSettings.take(1).map { dto ->
            PersonalizationSettingsEntity(
                id = PersonalizationSettingsEntity.SINGLETON_ID,
                greetingEnabled = dto.greetingEnabled,
                greetingTemplate = dto.greetingTemplate.ifBlank { "AUTO" },
                dateFormatPattern = NexusDateFormat.fromStringOrDefault(dto.dateFormatPattern),
                showDailyQuoteOnDashboard = dto.showDailyQuoteOnDashboard,
                compactDashboardMode = dto.compactDashboardMode,
                showMetricSummaryOnDashboard = dto.showMetricSummaryOnDashboard,
                dashboardBlocksJson = dto.dashboardBlocksJson,
                lastQuoteDateIso = dto.lastQuoteDateIso,
                lastQuoteId = dto.lastQuoteId,
                previousQuoteId = dto.previousQuoteId,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }
    } else {
        listOf(PersonalizationSettingsEntity(createdAt = now, updatedAt = now))
    }

    val quoteEntities = payload.quotes
        .filter { it.text.isNotBlank() }
        .map { dto ->
            QuoteEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                text = dto.text.trim(),
                author = dto.author.trim(),
                isActive = dto.isActive,
                lastShownDateIso = dto.lastShownDateIso,
                shownCount = dto.shownCount.coerceAtLeast(0),
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    val goalMilestoneEntities = payload.goalMilestones
        .filter { it.title.isNotBlank() && it.goalId in core.validPersonalGoalIds }
        .map { dto ->
            GoalMilestoneEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                goalId = dto.goalId,
                title = dto.title.trim(),
                description = dto.description,
                dueAt = dto.dueAt,
                isCompleted = dto.isCompleted,
                completedAt = dto.completedAt,
                sortOrder = dto.sortOrder,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    val goalProgressLogEntities = payload.goalProgressLogs
        .filter { it.goalId in core.validPersonalGoalIds }
        .map { dto ->
            GoalProgressLogEntity(
                id = dto.id.ifBlank { UUID.randomUUID().toString() },
                goalId = dto.goalId,
                progressPercent = dto.progressPercent.coerceIn(0, 100),
                note = dto.note,
                recordedAt = if (dto.recordedAt > 0L) dto.recordedAt else now,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        }.distinctBy { it.id }

    return FinanceAndRoutineRestoreEntities(
        statements = statementEntities,
        installmentPurchases = installmentPurchaseEntities,
        recurringRules = recurringRuleEntities,
        transactions = transactionEntities,
        loans = loanEntities,
        budgets = budgetEntities,
        financialGoals = goalEntities,
        auditHistory = auditEntities,
        errorLogs = errorLogEntities,
        reminders = reminderEntities,
        routineSettings = routineSettingsEntities,
        briefingHistory = briefingHistoryEntities,
        personalizationSettings = personalizationEntities,
        quotes = quoteEntities,
        goalMilestones = goalMilestoneEntities,
        goalProgressLogs = goalProgressLogEntities
    )
}
