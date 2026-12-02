package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.CardWithStatements
import com.nexus.app.domain.model.DashboardSnapshot
import com.nexus.app.domain.model.DatabaseTableCounts
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinanceSummary
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GlobalSearchResults
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.YearMonth

internal class RepositoryDashboardAndSearchObservers(
    private val database: NexusDatabase,
    private val queries: RepositoryQueryObservers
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
    private val errorLogDao = database.errorLogDao()
    private val reminderDao = database.reminderDao()
    private val routineSettingsDao = database.routineAssistantSettingsDao()
    private val briefingHistoryDao = database.briefingHistoryDao()
    private val personalizationSettingsDao = database.personalizationSettingsDao()
    private val quoteDao = database.quoteDao()
    private val personalGoalDao = database.personalGoalDao()
    private val goalMilestoneDao = database.goalMilestoneDao()
    private val goalProgressLogDao = database.goalProgressLogDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val scheduleChecklistItemDao = database.scheduleChecklistItemDao()

    fun observeDashboard(): Flow<DashboardSnapshot> {
        val core = combine(
            queries.observeSettings(),
            queries.observeAgendaSources(),
            queries.observeTasksWithDetails(),
            queries.observeProjectsWithProgress()
        ) { settings, agendaSources, tasks, projects ->
            listOf(settings, agendaSources, tasks, projects)
        }
        val financeAndEvents = combine(
            queries.observeEventsWithDetails(),
            queries.observeFinanceSummary(),
            queries.observeTransactionsWithDetails(),
            queries.observeCardsWithStatements()
        ) { events, finance, transactions, cards ->
            listOf(events, finance, transactions, cards)
        }
        val phase6Flow = combine(
            queries.observePersonalizationSettings(),
            queries.observeQuotes(),
            queries.observePersonalGoalsWithDetails(),
            queries.observeFinancialGoals()
        ) { personalization, quotes, personalGoals, financialGoals ->
            listOf(personalization, quotes, personalGoals, financialGoals)
        }

        return combine(core, financeAndEvents, phase6Flow) { coreList, finList, p6List ->
            val settings = coreList[0] as SettingsEntity
            val agendaSources = coreList[1] as AgendaSources
            @Suppress("UNCHECKED_CAST")
            val tasksWithDetails = coreList[2] as List<TaskWithDetails>
            @Suppress("UNCHECKED_CAST")
            val projects = coreList[3] as List<ProjectWithProgress>

            @Suppress("UNCHECKED_CAST")
            val events = finList[0] as List<EventWithDetails>
            val financeSummary = finList[1] as FinanceSummary
            @Suppress("UNCHECKED_CAST")
            val allTransactions = finList[2] as List<TransactionWithDetails>
            @Suppress("UNCHECKED_CAST")
            val cardsWithStatements = finList[3] as List<CardWithStatements>

            val personalization = p6List[0] as PersonalizationSettingsEntity
            @Suppress("UNCHECKED_CAST")
            val quotes = p6List[1] as List<QuoteEntity>
            @Suppress("UNCHECKED_CAST")
            val personalGoals = p6List[2] as List<PersonalGoalWithDetails>
            @Suppress("UNCHECKED_CAST")
            val financialGoals = p6List[3] as List<FinancialGoalEntity>

            val now = DateTimeUtils.nowEpochMillis()
            val today = DateTimeUtils.todayLocalDate()
            val todayIso = today.toString()

            val agendaWindow = AgendaEngine.boundingRangeForSources(agendaSources, today)
            val agendaOccurrences = AgendaEngine.expand(
                window = agendaWindow,
                sources = agendaSources,
                filters = AgendaFilters(showPaid = true),
                today = today,
                nowEpoch = now
            )

            val appointments = agendaOccurrences
                .filter { it.sourceType == AgendaSourceType.APPOINTMENT }
                .mapNotNull { AgendaEngine.toAppointmentItem(it, agendaSources) }
            val todayAppointments = appointments.filter { it.date == today }
            val nextAppointment = appointments
                .filter { !it.appointment.isAllDay && it.appointment.endAt >= now }
                .minByOrNull { it.appointment.startAt }
                ?: appointments.firstOrNull { it.date >= today }

            val overdueTasks = tasksWithDetails.filter { AgendaEngine.isTaskOverdue(it.task, now, today) }
            val priorityTasksToday = tasksWithDetails
                .filter { details ->
                    val t = details.task
                    !t.status.isTerminal && (
                        (t.dueAt != null && DateTimeUtils.epochToLocalDate(t.dueAt) == today) ||
                            t.priority == TaskPriority.URGENT ||
                            t.priority == TaskPriority.HIGH
                        )
                }
                .sortedWith(
                    compareByDescending<TaskWithDetails> { it.task.priority.sortRank }
                        .thenBy { it.task.dueAt ?: Long.MAX_VALUE }
                )
                .take(8)

            val startOfTodayEpoch = DateTimeUtils.localDateToStartOfDayEpoch(today)
            val materializedUpcomingEvents = events
                .filter { it.event.eventStatus != EventLifecycleStatus.CANCELLED && it.event.endAt >= startOfTodayEpoch }
            val virtualUpcomingEvents = agendaOccurrences
                .filter { it.sourceType == AgendaSourceType.EVENT && it.isVirtualRecurrence }
                .mapNotNull { AgendaEngine.toVirtualEventWithDetails(it, agendaSources) }
                .filter {
                    it.event.eventStatus != EventLifecycleStatus.CANCELLED &&
                        it.event.endAt >= startOfTodayEpoch
                }
                .distinctBy { it.event.id }
            val upcomingEvents = (materializedUpcomingEvents + virtualUpcomingEvents)
                .sortedBy { it.event.startAt }
                .take(8)

            val upcomingPayments = allTransactions
                .filter {
                    AgendaEngine.isDirectAgendaBill(it.transaction)
                }
                .sortedWith(
                    compareByDescending<TransactionWithDetails> { it.transaction.status == FinancialStatus.OVERDUE }
                        .thenBy { it.transaction.dueAt ?: Long.MAX_VALUE }
                )
                .take(8)

            val openStatements = cardsWithStatements
                .flatMap { it.statements }
                .filter { it.statement.status != StatementStatus.PAID && it.totalCents > 0L }
                .sortedBy { it.statement.dueAt }

            val pendingCount = tasksWithDetails.count { !it.task.status.isTerminal }
            val completedCount = tasksWithDetails.count { it.task.status == TaskStatus.COMPLETED }
            val taskDistribution = computeMonthlyTaskDistributionImpl(
                tasks = tasksWithDetails.map { it.task },
                targetMonth = YearMonth.from(today),
                nowEpoch = now,
                today = today
            )
            val activeProjects = projects.filter { it.project.status == ProjectStatus.ACTIVE }
            val activeProjectsCount = activeProjects.size

            val blocks = parseDashboardBlocksImpl(personalization.dashboardBlocksJson)
            val (quoteSelection, _) = selectDailyQuoteImpl(
                quotes = quotes,
                personalization = personalization,
                todayIso = todayIso
            )

            DashboardSnapshot(
                userName = settings.userName.ifBlank { "Enzo" },
                todayAppointments = todayAppointments,
                nextAppointment = nextAppointment,
                priorityTasksToday = priorityTasksToday,
                overdueTasks = overdueTasks,
                upcomingEvents = upcomingEvents,
                financeSummary = financeSummary,
                pendingCount = pendingCount,
                completedCount = completedCount,
                taskDistribution = taskDistribution,
                activeProjectsCount = activeProjectsCount,
                totalItemsInDb = tasksWithDetails.size + appointments.size + projects.size + events.size + personalGoals.size + allTransactions.size,
                personalization = personalization,
                blocks = blocks,
                dailyQuoteSelection = quoteSelection,
                personalGoals = personalGoals,
                financialGoals = financialGoals,
                upcomingPayments = upcomingPayments,
                openStatements = openStatements,
                activeProjects = activeProjects
            )
        }
    }

    fun observeGlobalSearch(query: String): Flow<GlobalSearchResults> {
        val clean = query.trim()
        if (clean.isEmpty()) return flowOf(GlobalSearchResults())

        val searchFlow = combine(
            taskDao.search(clean),
            projectDao.search(clean),
            eventDao.search(clean),
            appointmentDao.search(clean),
            transactionDao.search(clean)
        ) { t, p, e, a, tx ->
            listOf(t, p, e, a, tx)
        }

        val contextFlow = combine(
            creditCardDao.search(clean),
            queries.observeTasksWithDetails(),
            queries.observeProjectsWithProgress(),
            queries.observeEventsWithDetails(),
            queries.observeTransactionsWithDetails()
        ) { cards, tasks, projects, events, txs ->
            listOf(cards, tasks, projects, events, txs)
        }

        val goalsFlow = combine(
            personalGoalDao.search(clean),
            queries.observePersonalGoalsWithDetails(),
            categoryDao.observeAll(),
            appointmentDao.observeAll(),
            combine(taskRecurrenceDao.observeAll(), recurrenceExceptionDao.observeAll(), eventDao.observeAll()) { r, ex, ev ->
                Triple(r, ex, ev)
            }
        ) { matchedGoals, allGoals, categories, allAppointments, (allRecurrences, allExceptions, allRawEvents) ->
            listOf(matchedGoals, allGoals, categories, allAppointments, allRecurrences, allExceptions, allRawEvents)
        }

        return combine(searchFlow, contextFlow, goalsFlow) { searched, ctx, meta ->
            @Suppress("UNCHECKED_CAST")
            val matchedTaskIds = (searched[0] as List<TaskEntity>).map { it.id }.toSet()
            @Suppress("UNCHECKED_CAST")
            val matchedProjIds = (searched[1] as List<ProjectEntity>).map { it.id }.toSet()
            @Suppress("UNCHECKED_CAST")
            val matchedEventIds = (searched[2] as List<EventEntity>).map { it.id }.toSet()
            @Suppress("UNCHECKED_CAST")
            val matchedAppointments = searched[3] as List<AppointmentEntity>
            @Suppress("UNCHECKED_CAST")
            val matchedTxIds = (searched[4] as List<TransactionEntity>).map { it.id }.toSet()

            @Suppress("UNCHECKED_CAST")
            val matchedCards = ctx[0] as List<CreditCardEntity>
            @Suppress("UNCHECKED_CAST")
            val allTasks = ctx[1] as List<TaskWithDetails>
            @Suppress("UNCHECKED_CAST")
            val allProjects = ctx[2] as List<ProjectWithProgress>
            @Suppress("UNCHECKED_CAST")
            val allEvents = ctx[3] as List<EventWithDetails>
            @Suppress("UNCHECKED_CAST")
            val allTx = ctx[4] as List<TransactionWithDetails>

            @Suppress("UNCHECKED_CAST")
            val matchedGoals = meta[0] as List<PersonalGoalEntity>
            @Suppress("UNCHECKED_CAST")
            val allGoals = meta[1] as List<PersonalGoalWithDetails>
            @Suppress("UNCHECKED_CAST")
            val categories = meta[2] as List<CategoryEntity>
            @Suppress("UNCHECKED_CAST")
            val allAppointments = meta[3] as List<AppointmentEntity>
            @Suppress("UNCHECKED_CAST")
            val allRecurrences = meta[4] as List<TaskRecurrenceEntity>
            @Suppress("UNCHECKED_CAST")
            val allExceptions = meta[5] as List<RecurrenceExceptionEntity>
            @Suppress("UNCHECKED_CAST")
            val allRawEvents = meta[6] as List<EventEntity>
            val matchedGoalIds = matchedGoals.map { it.id }.toSet()

            val today = DateTimeUtils.todayLocalDate()
            val searchWindow = DateRange(today, today.plusDays(60))
            val categoryMap = categories.associateBy { it.id }
            val rawEventMap = allRawEvents.associateBy { it.id }
            val conflictMap = AgendaEngine.computeAppointmentConflicts(
                appointments = allAppointments,
                taskRecurrences = allRecurrences,
                recurrenceExceptions = allExceptions,
                window = searchWindow
            )
            val cleanLower = clean.lowercase()

            val virtualApptMatches = RecurrenceEngine.projectVirtualAppointments(
                window = searchWindow,
                recurrences = allRecurrences,
                exceptions = allExceptions,
                materializedAppointments = allAppointments
            ).filter { proj ->
                proj.effectiveTitle.lowercase().contains(cleanLower) ||
                    proj.effectiveDescription.lowercase().contains(cleanLower) ||
                    proj.effectiveLocation.lowercase().contains(cleanLower)
            }.map { proj ->
                val vAppt = proj.toVirtualAppointmentEntity()
                AgendaItem.AppointmentItem(
                    appointment = vAppt,
                    category = proj.recurrence.categoryId?.let { categoryMap[it] },
                    conflictTitles = conflictMap[AgendaEngine.virtualAppointmentConflictKey(proj.recurrence.id, proj.occurrenceDateIso)].orEmpty(),
                    date = DateTimeUtils.epochToLocalDate(proj.startAt),
                    event = proj.recurrence.eventId?.let { rawEventMap[it] },
                    recurrenceId = proj.recurrence.id,
                    occurrenceDateIso = proj.occurrenceDateIso,
                    isVirtualRecurrence = true
                )
            }

            val virtualEventMatches = RecurrenceEngine.projectVirtualEvents(
                window = searchWindow,
                recurrences = allRecurrences,
                exceptions = allExceptions,
                materializedEvents = allRawEvents
            ).filter { proj ->
                proj.effectiveTitle.lowercase().contains(cleanLower) ||
                    proj.effectiveDescription.lowercase().contains(cleanLower) ||
                    proj.effectiveLocationName.lowercase().contains(cleanLower) ||
                    proj.effectiveCity.lowercase().contains(cleanLower)
            }.map { proj ->
                EventWithDetails(
                    event = proj.toVirtualEventEntity(),
                    category = proj.recurrence.categoryId?.let { categoryMap[it] },
                    creditCard = null,
                    linkedTasks = emptyList(),
                    linkedTransactions = emptyList()
                )
            }

            val materializedApptItems = matchedAppointments.map { appt ->
                AgendaItem.AppointmentItem(
                    appointment = appt,
                    category = appt.categoryId?.let { categoryMap[it] },
                    conflictTitles = conflictMap[appt.id].orEmpty(),
                    date = DateTimeUtils.epochToLocalDate(appt.startAt),
                    event = appt.eventId?.let { rawEventMap[it] },
                    recurrenceId = appt.recurrenceId,
                    occurrenceDateIso = appt.occurrenceDateIso,
                    isVirtualRecurrence = false
                )
            }

            GlobalSearchResults(
                tasks = allTasks.filter { it.task.id in matchedTaskIds },
                projects = allProjects.filter { it.project.id in matchedProjIds },
                events = (allEvents.filter { it.event.id in matchedEventIds } + virtualEventMatches)
                    .sortedBy { it.event.startAt },
                appointments = (materializedApptItems + virtualApptMatches)
                    .sortedBy { it.appointment.startAt },
                transactions = allTx.filter { it.transaction.id in matchedTxIds },
                creditCards = matchedCards,
                personalGoals = allGoals.filter { it.goal.id in matchedGoalIds }
            )
        }
    }

    fun observeDatabaseTableCounts(): Flow<DatabaseTableCounts> {
        val part1 = combine(
            listOf(
                settingsDao.observeCount(),
                categoryDao.observeCount(),
                projectDao.observeCount(),
                eventDao.observeCount(),
                taskDao.observeCount(),
                subtaskDao.observeCount(),
                appointmentDao.observeCount(),
                creditCardDao.observeCount(),
                statementDao.observeCount(),
                installmentPurchaseDao.observeCount()
            )
        ) { it }

        val part2 = combine(
            listOf(
                recurringRuleDao.observeCount(),
                transactionDao.observeCount(),
                loanDao.observeCount(),
                budgetDao.observeCount(),
                financialGoalDao.observeCount(),
                auditHistoryDao.observeCount(),
                errorLogDao.observeCount(),
                reminderDao.observeCount(),
                routineSettingsDao.observeCount(),
                briefingHistoryDao.observeCount()
            )
        ) { it }

        val part3 = combine(
            listOf(
                personalizationSettingsDao.observeCount(),
                quoteDao.observeCount(),
                personalGoalDao.observeCount(),
                goalMilestoneDao.observeCount(),
                goalProgressLogDao.observeCount(),
                taskRecurrenceDao.observeCount(),
                recurrenceExceptionDao.observeCount(),
                scheduleChecklistItemDao.observeCount()
            )
        ) { it }

        return combine(part1, part2, part3) { a, b, c ->
            DatabaseTableCounts(
                settings = a[0],
                categories = a[1],
                projects = a[2],
                events = a[3],
                tasks = a[4],
                subtasks = a[5],
                appointments = a[6],
                creditCards = a[7],
                statements = a[8],
                installmentPurchases = a[9],
                recurringRules = b[0],
                transactions = b[1],
                loans = b[2],
                budgets = b[3],
                financialGoals = b[4],
                auditHistory = b[5],
                errorLogs = b[6],
                reminders = b[7],
                routineSettings = b[8],
                briefingHistory = b[9],
                personalizationSettings = c[0],
                quotes = c[1],
                personalGoals = c[2],
                goalMilestones = c[3],
                goalProgressLogs = c[4],
                recurrences = c[5],
                recurrenceExceptions = c[6],
                scheduleChecklistItems = c[7]
            )
        }
    }

    fun observeLatestErrorLogs(): Flow<List<ErrorLogEntity>> = errorLogDao.observeLatest50()
}
