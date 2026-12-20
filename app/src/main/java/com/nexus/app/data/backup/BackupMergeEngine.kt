package com.nexus.app.data.backup

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.events.NotyrEventBudgetStore
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.wellness.NotyrWellnessStore

internal object BackupMergeEngine {

    fun validateCompatibilityForMerge(payload: NexusBackupPayload): String? {
        if (payload.formatVersion < 1 || payload.formatVersion > NexusBackupPayload.CURRENT_FORMAT_VERSION) {
            return "Versão de formato de backup incompatível para mesclagem (v${payload.formatVersion}). Suportado: v1 a v${NexusBackupPayload.CURRENT_FORMAT_VERSION}."
        }
        if (payload.databaseVersion > NexusDatabase.DATABASE_VERSION) {
            return "Versão do banco de dados do backup (v${payload.databaseVersion}) incompatível com a versão atual do app (v${NexusDatabase.DATABASE_VERSION})."
        }
        return null
    }

    suspend fun previewMerge(
        storage: BackupStorageGateway,
        payload: NexusBackupPayload,
        marketWatchlistRepository: MarketWatchlistRepository? = null,
        marketAlertRepository: MarketAlertRepository? = null
    ): MergeSummary {
        validateCompatibilityForMerge(payload)?.let { errorMsg ->
            throw IllegalArgumentException(errorMsg)
        }
        val plan = computeBackupMergePlan(
            storage = storage,
            payload = payload,
            now = DateTimeUtils.nowEpochMillis(),
            currentFavorites = marketWatchlistRepository?.favoriteCodes?.value.orEmpty(),
            currentAlerts = marketAlertRepository?.alerts?.value.orEmpty(),
            hasWatchlistRepo = marketWatchlistRepository != null,
            hasAlertRepo = marketAlertRepository != null,
            isDryRun = true
        )
        return plan.summary
    }

    suspend fun mergeAtomically(
        storage: BackupStorageGateway,
        payload: NexusBackupPayload,
        marketWatchlistRepository: MarketWatchlistRepository? = null,
        marketAlertRepository: MarketAlertRepository? = null
    ): MergeSummary {
        validateCompatibilityForMerge(payload)?.let { errorMsg ->
            throw IllegalArgumentException(errorMsg)
        }

        val now = DateTimeUtils.nowEpochMillis()
        val currentFavorites = marketWatchlistRepository?.favoriteCodes?.value.orEmpty()
        val currentAlerts = marketAlertRepository?.alerts?.value.orEmpty()
        var marketApplied = false
        var marketWriteReached = false
        var planResult: PlannedMergeResult? = null

        try {
            storage.inTransaction {
                val plan = computeBackupMergePlan(
                    storage = storage,
                    payload = payload,
                    now = now,
                    currentFavorites = currentFavorites,
                    currentAlerts = currentAlerts,
                    hasWatchlistRepo = marketWatchlistRepository != null,
                    hasAlertRepo = marketAlertRepository != null,
                    isDryRun = false
                )
                planResult = plan
                val b = plan.batch

                storage.insertSettings(b.settings)
                storage.insertRoutineSettings(b.routineSettings)
                storage.insertPersonalizationSettings(b.personalizationSettings)
                storage.insertCategories(b.categories)
                storage.insertCreditCards(b.creditCards)
                storage.insertLoans(b.loans)
                storage.insertQuotes(b.quotes)
                storage.insertBriefingHistory(b.briefingHistory)
                storage.insertAuditHistory(b.auditHistory)
                storage.insertErrorLogs(b.errorLogs)
                storage.insertPersonalGoals(b.personalGoals)
                storage.insertProjects(b.projects)
                storage.insertEvents(b.events.filter { it.recurrenceId == null })
                storage.insertTaskRecurrences(b.taskRecurrences)
                storage.insertEvents(b.events.filter { it.recurrenceId != null })
                storage.insertCreditCardStatements(b.creditCardStatements)
                storage.insertInstallmentPurchases(b.installmentPurchases)
                storage.insertRecurringRules(b.recurringRules)
                storage.insertAppointments(b.appointments)
                storage.insertGoalMilestones(b.goalMilestones)
                storage.insertGoalProgressLogs(b.goalProgressLogs)
                storage.insertBudgets(b.budgets)
                storage.insertFinancialGoals(b.financialGoals)
                storage.insertTasks(b.tasks)
                storage.insertTransactions(b.transactions)
                storage.insertSubtasks(b.subtasks)
                storage.insertScheduleChecklistItems(b.scheduleChecklistItems)
                storage.insertRecurrenceExceptions(b.recurrenceExceptions)
                storage.insertReminders(b.reminders)

                // 7. Mercado (dentro da transação, com rollback coordenado se Room falhar no commit)
                if (plan.favoritesToApply != null || plan.alertsToApply != null) {
                    marketWriteReached = true
                    val (_, _, applied) = BackupManager.applyMarketConfigWithRollback(
                        watchlistRepo = marketWatchlistRepository,
                        alertRepo = marketAlertRepository,
                        validatedFavorites = plan.favoritesToApply,
                        validatedAlerts = plan.alertsToApply
                    )
                    marketApplied = applied
                }
            }
        } catch (ex: Exception) {
            if (marketWriteReached) {
                val planned = planResult
                BackupManager.rollbackMarketConfig(
                    watchlistRepo = marketWatchlistRepository,
                    alertRepo = marketAlertRepository,
                    previousFavorites = if (planned?.favoritesToApply != null) currentFavorites else null,
                    previousAlerts = if (planned?.alertsToApply != null) currentAlerts else null
                )
            }
            throw ex
        }

        payload.notyrCrmState?.let { NotyrCrmStore.mergeStateFromBackup(it) }
        if (payload.notyrEventBudgets.isNotEmpty()) {
            NotyrEventBudgetStore.mergeAllFromBackup(payload.notyrEventBudgets)
        }
        payload.notyrWellnessState?.let { NotyrWellnessStore.mergeStateFromBackup(it) }

        val finalPlan = requireNotNull(planResult)
        return finalPlan.summary.copy(marketConfigApplied = marketApplied)
    }
}
