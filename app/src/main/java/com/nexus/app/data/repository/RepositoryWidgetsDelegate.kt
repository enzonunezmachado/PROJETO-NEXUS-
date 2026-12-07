package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.StatementWithDetails
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.domain.rules.FinanceRules
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.widgets.AllWidgetSnapshots
import com.nexus.app.widgets.EventsWidgetSnapshot
import com.nexus.app.widgets.FinanceWidgetSnapshot
import com.nexus.app.widgets.MyDayAppointmentRow
import com.nexus.app.widgets.MyDayTaskRow
import com.nexus.app.widgets.MyDayWidgetSnapshot
import com.nexus.app.widgets.MyTasksWidgetSnapshot
import com.nexus.app.widgets.NexusSummaryWidgetSnapshot
import com.nexus.app.widgets.WidgetDueTransactionRow
import com.nexus.app.widgets.WidgetEventRow
import com.nexus.app.widgets.WidgetOpenStatementRow
import com.nexus.app.widgets.WidgetTaskRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

internal class RepositoryWidgetsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives
) {
    private val settingsDao = database.settingsDao()
    private val categoryDao = database.categoryDao()
    private val projectDao = database.projectDao()
    private val eventDao = database.eventDao()
    private val taskDao = database.taskDao()
    private val appointmentDao = database.appointmentDao()
    private val creditCardDao = database.creditCardDao()
    private val statementDao = database.creditCardStatementDao()
    private val transactionDao = database.transactionDao()
    private val financialGoalDao = database.financialGoalDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()

    suspend fun canCompleteTaskFromWidget(taskId: String): Boolean = withContext(Dispatchers.IO) {
        val task = taskDao.getById(taskId) ?: return@withContext false
        !task.status.isTerminal && task.status != TaskStatus.BLOCKED
    }

    suspend fun completeTaskFromWidget(taskId: String): Result<Unit> = core.safeDbCall("Widgets") {
        val task = taskDao.getById(taskId)
            ?: throw IllegalStateException("Tarefa não encontrada.")
        if (task.status.isTerminal || task.status == TaskStatus.BLOCKED) {
            throw IllegalStateException("Tarefas bloqueadas, concluídas ou canceladas não podem ser concluídas pelo widget.")
        }
        val now = DateTimeUtils.nowEpochMillis()
        val updated = task.copy(
            status = TaskStatus.COMPLETED,
            completedAt = now,
            updatedAt = now
        )
        var materializedNext: Pair<TaskEntity, Int?>? = null
        database.withTransaction {
            taskDao.update(updated)
            materializedNext = syncPrimitives.materializeNextOccurrenceIfNeededInternal(updated, now)
            core.recordAudit("TaskWidget", taskId, "Tarefa concluída pelo widget", task.title)
        }
        syncPrimitives.syncTaskReminder(updated, overrideMinutesBefore = null)
        materializedNext?.let { (nextTask, recRemMins) ->
            syncPrimitives.syncTaskReminder(nextTask, overrideMinutesBefore = recRemMins)
        }
        core.notifyWidgetsChanged()
    }

    suspend fun loadAllWidgetSnapshots(): Result<AllWidgetSnapshots> = core.safeDbCall("Widgets") {
        val now = DateTimeUtils.nowEpochMillis()
        val today = DateTimeUtils.todayLocalDate()
        val settings = settingsDao.getSettings()
            ?: com.nexus.app.data.db.entity.SettingsEntity(createdAt = now, updatedAt = now)
        val appointments = appointmentDao.getAllOnce()
        val tasks = taskDao.getAllOnce()
        val projects = projectDao.getAllOnce()
        val categories = categoryDao.getAllOnce()
        val events = eventDao.getAllOnce()
        val transactions = transactionDao.getAllOnce()
        val statements = statementDao.getAllOnce()
        val cards = creditCardDao.getAllOnce()
        val goals = financialGoalDao.getAllOnce()
        val recurrences = taskRecurrenceDao.getAllOnce()
        val exceptions = recurrenceExceptionDao.getAllOnce()

        AllWidgetSnapshots(
            myDay = buildMyDayWidgetSnapshotImpl(
                appointments = appointments,
                tasks = tasks,
                today = today,
                nowEpoch = now,
                taskRecurrences = recurrences,
                recurrenceExceptions = exceptions
            ),
            myTasks = buildMyTasksWidgetSnapshotImpl(
                tasks = tasks,
                projects = projects,
                today = today,
                nowEpoch = now
            ),
            finance = buildFinanceWidgetSnapshotImpl(
                declaredBalanceCents = settings.declaredBalanceCents,
                transactions = transactions,
                statements = statements,
                cards = cards,
                today = today
            ),
            summary = buildNexusSummaryWidgetSnapshotImpl(
                appointments = appointments,
                tasks = tasks,
                projects = projects,
                categories = categories,
                events = events,
                transactions = transactions,
                statements = statements,
                cards = cards,
                goals = goals,
                today = today,
                nowEpoch = now,
                taskRecurrences = recurrences,
                recurrenceExceptions = exceptions
            ),
            events = buildEventsWidgetSnapshotImpl(
                events = events,
                today = today,
                taskRecurrences = recurrences,
                recurrenceExceptions = exceptions
            ),
            loadedAtEpoch = now
        )
    }
}

