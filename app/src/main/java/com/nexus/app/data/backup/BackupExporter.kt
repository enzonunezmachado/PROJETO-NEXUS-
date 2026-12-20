package com.nexus.app.data.backup

import com.nexus.app.BuildConfig
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.events.NotyrEventBudgetStore
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.domain.model.MarketAlertRules
import com.nexus.app.domain.model.MarketAssetCatalog
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

internal suspend fun exportBackupToJson(
    storage: BackupStorageGateway,
    tolerantJson: Json,
    marketWatchlistRepository: MarketWatchlistRepository?,
    marketAlertRepository: MarketAlertRepository?
): String {
    val now = DateTimeUtils.nowEpochMillis()
    val payload = NexusBackupPayload(
        formatVersion = NexusBackupPayload.CURRENT_FORMAT_VERSION,
        appVersion = BuildConfig.VERSION_NAME,
        exportedAt = DateTimeUtils.toIsoUtc(now),
        databaseVersion = NexusDatabase.DATABASE_VERSION,
        settings = storage.getSettings().map {
            SettingsBackupDto(
                id = it.id,
                userName = it.userName,
                darkTheme = it.darkTheme,
                declaredBalanceCents = it.declaredBalanceCents,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        categories = storage.getCategories().map {
            CategoryBackupDto(
                id = it.id,
                name = it.name,
                colorHex = it.colorHex,
                scope = it.scope.name,
                isDefault = it.isDefault,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        projects = storage.getProjects().map {
            ProjectBackupDto(
                id = it.id,
                name = it.name,
                description = it.description,
                deadlineAt = it.deadlineAt,
                status = it.status.name,
                priority = it.priority.name,
                goalId = it.goalId,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        events = storage.getEvents().map {
            EventBackupDto(
                id = it.id,
                name = it.name,
                description = it.description,
                categoryId = it.categoryId,
                startAt = it.startAt,
                endAt = it.endAt,
                isAllDay = it.isAllDay,
                officialLink = it.officialLink,
                ticketLink = it.ticketLink,
                locationName = it.locationName,
                address = it.address,
                city = it.city,
                state = it.state,
                notes = it.notes,
                eventStatus = it.eventStatus.name,
                ticketStatus = it.ticketStatus.name,
                ticketPriceCents = it.ticketPriceCents,
                ticketQuantity = it.ticketQuantity,
                ticketFeesCents = it.ticketFeesCents,
                ticketTotalCents = it.ticketTotalCents,
                ticketPurchaseDate = it.ticketPurchaseDate,
                ticketDueDate = it.ticketDueDate,
                paymentMethod = it.paymentMethod.name,
                creditCardId = it.creditCardId,
                installmentsCount = it.installmentsCount,
                recurrenceId = it.recurrenceId,
                occurrenceDateIso = it.occurrenceDateIso,
                coverUri = it.coverUri,
                coverTintMonochrome = it.coverTintMonochrome,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        tasks = storage.getTasks().map {
            TaskBackupDto(
                id = it.id,
                title = it.title,
                description = it.description,
                projectId = it.projectId,
                categoryId = it.categoryId,
                eventId = it.eventId,
                goalId = it.goalId,
                priority = it.priority.name,
                status = it.status.name,
                dueAt = it.dueAt,
                hasDueTime = it.hasDueTime,
                notes = it.notes,
                completedAt = it.completedAt,
                recurrenceId = it.recurrenceId,
                occurrenceDateIso = it.occurrenceDateIso,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        subtasks = storage.getSubtasks().map {
            SubtaskBackupDto(
                id = it.id,
                taskId = it.taskId,
                title = it.title,
                isCompleted = it.isCompleted,
                sortOrder = it.sortOrder,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        appointments = storage.getAppointments().map {
            AppointmentBackupDto(
                id = it.id,
                title = it.title,
                description = it.description,
                categoryId = it.categoryId,
                eventId = it.eventId,
                startAt = it.startAt,
                endAt = it.endAt,
                isAllDay = it.isAllDay,
                location = it.location,
                link = it.link,
                recurrenceId = it.recurrenceId,
                occurrenceDateIso = it.occurrenceDateIso,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        creditCards = storage.getCreditCards().map {
            CreditCardBackupDto(
                id = it.id,
                name = it.name,
                institution = it.institution,
                totalLimitCents = it.totalLimitCents,
                availableLimitCents = it.availableLimitCents,
                closingDay = it.closingDay,
                dueDay = it.dueDay,
                colorHex = it.colorHex,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        creditCardStatements = storage.getCreditCardStatements().map {
            CreditCardStatementBackupDto(
                id = it.id,
                creditCardId = it.creditCardId,
                yearMonth = it.yearMonth,
                closingAt = it.closingAt,
                dueAt = it.dueAt,
                status = it.status.name,
                paidAt = it.paidAt,
                paidAmountCents = it.paidAmountCents,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        installmentPurchases = storage.getInstallmentPurchases().map {
            InstallmentPurchaseBackupDto(
                id = it.id,
                description = it.description,
                totalAmountCents = it.totalAmountCents,
                installmentsCount = it.installmentsCount,
                installmentAmountCents = it.installmentAmountCents,
                firstDueAt = it.firstDueAt,
                creditCardId = it.creditCardId,
                categoryId = it.categoryId,
                eventId = it.eventId,
                projectId = it.projectId,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        recurringRules = storage.getRecurringRules().map {
            RecurringRuleBackupDto(
                id = it.id,
                title = it.title,
                type = it.type.name,
                amountCents = it.amountCents,
                categoryId = it.categoryId,
                paymentMethod = it.paymentMethod.name,
                creditCardId = it.creditCardId,
                frequency = it.frequency.name,
                customIntervalDays = it.customIntervalDays,
                startAt = it.startAt,
                endAt = it.endAt,
                maxOccurrences = it.maxOccurrences,
                isActive = it.isActive,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        transactions = storage.getTransactions().map {
            TransactionBackupDto(
                id = it.id,
                type = it.type.name,
                description = it.description,
                amountCents = it.amountCents,
                categoryId = it.categoryId,
                status = it.status.name,
                paymentMethod = it.paymentMethod.name,
                occurredAt = it.occurredAt,
                dueAt = it.dueAt,
                settledAt = it.settledAt,
                projectId = it.projectId,
                eventId = it.eventId,
                taskId = it.taskId,
                eventCostType = it.eventCostType?.name,
                isTicketObligation = it.isTicketObligation,
                creditCardId = it.creditCardId,
                statementId = it.statementId,
                installmentPurchaseId = it.installmentPurchaseId,
                installmentNumber = it.installmentNumber,
                installmentsTotal = it.installmentsTotal,
                recurringRuleId = it.recurringRuleId,
                occurrenceIndex = it.occurrenceIndex,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        loans = storage.getLoans().map {
            LoanBackupDto(
                id = it.id,
                creditor = it.creditor,
                originalAmountCents = it.originalAmountCents,
                contractedAmountCents = it.contractedAmountCents,
                installmentsTotal = it.installmentsTotal,
                installmentAmountCents = it.installmentAmountCents,
                paidInstallments = it.paidInstallments,
                nextDueAt = it.nextDueAt,
                remainingBalanceCents = it.remainingBalanceCents,
                finalDateAt = it.finalDateAt,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        budgets = storage.getBudgets().map {
            BudgetBackupDto(
                id = it.id,
                categoryId = it.categoryId,
                yearMonth = it.yearMonth,
                limitCents = it.limitCents,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        financialGoals = storage.getFinancialGoals().map {
            FinancialGoalBackupDto(
                id = it.id,
                name = it.name,
                targetAmountCents = it.targetAmountCents,
                currentAmountCents = it.currentAmountCents,
                deadlineAt = it.deadlineAt,
                categoryId = it.categoryId,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        auditHistory = storage.getAuditHistory().map {
            AuditHistoryBackupDto(
                id = it.id,
                entityType = it.entityType,
                entityId = it.entityId,
                action = it.action,
                summary = it.summary,
                occurredAt = it.occurredAt,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        errorLogs = storage.getErrorLogs().map {
            ErrorLogBackupDto(
                id = it.id,
                source = it.source,
                message = it.message,
                stackTrace = it.stackTrace,
                occurredAt = it.occurredAt,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        reminders = storage.getReminders().map {
            ReminderBackupDto(
                id = it.id,
                sourceType = it.sourceType.name,
                sourceId = it.sourceId,
                category = it.category.name,
                title = it.title,
                message = it.message,
                triggerAt = it.triggerAt,
                originalDueAt = it.originalDueAt,
                minutesBefore = it.minutesBefore,
                channelId = it.channelId,
                status = it.status.name,
                snoozedUntil = it.snoozedUntil,
                isExactScheduled = it.isExactScheduled,
                firedAt = it.firedAt,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        routineSettings = storage.getRoutineSettings().map {
            RoutineAssistantSettingsBackupDto(
                id = it.id,
                notificationsEnabled = it.notificationsEnabled,
                scheduleChannelEnabled = it.scheduleChannelEnabled,
                financeChannelEnabled = it.financeChannelEnabled,
                eventsChannelEnabled = it.eventsChannelEnabled,
                routineChannelEnabled = it.routineChannelEnabled,
                morningBriefingEnabled = it.morningBriefingEnabled,
                morningBriefingHour = it.morningBriefingHour,
                morningBriefingMinute = it.morningBriefingMinute,
                nightReviewEnabled = it.nightReviewEnabled,
                nightReviewHour = it.nightReviewHour,
                nightReviewMinute = it.nightReviewMinute,
                quietHoursEnabled = it.quietHoursEnabled,
                quietHoursStartHour = it.quietHoursStartHour,
                quietHoursStartMinute = it.quietHoursStartMinute,
                quietHoursEndHour = it.quietHoursEndHour,
                quietHoursEndMinute = it.quietHoursEndMinute,
                defaultTaskReminderMinutes = it.defaultTaskReminderMinutes,
                defaultAppointmentReminderMinutes = it.defaultAppointmentReminderMinutes,
                defaultEventReminderMinutes = it.defaultEventReminderMinutes,
                defaultFinanceReminderMinutes = it.defaultFinanceReminderMinutes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        briefingHistory = storage.getBriefingHistory().map {
            BriefingHistoryBackupDto(
                id = it.id,
                briefingType = it.briefingType.name,
                dateIso = it.dateIso,
                summaryText = it.summaryText,
                tasksCount = it.tasksCount,
                appointmentsCount = it.appointmentsCount,
                billsDueCount = it.billsDueCount,
                overdueCount = it.overdueCount,
                reviewedAt = it.reviewedAt,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        personalizationSettings = storage.getPersonalizationSettings().map {
            PersonalizationSettingsBackupDto(
                id = it.id,
                greetingEnabled = it.greetingEnabled,
                greetingTemplate = it.greetingTemplate,
                dateFormatPattern = it.dateFormatPattern.name,
                showDailyQuoteOnDashboard = it.showDailyQuoteOnDashboard,
                compactDashboardMode = it.compactDashboardMode,
                showMetricSummaryOnDashboard = it.showMetricSummaryOnDashboard,
                dashboardBlocksJson = it.dashboardBlocksJson,
                lastQuoteDateIso = it.lastQuoteDateIso,
                lastQuoteId = it.lastQuoteId,
                previousQuoteId = it.previousQuoteId,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        quotes = storage.getQuotes().map {
            QuoteBackupDto(
                id = it.id,
                text = it.text,
                author = it.author,
                isActive = it.isActive,
                lastShownDateIso = it.lastShownDateIso,
                shownCount = it.shownCount,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        personalGoals = storage.getPersonalGoals().map {
            PersonalGoalBackupDto(
                id = it.id,
                title = it.title,
                description = it.description,
                categoryId = it.categoryId,
                targetDateAt = it.targetDateAt,
                status = it.status.name,
                progressMode = it.progressMode.name,
                manualProgressPercent = it.manualProgressPercent,
                completedAt = it.completedAt,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        goalMilestones = storage.getGoalMilestones().map {
            GoalMilestoneBackupDto(
                id = it.id,
                goalId = it.goalId,
                title = it.title,
                description = it.description,
                dueAt = it.dueAt,
                isCompleted = it.isCompleted,
                completedAt = it.completedAt,
                sortOrder = it.sortOrder,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        goalProgressLogs = storage.getGoalProgressLogs().map {
            GoalProgressLogBackupDto(
                id = it.id,
                goalId = it.goalId,
                progressPercent = it.progressPercent,
                note = it.note,
                recordedAt = it.recordedAt,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        recurrences = storage.getTaskRecurrences().map {
            TaskRecurrenceBackupDto(
                id = it.id,
                title = it.title,
                description = it.description,
                projectId = it.projectId,
                categoryId = it.categoryId,
                eventId = it.eventId,
                goalId = it.goalId,
                priority = it.priority.name,
                notes = it.notes,
                hasDueTime = it.hasDueTime,
                dueTimeMinutesOfDay = it.dueTimeMinutesOfDay,
                reminderMinutesBefore = it.reminderMinutesBefore,
                frequency = it.frequency.name,
                customIntervalDays = it.customIntervalDays,
                weekdaysMask = it.weekdaysMask,
                startDateIso = it.startDateIso,
                endDateIso = it.endDateIso,
                maxOccurrences = it.maxOccurrences,
                isActive = it.isActive,
                domain = it.domain.name,
                isAllDay = it.isAllDay,
                durationMillis = it.durationMillis,
                location = it.location,
                link = it.link,
                officialLink = it.officialLink,
                ticketLink = it.ticketLink,
                locationName = it.locationName,
                address = it.address,
                city = it.city,
                state = it.state,
                eventStatus = it.eventStatus.name,
                ticketStatus = it.ticketStatus.name,
                ticketPriceCents = it.ticketPriceCents,
                ticketQuantity = it.ticketQuantity,
                ticketFeesCents = it.ticketFeesCents,
                paymentMethod = it.paymentMethod.name,
                creditCardId = it.creditCardId,
                installmentsCount = it.installmentsCount,
                templateSubtasksJson = it.templateSubtasksJson,
                checklistTemplateVersion = it.checklistTemplateVersion,
                templateHistoryJson = it.templateHistoryJson,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        recurrenceExceptions = storage.getRecurrenceExceptions().map {
            RecurrenceExceptionBackupDto(
                id = it.id,
                recurrenceId = it.recurrenceId,
                occurrenceDateIso = it.occurrenceDateIso,
                exceptionType = it.exceptionType.name,
                overrideTitle = it.overrideTitle,
                overrideDueAt = it.overrideDueAt,
                overrideEndAt = it.overrideEndAt,
                overrideDescription = it.overrideDescription,
                overrideLocation = it.overrideLocation,
                overrideLink = it.overrideLink,
                overrideIsAllDay = it.overrideIsAllDay,
                taskId = it.taskId,
                appointmentId = it.appointmentId,
                eventId = it.eventId,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        scheduleChecklistItems = storage.getScheduleChecklistItems().map {
            ScheduleChecklistItemBackupDto(
                id = it.id,
                appointmentId = it.appointmentId,
                eventId = it.eventId,
                title = it.title,
                isCompleted = it.isCompleted,
                sortOrder = it.sortOrder,
                templateVersion = it.templateVersion,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        marketConfig = exportMarketConfigDto(marketWatchlistRepository, marketAlertRepository),
        notyrCrmState = NotyrCrmStore.state.value.takeIf {
            it.leads.isNotEmpty() || it.spreadsheetUrl.isNotBlank() || it.savedTabs.isNotEmpty()
        },
        notyrEventBudgets = NotyrEventBudgetStore.budgets.value,
        notyrWellnessState = NotyrWellnessStore.snapshotForBackup()
    )
    return tolerantJson.encodeToString(payload)
}

internal fun exportMarketConfigDto(
    marketWatchlistRepository: MarketWatchlistRepository?,
    marketAlertRepository: MarketAlertRepository?
): MarketBackupConfigDto? {
    if (marketWatchlistRepository == null && marketAlertRepository == null) return null
    val favorites = marketWatchlistRepository?.favoriteCodes?.value
    val alerts = marketAlertRepository?.alerts?.value?.map { alert ->
        val descriptor = MarketAssetCatalog.findByCode(alert.assetCode)
        MarketPriceAlertBackupDto(
            id = alert.id,
            assetCode = alert.assetCode,
            condition = alert.condition.name,
            targetPrice = alert.targetPrice,
            currencyOrUnit = descriptor?.let { MarketAlertRules.unitLabelFor(it) }.orEmpty(),
            isActive = alert.isActive,
            status = alert.status.name,
            createdAtEpochMs = alert.createdAtEpochMs,
            updatedAtEpochMs = alert.updatedAtEpochMs,
            triggeredAtEpochMs = alert.triggeredAtEpochMs,
            triggeredPrice = alert.triggeredPrice,
            triggeredQuoteSource = alert.triggeredQuoteSource,
            triggeredQuoteTimestampEpochMs = alert.triggeredQuoteTimestampEpochMs,
            awaitingConditionReset = alert.awaitingConditionReset,
            lastEvaluatedQuoteFetchedAtEpochMs = alert.lastEvaluatedQuoteFetchedAtEpochMs
        )
    }
    return MarketBackupConfigDto(
        configVersion = MarketBackupConfigDto.CURRENT_MARKET_CONFIG_VERSION,
        favoriteAssetCodes = favorites,
        priceAlerts = alerts
    )
}

internal suspend fun exportFinancialCsvString(storage: BackupStorageGateway): String {
    val transactions = storage.getTransactions()
    val categories = storage.getCategories().associateBy { it.id }
    val projects = storage.getProjects().associateBy { it.id }
    val events = storage.getEvents().associateBy { it.id }
    val cards = storage.getCreditCards().associateBy { it.id }

    fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return "\"${clean.replace("\"", "\"\"")}\""
    }

    return buildString {
        appendLine("id,tipo,descricao,valor_brl,situacao,metodo,categoria,data_ocorrencia,vencimento,data_liquidacao,cartao,parcela,projeto,evento,observacoes")
        transactions.forEach { tx ->
            val amountFormatted = String.format(Locale.US, "%.2f", tx.amountCents / 100.0)
            val catName = tx.categoryId?.let { categories[it]?.name }.orEmpty()
            val projName = tx.projectId?.let { projects[it]?.name }.orEmpty()
            val eventName = tx.eventId?.let { events[it]?.name }.orEmpty()
            val cardName = tx.creditCardId?.let { cards[it]?.name }.orEmpty()
            val installmentText = if (tx.installmentNumber != null && tx.installmentsTotal != null) {
                "${tx.installmentNumber}/${tx.installmentsTotal}"
            } else ""

            val cols = listOf(
                tx.id,
                tx.type.label,
                tx.description,
                amountFormatted,
                tx.status.label,
                tx.paymentMethod.label,
                catName,
                DateTimeUtils.formatDate(tx.occurredAt),
                tx.dueAt?.let { DateTimeUtils.formatDate(it) }.orEmpty(),
                tx.settledAt?.let { DateTimeUtils.formatDate(it) }.orEmpty(),
                cardName,
                installmentText,
                projName,
                eventName,
                tx.notes
            ).joinToString(",") { csvEscape(it) }
            appendLine(cols)
        }
    }
}
