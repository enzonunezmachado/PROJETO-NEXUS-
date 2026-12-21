package com.nexus.app

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.BudgetEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.data.wellness.NotyrWellnessState
import com.nexus.app.data.wellness.WorkoutCompletionEntry
import com.nexus.app.data.wellness.WorkoutDayPlan
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.domain.attention.DrawerAttentionKey
import com.nexus.app.domain.attention.NotyrAttentionEngine
import com.nexus.app.domain.attention.NotyrAttentionInput
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.ui.navigation.MainTab
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NotyrAttentionEngineTests {

    private val baseDate: LocalDate = LocalDate.of(2026, 5, 12) // Terça-feira (ISO 2)
    private val baseTime: LocalTime = LocalTime.of(14, 0)
    private val baseNow: Long = DateTimeUtils.localDateTimeToEpoch(baseDate, baseTime)

    private fun baseInput(
        time: LocalTime = baseTime,
        nowMillis: Long = DateTimeUtils.localDateTimeToEpoch(baseDate, time)
    ) = NotyrAttentionInput(
        nowEpochMillis = nowMillis,
        today = baseDate,
        localTime = time,
        wellnessState = NotyrWellnessState(
            workoutSplit = listOf(
                WorkoutDayPlan(dayOfWeek = baseDate.dayOfWeek.value, title = "Peito e Tríceps", isRestDay = true)
            )
        )
    )

    private fun taskWithDetails(
        id: String,
        priority: TaskPriority = TaskPriority.NORMAL,
        status: TaskStatus = TaskStatus.NOT_STARTED,
        dueDate: LocalDate? = baseDate
    ): TaskWithDetails = TaskWithDetails(
        task = TaskEntity(
            id = id,
            title = "Tarefa $id",
            priority = priority,
            status = status,
            dueAt = dueDate?.let { DateTimeUtils.localDateTimeToEpoch(it, LocalTime.of(12, 0)) },
            createdAt = baseNow,
            updatedAt = baseNow
        ),
        project = null,
        category = null,
        subtasks = emptyList()
    )

    private fun transactionWithDetails(
        id: String,
        status: FinancialStatus,
        dueDate: LocalDate = baseDate.minusDays(1)
    ): TransactionWithDetails = TransactionWithDetails(
        transaction = TransactionEntity(
            id = id,
            type = TransactionType.EXPENSE,
            description = "Conta $id",
            amountCents = 15000L,
            status = status,
            occurredAt = baseNow,
            dueAt = DateTimeUtils.localDateTimeToEpoch(dueDate, LocalTime.of(10, 0)),
            createdAt = baseNow,
            updatedAt = baseNow
        ),
        category = null,
        project = null,
        event = null,
        creditCard = null
    )

    private fun appointmentItem(
        id: String,
        startOffsetMinutes: Long,
        hasConflict: Boolean = false
    ): AgendaItem.AppointmentItem = AgendaItem.AppointmentItem(
        appointment = AppointmentEntity(
            id = id,
            title = "Reunião $id",
            startAt = baseNow + startOffsetMinutes * NotyrAttentionEngine.MINUTE_MILLIS,
            endAt = baseNow + (startOffsetMinutes + 30L) * NotyrAttentionEngine.MINUTE_MILLIS,
            createdAt = baseNow,
            updatedAt = baseNow
        ),
        category = null,
        conflictTitles = if (hasConflict) listOf("Conflito simulado") else emptyList(),
        date = baseDate
    )

    private fun eventWithDetails(
        id: String,
        daysFromToday: Long,
        eventStatus: EventLifecycleStatus = EventLifecycleStatus.CONFIRMED,
        ticketStatus: TicketStatus = TicketStatus.FREE,
        checklistDone: Int = 0,
        checklistTotal: Int = 0
    ): EventWithDetails {
        val start = DateTimeUtils.localDateTimeToEpoch(baseDate.plusDays(daysFromToday), LocalTime.of(20, 0))
        return EventWithDetails(
            event = EventEntity(
                id = id,
                name = "Evento $id",
                startAt = start,
                endAt = start + 2 * NotyrAttentionEngine.HOUR_MILLIS,
                eventStatus = eventStatus,
                ticketStatus = ticketStatus,
                createdAt = baseNow,
                updatedAt = baseNow
            ),
            category = null,
            creditCard = null,
            linkedTasks = emptyList(),
            linkedTransactions = emptyList(),
            checklistDoneCount = checklistDone,
            checklistTotalCount = checklistTotal
        )
    }

    @Test
    fun `empty calm state emits no signals and keeps Home absent`() {
        val snap = NotyrAttentionEngine.compute(baseInput())

        assertFalse(snap.tabSignals.containsKey(MainTab.HOME))
        assertEquals(0, snap.tabSignals.size)
        assertEquals(0, snap.drawerSignals.size)
        assertNull(snap.moreButtonSignal)
        assertEquals(AttentionSeverity.NONE, snap.homeSignals.tasks)
        assertEquals(AttentionSeverity.NONE, snap.homeSignals.finance)
    }

    @Test
    fun `tasks rules prioritize critical due high or urgent and warn on 2 plus overdue`() {
        val urgentToday = taskWithDetails("1", priority = TaskPriority.URGENT, dueDate = baseDate)
        val completedUrgent = taskWithDetails("2", priority = TaskPriority.URGENT, status = TaskStatus.COMPLETED)

        val snapCritical = NotyrAttentionEngine.compute(baseInput().copy(allTasks = listOf(urgentToday)))
        assertEquals(AttentionSeverity.CRITICAL, snapCritical.tabSignals[MainTab.TASKS]?.severity)
        assertFalse(snapCritical.tabSignals.containsKey(MainTab.HOME))

        val snapCompleted = NotyrAttentionEngine.compute(baseInput().copy(allTasks = listOf(completedUrgent)))
        assertNull(snapCompleted.tabSignals[MainTab.TASKS])

        val overdue1 = taskWithDetails("o1", dueDate = baseDate.minusDays(1))
        val overdue2 = taskWithDetails("o2", dueDate = baseDate.minusDays(2))
        val snapOneOverdue = NotyrAttentionEngine.compute(baseInput().copy(overdueTasks = listOf(overdue1)))
        assertNull(snapOneOverdue.tabSignals[MainTab.TASKS])

        val snapTwoOverdue = NotyrAttentionEngine.compute(baseInput().copy(overdueTasks = listOf(overdue1, overdue2)))
        assertEquals(AttentionSeverity.WARNING, snapTwoOverdue.tabSignals[MainTab.TASKS]?.severity)
    }

    @Test
    fun `agenda escalates conflicts and imminent appointments`() {
        val snapConflict = NotyrAttentionEngine.compute(
            baseInput().copy(todayAppointments = listOf(appointmentItem("c", 180, hasConflict = true)))
        )
        assertEquals(AttentionSeverity.CRITICAL, snapConflict.tabSignals[MainTab.AGENDA]?.severity)

        val snapSoon = NotyrAttentionEngine.compute(
            baseInput().copy(todayAppointments = listOf(appointmentItem("s", 60)))
        )
        assertEquals(AttentionSeverity.WARNING, snapSoon.tabSignals[MainTab.AGENDA]?.severity)

        val snapImminent = NotyrAttentionEngine.compute(
            baseInput().copy(todayAppointments = listOf(appointmentItem("i", 20)))
        )
        assertEquals(AttentionSeverity.CRITICAL, snapImminent.tabSignals[MainTab.AGENDA]?.severity)

        val snapFar = NotyrAttentionEngine.compute(
            baseInput().copy(todayAppointments = listOf(appointmentItem("f", 180)))
        )
        assertNull(snapFar.tabSignals[MainTab.AGENDA])
    }

    @Test
    fun `finance ignores PLANNED expenses and triggers on overdue PENDING and budget thresholds`() {
        val planned = transactionWithDetails("p", FinancialStatus.PLANNED)
        val snapPlanned = NotyrAttentionEngine.compute(
            baseInput().copy(
                dailyBriefing = DailyBriefingSnapshot(overdueBills = listOf(planned)),
                allTransactions = listOf(planned)
            )
        )
        assertNull(snapPlanned.tabSignals[MainTab.FINANCE])

        val pending = transactionWithDetails("r", FinancialStatus.PENDING)
        val snapPending = NotyrAttentionEngine.compute(
            baseInput().copy(dailyBriefing = DailyBriefingSnapshot(overdueBills = listOf(pending)))
        )
        assertEquals(AttentionSeverity.CRITICAL, snapPending.tabSignals[MainTab.FINANCE]?.severity)

        val category = CategoryEntity(id = "cat", name = "Alimentação", colorHex = "#00FF88", createdAt = baseNow, updatedAt = baseNow)
        val budget = BudgetEntity(id = "b", categoryId = "cat", yearMonth = "2026-05", limitCents = 10000L, createdAt = baseNow, updatedAt = baseNow)
        val snapNear = NotyrAttentionEngine.compute(
            baseInput().copy(currentMonthBudgets = listOf(BudgetProgress(budget, category, spentCents = 9000L)))
        )
        assertEquals(AttentionSeverity.WARNING, snapNear.tabSignals[MainTab.FINANCE]?.severity)

        val snapOver = NotyrAttentionEngine.compute(
            baseInput().copy(currentMonthBudgets = listOf(BudgetProgress(budget, category, spentCents = 11000L)))
        )
        assertEquals(AttentionSeverity.CRITICAL, snapOver.tabSignals[MainTab.FINANCE]?.severity)
    }

    @Test
    fun `events signal today pending and ignore cancelled events`() {
        val todayPending = eventWithDetails("e1", daysFromToday = 0, ticketStatus = TicketStatus.NOT_BOUGHT)
        val cancelledToday = eventWithDetails("e2", daysFromToday = 0, eventStatus = EventLifecycleStatus.CANCELLED, ticketStatus = TicketStatus.PENDING)
        val soonChecklist = eventWithDetails("e3", daysFromToday = 2, checklistDone = 1, checklistTotal = 3)

        assertEquals(
            AttentionSeverity.CRITICAL,
            NotyrAttentionEngine.compute(baseInput().copy(allEvents = listOf(todayPending))).tabSignals[MainTab.EVENTS]?.severity
        )
        assertNull(
            NotyrAttentionEngine.compute(baseInput().copy(allEvents = listOf(cancelledToday))).tabSignals[MainTab.EVENTS]
        )
        assertEquals(
            AttentionSeverity.WARNING,
            NotyrAttentionEngine.compute(baseInput().copy(allEvents = listOf(soonChecklist))).tabSignals[MainTab.EVENTS]?.severity
        )
    }

    @Test
    fun `routine respects morning window 6-10 and night review starting strictly at 19h`() {
        val pendingTask = taskWithDetails("rt")
        val morningInput = baseInput(time = LocalTime.of(8, 0)).copy(
            dailyBriefing = DailyBriefingSnapshot(todayTasks = listOf(pendingTask), isReviewedToday = false)
        )
        assertEquals(
            AttentionSeverity.WARNING,
            NotyrAttentionEngine.compute(morningInput).drawerSignals[DrawerAttentionKey.ROUTINE]?.severity
        )

        val eighteenInput = baseInput(time = LocalTime.of(18, 30)).copy(
            nightReview = NightReviewSnapshot(pendingTasksTodayOrOverdue = listOf(pendingTask), isReviewedTonight = false)
        )
        assertNull(NotyrAttentionEngine.compute(eighteenInput).drawerSignals[DrawerAttentionKey.ROUTINE])

        val nineteenInput = baseInput(time = LocalTime.of(19, 0)).copy(
            nightReview = NightReviewSnapshot(pendingTasksTodayOrOverdue = listOf(pendingTask), isReviewedTonight = false)
        )
        assertEquals(
            AttentionSeverity.WARNING,
            NotyrAttentionEngine.compute(nineteenInput).drawerSignals[DrawerAttentionKey.ROUTINE]?.severity
        )
    }

    @Test
    fun `workout starts reminding only at 17h and silences once completed`() {
        val pendingWorkoutState = NotyrWellnessState(
            workoutSplit = listOf(
                WorkoutDayPlan(dayOfWeek = baseDate.dayOfWeek.value, title = "Costas", isRestDay = false)
            )
        )
        assertNull(
            NotyrAttentionEngine.compute(baseInput(time = LocalTime.of(16, 59)).copy(wellnessState = pendingWorkoutState))
                .drawerSignals[DrawerAttentionKey.WORKOUT]
        )
        assertEquals(
            AttentionSeverity.WARNING,
            NotyrAttentionEngine.compute(baseInput(time = LocalTime.of(17, 0)).copy(wellnessState = pendingWorkoutState))
                .drawerSignals[DrawerAttentionKey.WORKOUT]?.severity
        )
        val completedState = pendingWorkoutState.copy(
            completedWorkouts = listOf(WorkoutCompletionEntry(dateIso = baseDate.toString(), dayTitle = "Costas"))
        )
        assertNull(
            NotyrAttentionEngine.compute(baseInput(time = LocalTime.of(19, 0)).copy(wellnessState = completedState))
                .drawerSignals[DrawerAttentionKey.WORKOUT]
        )
    }

    @Test
    fun `crm, goals, backup and moreButtonSignal follow exact priority ordering`() {
        val staleLead = NotyrCrmLead(
            id = "l1",
            name = "Carlos",
            status = "Proposta",
            nextStep = "Confirmar valor",
            updatedAt = baseNow - 8L * NotyrAttentionEngine.DAY_MILLIS
        )
        val goalSoon = PersonalGoalWithDetails(
            goal = PersonalGoalEntity(
                id = "g1",
                title = "Ler livro",
                targetDateAt = DateTimeUtils.localDateTimeToEpoch(baseDate.plusDays(4), LocalTime.of(12, 0)),
                status = GoalStatus.ACTIVE,
                createdAt = baseNow,
                updatedAt = baseNow
            ),
            progressPercent = 40
        )

        val snap = NotyrAttentionEngine.compute(
            baseInput().copy(
                crmLeads = listOf(staleLead),
                personalGoals = listOf(goalSoon),
                hasLocalDataForBackup = true,
                lastSuccessfulBackupEpochMs = baseNow - 15L * NotyrAttentionEngine.DAY_MILLIS
            )
        )

        assertEquals(AttentionSeverity.CRITICAL, snap.drawerSignals[DrawerAttentionKey.CRM]?.severity)
        assertEquals(AttentionSeverity.WARNING, snap.drawerSignals[DrawerAttentionKey.GOALS]?.severity)
        assertEquals(AttentionSeverity.MAINTENANCE, snap.drawerSignals[DrawerAttentionKey.BACKUP]?.severity)
        assertEquals(AttentionSeverity.CRITICAL, snap.moreButtonSignal?.severity)
        assertFalse(snap.tabSignals.containsKey(MainTab.HOME))

        val snoozedSnap = NotyrAttentionEngine.compute(
            baseInput().copy(
                hasLocalDataForBackup = true,
                lastSuccessfulBackupEpochMs = baseNow - 20L * NotyrAttentionEngine.DAY_MILLIS,
                backupSnoozedUntilEpochMs = baseNow + NotyrAttentionEngine.DAY_MILLIS
            )
        )
        assertNull(snoozedSnap.drawerSignals[DrawerAttentionKey.BACKUP])
    }
}