internal fun buildMyDayWidgetSnapshotImpl(
    appointments: List<AppointmentEntity>,
    tasks: List<TaskEntity>,
    today: LocalDate,
    nowEpoch: Long,
    taskRecurrences: List<TaskRecurrenceEntity>,
    recurrenceExceptions: List<RecurrenceExceptionEntity>
): MyDayWidgetSnapshot {
    val todayOccurrences = AgendaEngine.expand(
        window = DateRange(today, today),
        sources = AgendaSources(
            appointments = appointments,
            tasks = tasks,
            taskRecurrences = taskRecurrences,
            recurrenceExceptions = recurrenceExceptions
        ),
        filters = AgendaFilters(),
        today = today,
        nowEpoch = nowEpoch
    )
    val appointmentMap = appointments.associateBy { it.id }
    val taskMap = tasks.associateBy { it.id }
    val recMap = taskRecurrences.associateBy { it.id }
    val exMap = recurrenceExceptions.associateBy { it.recurrenceId to it.occurrenceDateIso }

    val todayAppointments = todayOccurrences
        .filter { it.sourceType == AgendaSourceType.APPOINTMENT }
        .mapNotNull { occ ->
            if (occ.isVirtualRecurrence) {
                val rec = occ.recurrenceId?.let { recMap[it] } ?: return@mapNotNull null
                val anchorIso = occ.seriesOccurrenceDateIso ?: occ.occurrenceDateIso
                val ex = exMap[rec.id to anchorIso]
                val isOverride = ex?.exceptionType == RecurrenceExceptionType.OVERRIDE
                val loc = if (isOverride && ex?.overrideLocation != null) ex.overrideLocation else rec.location
                val endEpoch = occ.endAt ?: (occ.startAt + rec.durationMillis.coerceAtLeast(60_000L))
                val timeLabel = if (occ.isAllDay) {
                    "Dia inteiro"
                } else {
                    "${DateTimeUtils.formatTime(occ.startAt)} - ${DateTimeUtils.formatTime(endEpoch)}"
                }
                MyDayAppointmentRow(
                    id = RecurrenceEngine.virtualOccurrenceId(rec.id, anchorIso),
                    title = occ.title,
                    timeLabel = timeLabel,
                    location = loc,
                    hasConflict = occ.hasConflict
                )
            } else {
                val appt = appointmentMap[occ.sourceId] ?: return@mapNotNull null
                val timeLabel = if (appt.isAllDay) {
                    "Dia inteiro"
                } else {
                    "${DateTimeUtils.formatTime(appt.startAt)} - ${DateTimeUtils.formatTime(appt.endAt)}"
                }
                MyDayAppointmentRow(
                    id = appt.id,
                    title = appt.title,
                    timeLabel = timeLabel,
                    location = appt.location,
                    hasConflict = occ.hasConflict
                )
            }
        }

    val tasksDueToday = todayOccurrences
        .filter { it.sourceType == AgendaSourceType.TASK }
        .mapNotNull { occ ->
            if (occ.isVirtualRecurrence) {
                val rec = occ.recurrenceId?.let { recMap[it] } ?: return@mapNotNull null
                MyDayTaskRow(
                    id = RecurrenceEngine.virtualOccurrenceId(rec.id, occ.occurrenceDateIso),
                    title = occ.title,
                    priority = rec.priority,
                    status = TaskStatus.NOT_STARTED,
                    timeLabel = if (rec.hasDueTime) DateTimeUtils.formatTime(occ.startAt) else "Hoje",
                    isOverdue = occ.isOverdue
                )
            } else {
                val task = taskMap[occ.sourceId] ?: return@mapNotNull null
                if (task.status.isTerminal) return@mapNotNull null
                MyDayTaskRow(
                    id = task.id,
                    title = task.title,
                    priority = task.priority,
                    status = task.status,
                    timeLabel = if (task.hasDueTime && task.dueAt != null) DateTimeUtils.formatTime(task.dueAt) else "Hoje",
                    isOverdue = AgendaEngine.isTaskOverdue(task, nowEpoch, today)
                )
            }
        }
        .sortedWith(compareByDescending<MyDayTaskRow> { it.priority.sortRank })

    val completedToday = tasks.count {
        it.status == TaskStatus.COMPLETED &&
            it.completedAt != null &&
            DateTimeUtils.epochToLocalDate(it.completedAt) == today
    }
    val totalCompleted = tasks.count { it.status == TaskStatus.COMPLETED }
    val pendingCount = tasks.count { !it.status.isTerminal }

    return MyDayWidgetSnapshot(
        date = today,
        dateFormatted = DateTimeUtils.formatFullDateWithWeekday(today),
        appointments = todayAppointments,
        tasksDueToday = tasksDueToday,
        completedTasksTodayCount = completedToday,
        totalCompletedTasksCount = totalCompleted,
        pendingTasksCount = pendingCount
    )
}

