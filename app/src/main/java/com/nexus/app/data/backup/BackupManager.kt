package com.nexus.app.data.backup

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.events.NotyrEventBudgetStore
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.domain.model.MarketPriceAlert
import kotlinx.serialization.json.Json

class BackupManager internal constructor(
    private val storage: BackupStorageGateway,
    private val marketWatchlistRepository: MarketWatchlistRepository? = null,
    private val marketAlertRepository: MarketAlertRepository? = null
) {

    constructor(
        database: NexusDatabase,
        marketWatchlistRepository: MarketWatchlistRepository? = null,
        marketAlertRepository: MarketAlertRepository? = null
    ) : this(
        storage = RoomBackupStorageGateway(database),
        marketWatchlistRepository = marketWatchlistRepository,
        marketAlertRepository = marketAlertRepository
    )

    private val tolerantJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = true
        isLenient = true
    }

    suspend fun exportToJson(): String = exportBackupToJson(
        storage = storage,
        tolerantJson = tolerantJson,
        marketWatchlistRepository = marketWatchlistRepository,
        marketAlertRepository = marketAlertRepository
    )

    suspend fun exportFinancialCsv(): String = exportFinancialCsvString(storage)

    fun validateAndParse(rawJson: String): BackupValidationResult =
        validateAndParseBackup(rawJson = rawJson, tolerantJson = tolerantJson)

    suspend fun restoreAtomically(payload: NexusBackupPayload): RestoreSummary {
        val now = DateTimeUtils.nowEpochMillis()
        val core = mapCoreAndScheduleForRestore(payload, now)
        val financeAndRoutine = mapFinanceAndRoutineForRestore(payload, core, now)

        // Valida e sanitiza configurações do Mercado ANTES de iniciar qualquer escrita.
        // Campo ausente (null) preserva os dados locais existentes; lista explicitamente vazia ([]) substitui.
        val validatedMarketFavorites: List<String>? =
            payload.marketConfig?.favoriteAssetCodes?.let { sanitizeFavoriteCodes(it) }
        val validatedMarketAlerts: List<MarketPriceAlert>? =
            payload.marketConfig?.priceAlerts?.let { sanitizePriceAlerts(it, now) }

        val previousFavorites = marketWatchlistRepository?.favoriteCodes?.value
        val previousAlerts = marketAlertRepository?.alerts?.value
        var appliedFavoritesCount = 0
        var appliedAlertsCount = 0
        var marketApplied = false
        var marketWriteReached = false

        try {
            storage.inTransaction {
                // Limpa na ordem inversa das chaves estrangeiras
                storage.clearAllForFullRestore()

                // Reinsere em ordem segura de dependencia
                storage.insertSettings(core.settings)
                storage.insertRoutineSettings(financeAndRoutine.routineSettings)
                storage.insertPersonalizationSettings(financeAndRoutine.personalizationSettings)
                storage.insertQuotes(financeAndRoutine.quotes)
                storage.insertCategories(core.categories)
                storage.insertPersonalGoals(core.personalGoals)
                storage.insertGoalMilestones(financeAndRoutine.goalMilestones)
                storage.insertGoalProgressLogs(financeAndRoutine.goalProgressLogs)
                storage.insertProjects(core.projects)
                storage.insertCreditCards(core.creditCards)
                storage.insertEvents(core.eventEntities.filter { it.recurrenceId == null })
                storage.insertTaskRecurrences(core.taskRecurrences)
                storage.insertEvents(core.eventEntities.filter { it.recurrenceId != null })
                storage.insertTasks(core.tasks)
                storage.insertRecurrenceExceptions(core.recurrenceExceptions)
                storage.insertSubtasks(core.subtasks)
                storage.insertAppointments(core.appointments)
                storage.insertScheduleChecklistItems(core.scheduleChecklistItems)
                storage.insertCreditCardStatements(financeAndRoutine.statements)
                storage.insertInstallmentPurchases(financeAndRoutine.installmentPurchases)
                storage.insertRecurringRules(financeAndRoutine.recurringRules)
                storage.insertTransactions(financeAndRoutine.transactions)
                storage.insertLoans(financeAndRoutine.loans)
                storage.insertBudgets(financeAndRoutine.budgets)
                storage.insertFinancialGoals(financeAndRoutine.financialGoals)
                storage.insertAuditHistory(financeAndRoutine.auditHistory)
                storage.insertErrorLogs(financeAndRoutine.errorLogs)
                storage.insertReminders(financeAndRoutine.reminders)
                storage.insertBriefingHistory(financeAndRoutine.briefingHistory)

                // Aplica configurações do Mercado antes do commit do Room:
                // se falhar ao gravar favoritos/alertas, o SQLite sofre rollback junto;
                // se o commit do Room falhar em seguida, o catch externo reverte favoritos e alertas.
                marketWriteReached = true
                val marketResult = applyMarketConfigWithRollback(
                    watchlistRepo = marketWatchlistRepository,
                    alertRepo = marketAlertRepository,
                    validatedFavorites = validatedMarketFavorites,
                    validatedAlerts = validatedMarketAlerts
                )
                appliedFavoritesCount = marketResult.first
                appliedAlertsCount = marketResult.second
                marketApplied = marketResult.third
            }
        } catch (ex: Exception) {
            if (marketWriteReached) {
                rollbackMarketConfig(
                    watchlistRepo = marketWatchlistRepository,
                    alertRepo = marketAlertRepository,
                    previousFavorites = if (validatedMarketFavorites != null) previousFavorites else null,
                    previousAlerts = if (validatedMarketAlerts != null) previousAlerts else null
                )
            }
            throw ex
        }

        payload.notyrCrmState?.let { NotyrCrmStore.replaceStateFromBackup(it) }
        if (payload.notyrEventBudgets.isNotEmpty()) {
            NotyrEventBudgetStore.replaceAllFromBackup(payload.notyrEventBudgets)
        }
        payload.notyrWellnessState?.let { NotyrWellnessStore.replaceStateFromBackup(it) }

        return RestoreSummary(
            settingsRestored = core.settings.size,
            categoriesRestored = core.categories.size,
            projectsRestored = core.projects.size,
            eventsRestored = core.eventEntities.size,
            tasksRestored = core.tasks.size,
            subtasksRestored = core.subtasks.size,
            appointmentsRestored = core.appointments.size,
            creditCardsRestored = core.creditCards.size,
            statementsRestored = financeAndRoutine.statements.size,
            installmentPurchasesRestored = financeAndRoutine.installmentPurchases.size,
            recurringRulesRestored = financeAndRoutine.recurringRules.size,
            transactionsRestored = financeAndRoutine.transactions.size,
            loansRestored = financeAndRoutine.loans.size,
            budgetsRestored = financeAndRoutine.budgets.size,
            financialGoalsRestored = financeAndRoutine.financialGoals.size,
            auditHistoryRestored = financeAndRoutine.auditHistory.size,
            errorLogsRestored = financeAndRoutine.errorLogs.size,
            remindersRestored = financeAndRoutine.reminders.size,
            routineSettingsRestored = financeAndRoutine.routineSettings.size,
            briefingHistoryRestored = financeAndRoutine.briefingHistory.size,
            personalizationSettingsRestored = financeAndRoutine.personalizationSettings.size,
            quotesRestored = financeAndRoutine.quotes.size,
            personalGoalsRestored = core.personalGoals.size,
            goalMilestonesRestored = financeAndRoutine.goalMilestones.size,
            goalProgressLogsRestored = financeAndRoutine.goalProgressLogs.size,
            recurrencesRestored = core.taskRecurrences.size,
            recurrenceExceptionsRestored = core.recurrenceExceptions.size,
            scheduleChecklistItemsRestored = core.scheduleChecklistItems.size,
            marketFavoritesRestored = appliedFavoritesCount,
            marketAlertsRestored = appliedAlertsCount,
            marketConfigApplied = marketApplied
        )
    }

    fun validateForMerge(payload: NexusBackupPayload): String? =
        BackupMergeEngine.validateCompatibilityForMerge(payload)

    suspend fun previewMerge(payload: NexusBackupPayload): MergeSummary =
        BackupMergeEngine.previewMerge(
            storage = storage,
            payload = payload,
            marketWatchlistRepository = marketWatchlistRepository,
            marketAlertRepository = marketAlertRepository
        )

    suspend fun mergeBackupAtomically(payload: NexusBackupPayload): MergeSummary =
        BackupMergeEngine.mergeAtomically(
            storage = storage,
            payload = payload,
            marketWatchlistRepository = marketWatchlistRepository,
            marketAlertRepository = marketAlertRepository
        )

    companion object {
        internal fun applyMarketConfigWithRollback(
            watchlistRepo: MarketWatchlistRepository?,
            alertRepo: MarketAlertRepository?,
            validatedFavorites: List<String>?,
            validatedAlerts: List<MarketPriceAlert>?
        ): Triple<Int, Int, Boolean> = applyMarketConfigWithRollbackImpl(
            watchlistRepo = watchlistRepo,
            alertRepo = alertRepo,
            validatedFavorites = validatedFavorites,
            validatedAlerts = validatedAlerts
        )

        internal fun rollbackMarketConfig(
            watchlistRepo: MarketWatchlistRepository?,
            alertRepo: MarketAlertRepository?,
            previousFavorites: List<String>?,
            previousAlerts: List<MarketPriceAlert>?
        ) = rollbackMarketConfigImpl(
            watchlistRepo = watchlistRepo,
            alertRepo = alertRepo,
            previousFavorites = previousFavorites,
            previousAlerts = previousAlerts
        )

        fun sanitizeFavoriteCodes(codes: List<String>): List<String> =
            sanitizeFavoriteCodesImpl(codes)

        fun sanitizePriceAlerts(
            dtos: List<MarketPriceAlertBackupDto>,
            fallbackNowEpochMs: Long
        ): List<MarketPriceAlert> = sanitizePriceAlertsImpl(dtos, fallbackNowEpochMs)
    }
}
