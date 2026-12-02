package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinanceSummary
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.InstallmentPurchaseWithItems
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.StatementWithDetails
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaOccurrence
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.MonthlyFinanceDashboardData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.time.YearMonth

internal class RepositoryQueryObservers(
    private val database: NexusDatabase,
    private val core: RepositoryCore
) {
    private val settingsDao = database.settingsDao()
    private val categoryDao = database.categoryDao()
    private val projectDao = database.projectDao()
    private val eventDao = database.eventDao()
    private val taskDao = database.taskDao()
    private val subtaskDao = database.subtaskDao()
    private val appointmentDao = database.appointmentDao()
    private val creditCardDao = database.creditCardDao()
    private val statementDao = database.creditCardStatementDao()
    private val installmentPurchaseDao = database.installmentPurchaseDao()
    private val recurringRuleDao = database.recurringRuleDao()
    private val transactionDao = database.transactionDao()
    private val loanDao = database.loanDao()
    private val budgetDao = database.budgetDao()
    private val financialGoalDao = database.financialGoalDao()
    private val auditHistoryDao = database.auditHistoryDao()
    private val personalizationSettingsDao = database.personalizationSettingsDao()
    private val quoteDao = database.quoteDao()
    private val personalGoalDao = database.personalGoalDao()
    private val goalMilestoneDao = database.goalMilestoneDao()
    private val goalProgressLogDao = database.goalProgressLogDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val scheduleChecklistItemDao = database.scheduleChecklistItemDao()

    fun observeSettings(): Flow<SettingsEntity> =
        settingsDao.observeSettings().combine(flowOf(Unit)) { entity, _ ->
            entity ?: SettingsEntity(
                id = SettingsEntity.SINGLETON_ID,
                userName = "Enzo",
                darkTheme = true,
                declaredBalanceCents = 0L,
                createdAt = DateTimeUtils.nowEpochMillis(),
                updatedAt = DateTimeUtils.nowEpochMillis()
            )
        }

    fun observePersonalizationSettings(): Flow<PersonalizationSettingsEntity> =
        personalizationSettingsDao.observeSettings().combine(flowOf(Unit)) { entity, _ ->
            entity ?: core.defaultPersonalizationSettings(DateTimeUtils.nowEpochMillis())
        }

    fun observeQuotes(): Flow<List<QuoteEntity>> = quoteDao.observeAll()

    fun observePersonalGoalsWithDetails(): Flow<List<PersonalGoalWithDetails>> =
        combine(
            personalGoalDao.observeAll(),
            categoryDao.observeAll(),
            goalMilestoneDao.observeAll(),
            observeTasksWithDetails(),
            combine(observeProjectsWithProgress(), goalProgressLogDao.observeAll()) { p, l -> p to l }
        ) { goals, categories, milestones, tasks, (projects, logs) ->
            val catMap = categories.associateBy { it.id }
            val milestonesByGoal = milestones.groupBy { it.goalId }
            val tasksByGoal = tasks.groupBy { it.task.goalId }
            val projectsByGoal = projects.groupBy { it.project.goalId }
            val logsByGoal = logs.groupBy { it.goalId }
            val startOfToday = DateTimeUtils.localDateToStartOfDayEpoch(DateTimeUtils.todayLocalDate())

            goals.map { goal ->
                val gMilestones = milestonesByGoal[goal.id].orEmpty()
                val gTasks = tasksByGoal[goal.id].orEmpty()
                val gProjects = projectsByGoal[goal.id].orEmpty()
                PersonalGoalWithDetails(
                    goal = goal,
                    category = goal.categoryId?.let { catMap[it] },
                    milestones = gMilestones,
                    linkedTasks = gTasks,
                    linkedProjects = gProjects,
                    progressLogs = logsByGoal[goal.id].orEmpty(),
                    isOverdue = isGoalOverdueImpl(goal, startOfToday),
                    progressPercent = computeGoalProgressPercentImpl(goal, gMilestones, gTasks, gProjects)
                )
            }
        }

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeProjectsWithProgress(): Flow<List<ProjectWithProgress>> =
        combine(projectDao.observeAll(), taskDao.observeAll(), transactionDao.observeAll()) { projects, tasks, transactions ->
            val tasksByProject = tasks.groupBy { it.projectId }
            val txByProject = transactions.groupBy { it.projectId }
            projects.map { project ->
                val projectTasks = tasksByProject[project.id].orEmpty()
                val completed = projectTasks.count { it.status == TaskStatus.COMPLETED }
                val projectTx = txByProject[project.id].orEmpty()
                    .filter { it.status != FinancialStatus.CANCELLED }
                val expenses = projectTx.filter { it.type == TransactionType.EXPENSE }
                ProjectWithProgress(
                    project = project,
                    totalTasks = projectTasks.size,
                    completedTasks = completed,
                    estimatedCostCents = expenses.sumOf { it.amountCents },
                    paidCostCents = expenses.filter { it.status == FinancialStatus.SETTLED }.sumOf { it.amountCents },
                    linkedTransactionsCount = projectTx.size
                )
            }
        }

    fun observeTasksWithDetails(): Flow<List<TaskWithDetails>> =
        combine(
            taskDao.observeAll(),
            projectDao.observeAll(),
            categoryDao.observeAll(),
            eventDao.observeAll(),
            combine(
                subtaskDao.observeAll(),
                transactionDao.observeAll(),
                taskRecurrenceDao.observeAll()
            ) { subs, txs, recs -> Triple(subs, txs, recs) }
        ) { tasks, projects, categories, events, (subtasks, transactions, recurrences) ->
            val projectMap = projects.associateBy { it.id }
            val categoryMap = categories.associateBy { it.id }
            val eventMap = events.associateBy { it.id }
            val subtasksByTask = subtasks.groupBy { it.taskId }
            val txByTask = transactions.groupBy { it.taskId }
            val recMap = recurrences.associateBy { it.id }
            tasks.map { task ->
                TaskWithDetails(
                    task = task,
                    project = task.projectId?.let { projectMap[it] },
                    category = task.categoryId?.let { categoryMap[it] },
                    event = task.eventId?.let { eventMap[it] },
                    subtasks = subtasksByTask[task.id].orEmpty(),
                    linkedTransactions = txByTask[task.id].orEmpty(),
                    recurrence = task.recurrenceId?.let { recMap[it] }
                )
            }
        }

    fun observeTaskRecurrences(): Flow<List<TaskRecurrenceEntity>> = taskRecurrenceDao.observeAll()

    suspend fun getTaskRecurrenceById(id: String): TaskRecurrenceEntity? = withContext(Dispatchers.IO) {
        taskRecurrenceDao.getById(id)
    }

    suspend fun getEventById(id: String): EventEntity? = withContext(Dispatchers.IO) {
        eventDao.getById(id)
    }

    fun observeTransactionsWithDetails(): Flow<List<TransactionWithDetails>> =
        combine(
            combine(transactionDao.observeAll(), categoryDao.observeAll(), projectDao.observeAll()) { txs, cats, projs ->
                Triple(txs, cats, projs)
            },
            combine(eventDao.observeAll(), creditCardDao.observeAll(), taskDao.observeAll()) { events, cards, tasks ->
                Triple(events, cards, tasks)
            }
        ) { (transactions, categories, projects), (events, cards, tasks) ->
            val catMap = categories.associateBy { it.id }
            val projMap = projects.associateBy { it.id }
            val eventMap = events.associateBy { it.id }
            val cardMap = cards.associateBy { it.id }
            val taskMap = tasks.associateBy { it.id }
            transactions.map { tx ->
                TransactionWithDetails(
                    transaction = FinanceRules.effectiveTransactionStatus(tx),
                    category = tx.categoryId?.let { catMap[it] },
                    project = tx.projectId?.let { projMap[it] },
                    event = tx.eventId?.let { eventMap[it] },
                    creditCard = tx.creditCardId?.let { cardMap[it] },
                    task = tx.taskId?.let { taskMap[it] }
                )
            }
        }

    fun observeEventsWithDetails(): Flow<List<EventWithDetails>> =
        combine(
            eventDao.observeAll(),
            categoryDao.observeAll(),
            creditCardDao.observeAll(),
            observeTasksWithDetails(),
            combine(observeTransactionsWithDetails(), scheduleChecklistItemDao.observeAll()) { txs, checklists ->
                txs to checklists
            }
        ) { events, categories, cards, tasks, (transactions, checklists) ->
            val catMap = categories.associateBy { it.id }
            val cardMap = cards.associateBy { it.id }
            val tasksByEvent = tasks.groupBy { it.task.eventId }
            val txByEvent = transactions.groupBy { it.transaction.eventId }
            val checklistsByEvent = checklists.filter { it.eventId != null }.groupBy { it.eventId!! }
            events.map { event ->
                val evChecklist = checklistsByEvent[event.id].orEmpty()
                EventWithDetails(
                    event = event,
                    category = event.categoryId?.let { catMap[it] },
                    creditCard = event.creditCardId?.let { cardMap[it] },
                    linkedTasks = tasksByEvent[event.id].orEmpty(),
                    linkedTransactions = txByEvent[event.id].orEmpty(),
                    checklistDoneCount = evChecklist.count { it.isCompleted },
                    checklistTotalCount = evChecklist.size
                )
            }
        }

    fun observeCardsWithStatements(): Flow<List<CardWithStatements>> =
        combine(
            creditCardDao.observeAll(),
            statementDao.observeAll(),
            observeTransactionsWithDetails()
        ) { cards, statements, transactions ->
            val txByStatement = transactions.groupBy { it.transaction.statementId }
            val stmtsByCard = statements.groupBy { it.creditCardId }
            cards.map { card ->
                val cardStatements = stmtsByCard[card.id].orEmpty().map { stmt ->
                    StatementWithDetails(
                        statement = effectiveStatementStatusImpl(stmt),
                        card = card,
                        transactions = txByStatement[stmt.id].orEmpty()
                    )
                }.sortedByDescending { it.statement.yearMonth }
                val openTotal = cardStatements
                    .filter { it.statement.status != StatementStatus.PAID }
                    .sumOf { it.totalCents }
                CardWithStatements(
                    card = card,
                    statements = cardStatements,
                    currentOpenTotalCents = openTotal
                )
            }
        }

    fun observeInstallmentPurchases(): Flow<List<InstallmentPurchaseWithItems>> =
        combine(
            installmentPurchaseDao.observeAll(),
            creditCardDao.observeAll(),
            categoryDao.observeAll(),
            transactionDao.observeAll()
        ) { purchases, cards, categories, transactions ->
            val cardMap = cards.associateBy { it.id }
            val catMap = categories.associateBy { it.id }
            val txByPurchase = transactions.groupBy { it.installmentPurchaseId }
            purchases.map { purchase ->
                InstallmentPurchaseWithItems(
                    purchase = purchase,
                    card = purchase.creditCardId?.let { cardMap[it] },
                    category = purchase.categoryId?.let { catMap[it] },
                    installments = txByPurchase[purchase.id].orEmpty()
                        .map { FinanceRules.effectiveTransactionStatus(it) }
                        .sortedBy { it.installmentNumber ?: 0 }
                )
            }
        }

    fun observeRecurringRules(): Flow<List<RecurringRuleEntity>> = recurringRuleDao.observeAll()

    fun observeLoans(): Flow<List<LoanEntity>> = loanDao.observeAll()

    fun observeBudgetProgress(yearMonth: String = NexusRepository.currentYearMonth()): Flow<List<BudgetProgress>> =
        combine(
            budgetDao.observeAll(),
            categoryDao.observeAll(),
            transactionDao.observeAll()
        ) { budgets, categories, transactions ->
            val ym = runCatching { YearMonth.parse(yearMonth) }.getOrDefault(YearMonth.from(DateTimeUtils.todayLocalDate()))
            FinanceRules.computeBudgetProgress(
                budgets = budgets,
                categories = categories,
                transactions = transactions,
                targetMonth = ym
            )
        }

    fun observeFinancialGoals(): Flow<List<FinancialGoalEntity>> = financialGoalDao.observeAll()

    fun observeAuditHistory(): Flow<List<AuditHistoryEntity>> = auditHistoryDao.observeLatest()

    fun observeInboxImportLogs(): Flow<List<AuditHistoryEntity>> =
        auditHistoryDao.observeLatestByEntityType(NexusRepository.AUDIT_ENTITY_INBOX_IMPORT_LOG, limit = 50)

    fun observeMonthlyFinanceDashboard(monthFlow: Flow<YearMonth>): Flow<MonthlyFinanceDashboardData> =
        combine(
            observeSettings(),
            observeTransactionsWithDetails(),
            budgetDao.observeAll(),
            categoryDao.observeAll(),
            monthFlow
        ) { settings, transactions, budgets, categories, month ->
            FinanceRules.computeMonthlyDashboardData(
                declaredBalanceCents = settings.declaredBalanceCents,
                transactions = transactions,
                budgets = budgets,
                categories = categories,
                targetMonth = month,
                today = DateTimeUtils.todayLocalDate()
            )
        }

    fun observeFinanceSummary(): Flow<FinanceSummary> =
        combine(
            observeSettings(),
            observeTransactionsWithDetails()
        ) { settings, transactions ->
            val today = DateTimeUtils.todayLocalDate()
            val todayYm = YearMonth.from(today)
            val data = FinanceRules.computeMonthlyDashboardData(
                declaredBalanceCents = settings.declaredBalanceCents,
                transactions = transactions,
                budgets = emptyList(),
                categories = emptyList(),
                targetMonth = todayYm,
                today = today
            )
            FinanceSummary(
                declaredBalanceCents = settings.declaredBalanceCents,
                receivedIncomeCents = data.monthlySummary.receivedIncomeCents,
                plannedIncomeCents = data.monthlySummary.plannedIncomeCents,
                paidExpenseCents = data.monthlySummary.paidExpenseCents,
                pendingExpenseCents = data.monthlySummary.pendingExpenseCents,
                overdueExpenseCents = data.monthlySummary.overdueExpenseCents,
                nextDueTransaction = data.nextDueTransaction,
                categorySpend = data.categorySpendPaidAndPlanned,
                monthlyCashflow = data.sixMonthCashflowRealized
            )
        }

    fun observeAgendaSources(): Flow<AgendaSources> {
        val coreFlow = combine(
            appointmentDao.observeAll(),
            taskDao.observeTasksWithDueDate(),
            projectDao.observeAll(),
            categoryDao.observeAll(),
            eventDao.observeAll()
        ) { appointments, tasksWithDue, projects, categories, events ->
            listOf(appointments, tasksWithDue, projects, categories, events)
        }
        val financeFlow = combine(
            transactionDao.observeAll(),
            statementDao.observeAll(),
            creditCardDao.observeAll()
        ) { transactions, statements, cards ->
            Triple(transactions, statements, cards)
        }
        val recurrenceFlow = combine(
            taskRecurrenceDao.observeAll(),
            recurrenceExceptionDao.observeAll(),
            scheduleChecklistItemDao.observeAll()
        ) { recurrences, exceptions, checklists ->
            Triple(recurrences, exceptions, checklists)
        }

        return combine(coreFlow, financeFlow, recurrenceFlow) { coreList, (transactions, statements, cards), (recurrences, exceptions, checklists) ->
            @Suppress("UNCHECKED_CAST")
            AgendaSources(
                appointments = coreList[0] as List<AppointmentEntity>,
                tasks = coreList[1] as List<TaskEntity>,
                projects = coreList[2] as List<ProjectEntity>,
                categories = coreList[3] as List<CategoryEntity>,
                events = coreList[4] as List<EventEntity>,
                transactions = transactions,
                statements = statements,
                creditCards = cards,
                taskRecurrences = recurrences,
                recurrenceExceptions = exceptions,
                checklistCountsByAppointmentId = checklists
                    .filter { it.appointmentId != null }
                    .groupBy { it.appointmentId!! }
                    .mapValues { (_, items) -> items.count { it.isCompleted } to items.size },
                checklistCountsByEventId = checklists
                    .filter { it.eventId != null }
                    .groupBy { it.eventId!! }
                    .mapValues { (_, items) -> items.count { it.isCompleted } to items.size }
            )
        }
    }

    fun observeAgendaOccurrences(
        filtersFlow: Flow<AgendaFilters>,
        windowFlow: Flow<DateRange?> = flowOf(null)
    ): Flow<List<AgendaOccurrence>> =
        combine(observeAgendaSources(), filtersFlow, windowFlow) { sources, filters, explicitWindow ->
            val today = DateTimeUtils.todayLocalDate()
            val window = explicitWindow ?: AgendaEngine.boundingRangeForSources(sources, today)
            AgendaEngine.expand(
                window = window,
                sources = sources,
                filters = filters,
                today = today,
                nowEpoch = DateTimeUtils.nowEpochMillis()
            )
        }

    fun observeVirtualRecurringEvents(): Flow<List<EventWithDetails>> =
        observeAgendaSources().combine(flowOf(Unit)) { sources, _ ->
            val today = DateTimeUtils.todayLocalDate()
            val window = AgendaEngine.boundingRangeForSources(sources, today)
            AgendaEngine.expand(
                window = window,
                sources = sources,
                filters = AgendaFilters(kindFilter = AgendaOccurrenceKind.EVENT, showPaid = true),
                today = today,
                nowEpoch = DateTimeUtils.nowEpochMillis()
            )
                .filter { it.isVirtualRecurrence }
                .mapNotNull { AgendaEngine.toVirtualEventWithDetails(it, sources) }
                .distinctBy { it.event.id }
                .sortedBy { it.event.startAt }
        }
}