internal fun buildMyTasksWidgetSnapshotImpl(
    tasks: List<TaskEntity>,
    projects: List<ProjectEntity>,
    today: LocalDate,
    nowEpoch: Long
): MyTasksWidgetSnapshot {
    val projectMap = projects.associateBy { it.id }
    val pending = tasks.filter { !it.status.isTerminal }
    val sorted = pending.sortedWith(
        compareByDescending<TaskEntity> { it.priority.sortRank }
            .thenBy { it.dueAt ?: Long.MAX_VALUE }
            .thenBy { it.createdAt }
    )
    val rows = sorted.map { task ->
        val overdue = AgendaEngine.isTaskOverdue(task, nowEpoch, today)
        val dueLabel = task.dueAt?.let { due ->
            if (task.hasDueTime) {
                "${DateTimeUtils.formatDayMonth(DateTimeUtils.epochToLocalDate(due))} ${DateTimeUtils.formatTime(due)}"
            } else {
                DateTimeUtils.formatDate(due)
            }
        }
        WidgetTaskRow(
            id = task.id,
            title = task.title,
            projectName = task.projectId?.let { projectMap[it]?.name },
            dueLabel = dueLabel,
            priority = task.priority,
            status = task.status,
            isOverdue = overdue,
            canCompleteFromWidget = !task.status.isTerminal && task.status != TaskStatus.BLOCKED
        )
    }
    val urgentOrHigh = pending.count {
        it.priority == TaskPriority.URGENT || it.priority == TaskPriority.HIGH
    }
    return MyTasksWidgetSnapshot(
        tasks = rows,
        pendingTasksCount = pending.size,
        urgentOrHighCount = urgentOrHigh
    )
}

