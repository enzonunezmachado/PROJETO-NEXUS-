package com.nexus.app.data.backup

import com.nexus.app.core.DateTimeUtils
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

internal fun validateAndParseBackup(
    rawJson: String,
    tolerantJson: Json
): BackupValidationResult {
    if (rawJson.isBlank()) {
        return BackupValidationResult.Invalid("O arquivo selecionado está vazio.")
    }

    return try {
        val element = tolerantJson.parseToJsonElement(rawJson)
        if (element !is JsonObject) {
            return BackupValidationResult.Invalid("Arquivo inválido: o conteúdo não é um objeto JSON do NEXUS.")
        }

        val rootKeys = element.jsonObject.keys
        val recognizedKeys = setOf(
            "formatVersion", "appVersion", "exportedAt", "databaseVersion",
            "settings", "categories", "projects", "events", "tasks",
            "subtasks", "appointments", "creditCards", "creditCardStatements",
            "installmentPurchases", "recurringRules", "transactions",
            "loans", "budgets", "financialGoals", "auditHistory", "errorLogs",
            "reminders", "routineSettings", "briefingHistory",
            "personalizationSettings", "quotes", "personalGoals",
            "goalMilestones", "goalProgressLogs",
            "recurrences", "recurrenceExceptions", "scheduleChecklistItems", "marketConfig",
            "notyrCrmState", "notyrEventBudgets", "notyrWellnessState"
        )
        if (rootKeys.none { it in recognizedKeys }) {
            return BackupValidationResult.Invalid("Este JSON não parece ser um backup válido do NEXUS.")
        }

        val payload = tolerantJson.decodeFromString<NexusBackupPayload>(rawJson)
        if (payload.formatVersion < 1) {
            return BackupValidationResult.Invalid("Versão de formato de backup inválida (${payload.formatVersion}).")
        }

        val unknownTopKeys = rootKeys - recognizedKeys
        val notice = buildString {
            if (payload.formatVersion < NexusBackupPayload.CURRENT_FORMAT_VERSION) {
                append("Backup de versão anterior (v${payload.formatVersion}) convertido automaticamente com valores padrão.")
            } else if (payload.formatVersion > NexusBackupPayload.CURRENT_FORMAT_VERSION) {
                append("Backup de versão mais recente (v${payload.formatVersion}). Campos desconhecidos serão ignorados com segurança.")
            }
            if (unknownTopKeys.isNotEmpty()) {
                if (isNotEmpty()) append(" ")
                append("Blocos extras (${unknownTopKeys.joinToString(", ")}) serão ignorados.")
            }
        }.ifBlank { null }

        val now = DateTimeUtils.nowEpochMillis()
        val previewFavorites = payload.marketConfig?.favoriteAssetCodes?.let { sanitizeFavoriteCodesImpl(it) }
        val previewAlerts = payload.marketConfig?.priceAlerts?.let { sanitizePriceAlertsImpl(it, now) }

        BackupValidationResult.Valid(
            BackupPreview(
                payload = payload,
                formatVersion = payload.formatVersion,
                appVersion = payload.appVersion.ifBlank { "Desconhecida" },
                exportedAt = payload.exportedAt.ifBlank { "Data não informada" },
                settingsCount = payload.settings.size,
                categoriesCount = payload.categories.size,
                projectsCount = payload.projects.size,
                eventsCount = payload.events.size,
                tasksCount = payload.tasks.size,
                subtasksCount = payload.subtasks.size,
                appointmentsCount = payload.appointments.size,
                creditCardsCount = payload.creditCards.size,
                statementsCount = payload.creditCardStatements.size,
                installmentPurchasesCount = payload.installmentPurchases.size,
                recurringRulesCount = payload.recurringRules.size,
                transactionsCount = payload.transactions.size,
                loansCount = payload.loans.size,
                budgetsCount = payload.budgets.size,
                financialGoalsCount = payload.financialGoals.size,
                auditHistoryCount = payload.auditHistory.size,
                errorLogsCount = payload.errorLogs.size,
                remindersCount = payload.reminders.size,
                routineSettingsCount = payload.routineSettings.size,
                briefingHistoryCount = payload.briefingHistory.size,
                personalizationSettingsCount = payload.personalizationSettings.size,
                quotesCount = payload.quotes.size,
                personalGoalsCount = payload.personalGoals.size,
                goalMilestonesCount = payload.goalMilestones.size,
                goalProgressLogsCount = payload.goalProgressLogs.size,
                recurrencesCount = payload.recurrences.size,
                recurrenceExceptionsCount = payload.recurrenceExceptions.size,
                scheduleChecklistItemsCount = payload.scheduleChecklistItems.size,
                marketFavoritesCount = previewFavorites?.size ?: 0,
                marketAlertsCount = previewAlerts?.size ?: 0,
                includesMarketConfig = payload.marketConfig != null &&
                    (previewFavorites != null || previewAlerts != null),
                compatibilityNotice = notice
            )
        )
    } catch (ex: Exception) {
        BackupValidationResult.Invalid(
            "Não foi possível ler o arquivo de backup. Verifique se o JSON está íntegro. (${ex.localizedMessage ?: "erro de leitura"})"
        )
    }
}
