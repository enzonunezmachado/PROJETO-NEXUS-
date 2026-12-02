package com.nexus.app.data.backup

import com.nexus.app.domain.model.MarketPriceAlert

internal suspend fun computeBackupMergePlan(
    storage: BackupStorageGateway,
    payload: NexusBackupPayload,
    now: Long,
    currentFavorites: List<String>,
    currentAlerts: List<MarketPriceAlert>,
    hasWatchlistRepo: Boolean,
    hasAlertRepo: Boolean,
    isDryRun: Boolean
): PlannedMergeResult {
    val issues = mutableListOf<MergeIssueItem>()
    val perEntity = mutableListOf<EntityMergeCounts>()

    val marketSlice = planMarketMergeSlice(
        payload = payload,
        now = now,
        currentFavorites = currentFavorites,
        currentAlerts = currentAlerts,
        hasWatchlistRepo = hasWatchlistRepo,
        hasAlertRepo = hasAlertRepo,
        issues = issues
    )

    val baseSlice = mergeSingletonsAndLevel0Tables(
        storage = storage,
        payload = payload,
        now = now,
        isDryRun = isDryRun,
        issues = issues,
        perEntity = perEntity
    )

    // 3. Level 1 — Dependências de Nível 0
    val localPersonalGoals = storage.getPersonalGoals()
    val validPersonalGoalIds = localPersonalGoals.map { it.id }.toMutableSet()
    val newPersonalGoals = mergePersonalGoals(
        dtos = payload.personalGoals,
        localItems = localPersonalGoals,
        validCategoryIds = baseSlice.validCategoryIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validPersonalGoalIds.addAll(newPersonalGoals.map { it.id })

    val localProjects = storage.getProjects()
    val validProjectIds = localProjects.map { it.id }.toMutableSet()
    val newProjects = mergeProjects(
        dtos = payload.projects,
        localItems = localProjects,
        validPersonalGoalIds = validPersonalGoalIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validProjectIds.addAll(newProjects.map { it.id })

    val localEvents = storage.getEvents()
    val validParentEventIds = localEvents.filter { it.recurrenceId == null }.map { it.id }.toMutableSet()
    val validEventIds = localEvents.map { it.id }.toMutableSet()
    val eventMergeState = createEventMergeState(
        totalDtosCount = payload.events.size,
        localItems = localEvents
    )
    mergeEventDtosIntoState(
        state = eventMergeState,
        dtos = payload.events.filter { it.recurrenceId.isNullOrBlank() },
        validCategoryIds = baseSlice.validCategoryIds,
        validCardIds = baseSlice.validCardIds,
        validRecurrenceIds = emptySet(),
        now = now,
        issues = issues
    )
    validParentEventIds.addAll(eventMergeState.accepted.keys)
    validEventIds.addAll(eventMergeState.accepted.keys)

    val localStatements = storage.getCreditCardStatements()
    val localStatementsById = localStatements.associateBy { it.id }
    val allStatementsById = localStatementsById.toMutableMap()
    val newStatements = mergeStatements(
        dtos = payload.creditCardStatements,
        localItems = localStatements,
        validCardIds = baseSlice.validCardIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    newStatements.forEach { allStatementsById[it.id] = it }
    val validStatementIds = allStatementsById.keys

    val localRules = storage.getRecurringRules()
    val validRuleIds = localRules.map { it.id }.toMutableSet()
    val newRules = mergeRecurringRules(
        dtos = payload.recurringRules,
        localItems = localRules,
        validCategoryIds = baseSlice.validCategoryIds,
        validCardIds = baseSlice.validCardIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validRuleIds.addAll(newRules.map { it.id })

    // 4. Level 2 — Dependências de Nível 0 & 1 (Séries recorrentes antes de eventos/compromissos/tarefas recorrentes)
    val localMilestones = storage.getGoalMilestones()
    val newMilestones = mergeGoalMilestones(
        dtos = payload.goalMilestones,
        localItems = localMilestones,
        validPersonalGoalIds = validPersonalGoalIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localGoalLogs = storage.getGoalProgressLogs()
    val newGoalLogs = mergeGoalProgressLogs(
        dtos = payload.goalProgressLogs,
        localItems = localGoalLogs,
        validPersonalGoalIds = validPersonalGoalIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localBudgets = storage.getBudgets()
    val newBudgets = mergeBudgets(
        dtos = payload.budgets,
        localItems = localBudgets,
        validCategoryIds = baseSlice.validCategoryIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localFinGoals = storage.getFinancialGoals()
    val newFinGoals = mergeFinancialGoals(
        dtos = payload.financialGoals,
        localItems = localFinGoals,
        validCategoryIds = baseSlice.validCategoryIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localRecurrences = storage.getTaskRecurrences()
    val validRecurrenceIds = localRecurrences.map { it.id }.toMutableSet()
    val newRecurrences = mergeTaskRecurrences(
        dtos = payload.recurrences,
        localItems = localRecurrences,
        validProjectIds = validProjectIds,
        validCategoryIds = baseSlice.validCategoryIds,
        validEventIds = validParentEventIds,
        validPersonalGoalIds = validPersonalGoalIds,
        validCardIds = baseSlice.validCardIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validRecurrenceIds.addAll(newRecurrences.map { it.id })

    mergeEventDtosIntoState(
        state = eventMergeState,
        dtos = payload.events.filter { !it.recurrenceId.isNullOrBlank() },
        validCategoryIds = baseSlice.validCategoryIds,
        validCardIds = baseSlice.validCardIds,
        validRecurrenceIds = validRecurrenceIds,
        now = now,
        issues = issues
    )
    val newEvents = finalizeEventMergeState(eventMergeState, localEvents, perEntity)
    validEventIds.addAll(newEvents.map { it.id })

    val localPurchases = storage.getInstallmentPurchases()
    val validPurchaseIds = localPurchases.map { it.id }.toMutableSet()
    val newPurchases = mergeInstallmentPurchases(
        dtos = payload.installmentPurchases,
        localItems = localPurchases,
        validCardIds = baseSlice.validCardIds,
        validCategoryIds = baseSlice.validCategoryIds,
        validEventIds = validEventIds,
        validProjectIds = validProjectIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validPurchaseIds.addAll(newPurchases.map { it.id })

    val localAppointments = storage.getAppointments()
    val validAppointmentIds = localAppointments.map { it.id }.toMutableSet()
    val newAppointments = mergeAppointments(
        dtos = payload.appointments,
        localItems = localAppointments,
        validCategoryIds = baseSlice.validCategoryIds,
        validEventIds = validEventIds,
        validRecurrenceIds = validRecurrenceIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validAppointmentIds.addAll(newAppointments.map { it.id })

    // 5. Level 3 — Tarefas & Transações
    val localTasks = storage.getTasks()
    val validTaskIds = localTasks.map { it.id }.toMutableSet()
    val newTasks = mergeTasks(
        dtos = payload.tasks,
        localItems = localTasks,
        validProjectIds = validProjectIds,
        validCategoryIds = baseSlice.validCategoryIds,
        validEventIds = validEventIds,
        validPersonalGoalIds = validPersonalGoalIds,
        validRecurrenceIds = validRecurrenceIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validTaskIds.addAll(newTasks.map { it.id })

    val localTransactions = storage.getTransactions()
    val validTransactionIds = localTransactions.map { it.id }.toMutableSet()
    val newTransactions = mergeTransactions(
        dtos = payload.transactions,
        localItems = localTransactions,
        validCategoryIds = baseSlice.validCategoryIds,
        validProjectIds = validProjectIds,
        validEventIds = validEventIds,
        validTaskIds = validTaskIds,
        validCardIds = baseSlice.validCardIds,
        localStatementsById = localStatementsById,
        allStatementsById = allStatementsById,
        validPurchaseIds = validPurchaseIds,
        validRuleIds = validRuleIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )
    validTransactionIds.addAll(newTransactions.map { it.id })

    // 6. Level 4 — Filhos finais (Subtarefas, Exceções, Lembretes)
    val localSubtasks = storage.getSubtasks()
    val newSubtasks = mergeSubtasks(
        dtos = payload.subtasks,
        localItems = localSubtasks,
        validTaskIds = validTaskIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localScheduleChecklists = storage.getScheduleChecklistItems()
    val newScheduleChecklists = mergeScheduleChecklistItems(
        dtos = payload.scheduleChecklistItems,
        localItems = localScheduleChecklists,
        validAppointmentIds = validAppointmentIds,
        validEventIds = validEventIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localRecExceptions = storage.getRecurrenceExceptions()
    val newRecExceptions = mergeRecurrenceExceptions(
        dtos = payload.recurrenceExceptions,
        localItems = localRecExceptions,
        validRecurrenceIds = validRecurrenceIds,
        validTaskIds = validTaskIds,
        validAppointmentIds = validAppointmentIds,
        validEventIds = validEventIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val localReminders = storage.getReminders()
    val newReminders = mergeReminders(
        dtos = payload.reminders,
        localItems = localReminders,
        validTaskIds = validTaskIds,
        validAppointmentIds = validAppointmentIds,
        validEventIds = validEventIds,
        validTransactionIds = validTransactionIds,
        validStatementIds = validStatementIds,
        validRecurrenceIds = validRecurrenceIds,
        now = now,
        issues = issues,
        perEntity = perEntity
    )

    val finalizedPerEntity = if (isDryRun) {
        perEntity.map { it.copy(inserted = 0) }
    } else {
        perEntity.toList()
    }

    val summary = MergeSummary(
        totalFoundInFile = finalizedPerEntity.sumOf { it.foundInFile },
        totalNewRecords = finalizedPerEntity.sumOf { it.newRecords },
        totalInserted = finalizedPerEntity.sumOf { it.inserted },
        totalAlreadyExisting = finalizedPerEntity.sumOf { it.alreadyExisting },
        totalConflicts = finalizedPerEntity.sumOf { it.conflicts },
        totalInvalid = finalizedPerEntity.sumOf { it.invalid },
        totalNeedsReview = finalizedPerEntity.sumOf { it.needsReview },
        totalSingletonSkipped = finalizedPerEntity.sumOf { it.singletonSkipped },
        totalPreservedLocalOnly = finalizedPerEntity.sumOf { it.preservedLocalOnly },
        perEntity = finalizedPerEntity,
        issues = issues,
        marketFavoritesFound = marketSlice.favoritesFound,
        marketFavoritesAdded = marketSlice.favoritesAdded,
        marketFavoritesAlreadyExisting = marketSlice.favoritesExisting,
        marketAlertsFound = marketSlice.alertsFound,
        marketAlertsAdded = marketSlice.alertsAdded,
        marketAlertsAlreadyExisting = marketSlice.alertsExisting,
        marketAlertsConflicts = marketSlice.alertsConflicts,
        marketAlertsInvalid = marketSlice.alertsInvalid,
        marketConfigApplied = false
    )

    return PlannedMergeResult(
        summary = summary,
        batch = PlannedMergeBatch(
            settings = baseSlice.settings,
            routineSettings = baseSlice.routineSettings,
            personalizationSettings = baseSlice.personalizationSettings,
            categories = baseSlice.categories,
            creditCards = baseSlice.creditCards,
            loans = baseSlice.loans,
            quotes = baseSlice.quotes,
            briefingHistory = baseSlice.briefingHistory,
            auditHistory = baseSlice.auditHistory,
            errorLogs = baseSlice.errorLogs,
            personalGoals = newPersonalGoals,
            projects = newProjects,
            events = newEvents,
            creditCardStatements = newStatements,
            installmentPurchases = newPurchases,
            recurringRules = newRules,
            appointments = newAppointments,
            goalMilestones = newMilestones,
            goalProgressLogs = newGoalLogs,
            budgets = newBudgets,
            financialGoals = newFinGoals,
            taskRecurrences = newRecurrences,
            tasks = newTasks,
            transactions = newTransactions,
            subtasks = newSubtasks,
            scheduleChecklistItems = newScheduleChecklists,
            recurrenceExceptions = newRecExceptions,
            reminders = newReminders
        ),
        favoritesToApply = marketSlice.favoritesToApply,
        alertsToApply = marketSlice.alertsToApply
    )
}