internal fun buildFinanceWidgetSnapshotImpl(
    declaredBalanceCents: Long,
    transactions: List<TransactionEntity>,
    statements: List<CreditCardStatementEntity>,
    cards: List<CreditCardEntity>,
    today: LocalDate
): FinanceWidgetSnapshot {
    val startOfToday = DateTimeUtils.startOfDayEpoch(today)
    val effectiveTx = transactions.map { FinanceRules.effectiveTransactionStatus(it, today) }
    val activeTx = effectiveTx.filter { it.status != FinancialStatus.CANCELLED }
    val monthlyTotals = FinanceRules.computeMonthlyFinanceSummary(
        transactions = transactions,
        targetMonth = YearMonth.from(today),
        today = today
    )

    val cardMap = cards.associateBy { it.id }
    val txByStatement = transactions.groupBy { it.statementId }
    val openStatements = statements.mapNotNull { rawStmt ->
        val effStmt = if (rawStmt.status != StatementStatus.PAID && rawStmt.dueAt < startOfToday) {
            rawStmt.copy(status = StatementStatus.OVERDUE)
        } else {
            rawStmt
        }
        if (effStmt.status == StatementStatus.PAID) return@mapNotNull null
        val card = cardMap[effStmt.creditCardId] ?: return@mapNotNull null
        val total = txByStatement[effStmt.id].orEmpty()
            .filter { it.type == TransactionType.EXPENSE && it.status != FinancialStatus.CANCELLED }
            .sumOf { it.amountCents }
        if (total <= 0L) return@mapNotNull null
        WidgetOpenStatementRow(
            statementId = effStmt.id,
            cardName = card.name,
            yearMonth = effStmt.yearMonth,
            totalCents = total,
            dueAt = effStmt.dueAt,
            isOverdue = effStmt.status == StatementStatus.OVERDUE
        )
    }.sortedBy { it.dueAt }

    val upcomingDueRows = activeTx
        .filter { it.status != FinancialStatus.SETTLED && it.dueAt != null }
        .sortedWith(
            compareByDescending<TransactionEntity> { it.status == FinancialStatus.OVERDUE }
                .thenBy { it.dueAt ?: Long.MAX_VALUE }
        )
        .map { tx ->
            WidgetDueTransactionRow(
                id = tx.id,
                description = tx.description,
                type = tx.type,
                amountCents = tx.amountCents,
                dueAt = tx.dueAt ?: tx.occurredAt,
                status = tx.status,
                isOverdue = tx.status == FinancialStatus.OVERDUE
            )
        }

    return FinanceWidgetSnapshot(
        declaredBalanceCents = declaredBalanceCents,
        plannedIncomeCents = monthlyTotals.plannedIncomeCents,
        receivedIncomeCents = monthlyTotals.receivedIncomeCents,
        plannedExpenseCents = monthlyTotals.pendingExpenseCents,
        paidExpenseCents = monthlyTotals.paidExpenseCents,
        overdueExpenseCents = monthlyTotals.overdueExpenseCents,
        overdueCount = monthlyTotals.overdueCount,
        openStatementsCount = openStatements.size,
        openStatementsTotalCents = openStatements.sumOf { it.totalCents },
        overdueStatementsCount = openStatements.count { it.isOverdue },
        upcomingDueTransactions = upcomingDueRows,
        openStatements = openStatements
    )
}

internal fun buildNexusSummaryWidgetSnapshotImpl(
    appointments: List<AppointmentEntity>,
    tasks: List<TaskEntity>,
    projects: List<ProjectEntity>,
    categories: List<CategoryEntity>,
    events: List<EventEntity>,
    transactions: List<TransactionEntity>,
    statements: List<CreditCardStatementEntity>,
    cards: List<CreditCardEntity>,
    goals: List<FinancialGoalEntity>,
    today: LocalDate,
    nowEpoch: Long,
    taskRecurrences: List<TaskRecurrenceEntity>,
    recurrenceExceptions: List<RecurrenceExceptionEntity>
): NexusSummaryWidgetSnapshot {
    val startOfToday = DateTimeUtils.localDateToStartOfDayEpoch(today)
    val projectMap = projects.associateBy { it.id }
    val catMap = categories.associateBy { it.id }
    val cardMap = cards.associateBy { it.id }

    val pendingTasks = tasks.filter { !it.status.isTerminal }
    val overdueTasksCount = pendingTasks.count { AgendaEngine.isTaskOverdue(it, nowEpoch, today) }
    val topTaskEntity = pendingTasks.sortedWith(
        compareByDescending<TaskEntity> { it.priority.sortRank }
            .thenBy { it.dueAt ?: Long.MAX_VALUE }
    ).firstOrNull()
    val topTask = topTaskEntity?.let { t ->
        TaskWithDetails(
            task = t,
            project = t.projectId?.let { projectMap[it] },
            category = t.categoryId?.let { catMap[it] },
            event = null,
            subtasks = emptyList()
        )
    }

    val widgetSources = AgendaSources(
        appointments = appointments,
        tasks = tasks,
        projects = projects,
        categories = categories,
        events = events,
        taskRecurrences = taskRecurrences,
        recurrenceExceptions = recurrenceExceptions
    )
    val todayOccurrences = AgendaEngine.expand(
        window = DateRange(today, today),
        sources = widgetSources,
        filters = AgendaFilters(),
        today = today,
        nowEpoch = nowEpoch
    )
    val todayAppointmentOccurrences = todayOccurrences.filter { it.sourceType == AgendaSourceType.APPOINTMENT }
    val nextApptOccurrence = todayAppointmentOccurrences.firstOrNull { occ ->
        val endEpoch = occ.endAt ?: occ.startAt
        !occ.isAllDay && endEpoch >= nowEpoch
    } ?: todayAppointmentOccurrences.firstOrNull()
    val nextAppointment = nextApptOccurrence?.let { occ ->
        AgendaEngine.toAppointmentItem(occ, widgetSources)
    }

    val materializedUpcomingEvents = events
        .filter { it.eventStatus != EventLifecycleStatus.CANCELLED && it.endAt >= startOfToday }
        .map { ev ->
            EventWithDetails(
                event = ev,
                category = ev.categoryId?.let { catMap[it] },
                creditCard = ev.creditCardId?.let { cardMap[it] },
                linkedTasks = emptyList(),
                linkedTransactions = emptyList()
            )
        }
    val virtualUpcomingEvents = RecurrenceEngine.projectVirtualEvents(
        window = DateRange(today, today.plusDays(90)),
        recurrences = taskRecurrences,
        exceptions = recurrenceExceptions,
        materializedEvents = events
    )
        .filter { it.recurrence.eventStatus != EventLifecycleStatus.CANCELLED && it.endAt >= startOfToday }
        .map { proj ->
            EventWithDetails(
                event = proj.toVirtualEventEntity(),
                category = proj.recurrence.categoryId?.let { catMap[it] },
                creditCard = null,
                linkedTasks = emptyList(),
                linkedTransactions = emptyList()
            )
        }
    val upcomingEvents = (materializedUpcomingEvents + virtualUpcomingEvents)
        .sortedBy { it.event.startAt }
    val nextEvent = upcomingEvents.firstOrNull()

    val financeSnap = buildFinanceWidgetSnapshotImpl(
        declaredBalanceCents = 0L,
        transactions = transactions,
        statements = statements,
        cards = cards,
        today = today
    )
    val txByStatement = transactions.groupBy { it.statementId }
    val openStatementDetails = statements.mapNotNull { rawStmt ->
        val effStmt = if (rawStmt.status != StatementStatus.PAID && rawStmt.dueAt < startOfToday) {
            rawStmt.copy(status = StatementStatus.OVERDUE)
        } else {
            rawStmt
        }
        if (effStmt.status == StatementStatus.PAID) return@mapNotNull null
        val card = cardMap[effStmt.creditCardId] ?: return@mapNotNull null
        val linked = txByStatement[effStmt.id].orEmpty()
        if (linked.none { it.type == TransactionType.EXPENSE && it.status != FinancialStatus.CANCELLED }) {
            return@mapNotNull null
        }
        StatementWithDetails(statement = effStmt, card = card, transactions = emptyList())
    }

    val upcomingDueCount = financeSnap.upcomingDueTransactions.count { !it.isOverdue }

    return NexusSummaryWidgetSnapshot(
        dateFormatted = DateTimeUtils.formatFullDateWithWeekday(today),
        pendingTasksCount = pendingTasks.size,
        overdueTasksCount = overdueTasksCount,
        topTask = topTask,
        todayAppointmentsCount = todayAppointmentOccurrences.size,
        nextAppointment = nextAppointment,
        upcomingEventsCount = upcomingEvents.size,
        nextEvent = nextEvent,
        upcomingDueCount = upcomingDueCount,
        overdueBillsCount = financeSnap.overdueCount,
        nextDueTransaction = financeSnap.upcomingDueTransactions.firstOrNull(),
        openStatementsCount = financeSnap.openStatementsCount,
        openStatements = openStatementDetails,
        goalsCount = goals.size,
        goalsTotalTargetCents = goals.sumOf { it.targetAmountCents },
        goalsTotalCurrentCents = goals.sumOf { it.currentAmountCents },
        topGoalName = goals.firstOrNull()?.name
    )
}

internal fun buildEventsWidgetSnapshotImpl(
    events: List<EventEntity>,
    today: LocalDate,
    taskRecurrences: List<TaskRecurrenceEntity>,
    recurrenceExceptions: List<RecurrenceExceptionEntity>
): EventsWidgetSnapshot {
    val startOfToday = DateTimeUtils.localDateToStartOfDayEpoch(today)
    val materialized = events
        .filter { it.eventStatus != EventLifecycleStatus.CANCELLED && it.endAt >= startOfToday }
        .map { ev ->
            WidgetEventRow(
                id = ev.id,
                name = ev.name,
                startAt = ev.startAt,
                endAt = ev.endAt,
                locationLabel = ev.locationName.ifBlank { ev.address },
                cityState = listOf(ev.city, ev.state).filter { it.isNotBlank() }.joinToString(" · "),
                coverUri = ev.coverUri,
                coverTintMonochrome = ev.coverTintMonochrome,
                status = ev.eventStatus,
                isVirtual = false
            )
        }
    val virtual = RecurrenceEngine.projectVirtualEvents(
        window = DateRange(today, today.plusDays(90)),
        recurrences = taskRecurrences,
        exceptions = recurrenceExceptions,
        materializedEvents = events
    )
        .filter { it.recurrence.eventStatus != EventLifecycleStatus.CANCELLED && it.endAt >= startOfToday }
        .map { proj ->
            val ev = proj.toVirtualEventEntity()
            WidgetEventRow(
                id = ev.id,
                name = ev.name,
                startAt = ev.startAt,
                endAt = ev.endAt,
                locationLabel = ev.locationName.ifBlank { ev.address },
                cityState = listOf(ev.city, ev.state).filter { it.isNotBlank() }.joinToString(" · "),
                coverUri = ev.coverUri,
                coverTintMonochrome = ev.coverTintMonochrome,
                status = ev.eventStatus,
                isVirtual = true
            )
        }
    val allUpcoming = (materialized + virtual).sortedBy { it.startAt }
    return EventsWidgetSnapshot(
        events = allUpcoming.take(6),
        totalUpcomingCount = allUpcoming.size
    )
}
