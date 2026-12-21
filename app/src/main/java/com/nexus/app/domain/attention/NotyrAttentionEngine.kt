package com.nexus.app.domain.attention

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.wellness.NotyrWellnessDomain
import com.nexus.app.data.wellness.NotyrWellnessState
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.BudgetProgress
import com.nexus.app.domain.model.DailyBriefingSnapshot
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.NightReviewSnapshot
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.ui.navigation.MainTab
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

enum class AttentionSeverity(val rank: Int) {
    NONE(0),
    MAINTENANCE(1),
    WARNING(2),
    CRITICAL(3)
}

data class AttentionSignal(
    val severity: AttentionSeverity,
    val reason: String,
    val badgeCount: Int = 0
) {
    val isActive: Boolean get() = severity != AttentionSeverity.NONE
}

enum class DrawerAttentionKey {
    ROUTINE,
    CRM,
    WORKOUT,
    GOALS,
    BACKUP
}

data class HomeAttentionSignals(
    val briefing: AttentionSeverity = AttentionSeverity.NONE,
    val tasks: AttentionSeverity = AttentionSeverity.NONE,
    val agenda: AttentionSeverity = AttentionSeverity.NONE,
    val finance: AttentionSeverity = AttentionSeverity.NONE,
    val events: AttentionSeverity = AttentionSeverity.NONE,
    val goals: AttentionSeverity = AttentionSeverity.NONE,
    val workout: AttentionSeverity = AttentionSeverity.NONE,
    val crm: AttentionSeverity = AttentionSeverity.NONE
)

data class NotyrAttentionSnapshot(
    val tabSignals: Map<MainTab, AttentionSignal> = emptyMap(),
    val drawerSignals: Map<DrawerAttentionKey, AttentionSignal> = emptyMap(),
    val moreButtonSignal: AttentionSignal? = null,
    val homeSignals: HomeAttentionSignals = HomeAttentionSignals()
)

data class NotyrAttentionInput(
    val nowEpochMillis: Long,
    val today: LocalDate,
    val localTime: LocalTime,
    val allTasks: List<TaskWithDetails> = emptyList(),
    val overdueTasks: List<TaskWithDetails> = emptyList(),
    val allProjects: List<ProjectWithProgress> = emptyList(),
    val todayAppointments: List<AgendaItem.AppointmentItem> = emptyList(),
    val allEvents: List<EventWithDetails> = emptyList(),
    val allTransactions: List<TransactionWithDetails> = emptyList(),
    val currentMonthBudgets: List<BudgetProgress> = emptyList(),
    val personalGoals: List<PersonalGoalWithDetails> = emptyList(),
    val dailyBriefing: DailyBriefingSnapshot = DailyBriefingSnapshot(),
    val nightReview: NightReviewSnapshot = NightReviewSnapshot(),
    val crmLeads: List<NotyrCrmLead> = emptyList(),
    val wellnessState: NotyrWellnessState = NotyrWellnessState(),
    val hasLocalDataForBackup: Boolean = false,
    val lastSuccessfulBackupEpochMs: Long? = null,
    val backupSnoozedUntilEpochMs: Long? = null
)

/**
 * Motor puro e determinístico de Atenção Analítica do NOTYR.
 * - "Estático = em paz · Movimento (+ cor) = olhe aqui"
 * - Regras calibradas para evitar ruído e nunca disparar alerta em lançamentos PLANNED.
 */
object NotyrAttentionEngine {
    const val DAY_MILLIS: Long = 86_400_000L
    const val MINUTE_MILLIS: Long = 60_000L
    const val HOUR_MILLIS: Long = 3_600_000L
    const val BACKUP_STALE_DAYS: Long = 14L
    const val WORKOUT_REMINDER_HOUR: Int = 17
    const val MORNING_BRIEFING_START_HOUR: Int = 6
    const val MORNING_BRIEFING_END_HOUR: Int = 10
    const val NIGHT_REVIEW_START_HOUR: Int = 19
    const val NIGHT_REVIEW_END_HOUR: Int = 23

    fun compute(input: NotyrAttentionInput): NotyrAttentionSnapshot {
        val tasksSignal = computeTasksSignal(input)
        val agendaSignal = computeAgendaSignal(input)
        val financeSignal = computeFinanceSignal(input)
        val eventsSignal = computeEventsSignal(input)

        val routineSignal = computeRoutineSignal(input)
        val crmSignal = computeCrmSignal(input)
        val workoutSignal = computeWorkoutSignal(input)
        val goalsSignal = computeGoalsSignal(input)
        val backupSignal = computeBackupSignal(input)

        val tabSignals = buildMap {
            // Início permanece sempre neutro e imóvel (âncora visual).
            if (tasksSignal != null) put(MainTab.TASKS, tasksSignal)
            if (agendaSignal != null) put(MainTab.AGENDA, agendaSignal)
            if (financeSignal != null) put(MainTab.FINANCE, financeSignal)
            if (eventsSignal != null) put(MainTab.EVENTS, eventsSignal)
        }

        val drawerSignals = buildMap {
            if (routineSignal != null) put(DrawerAttentionKey.ROUTINE, routineSignal)
            if (crmSignal != null) put(DrawerAttentionKey.CRM, crmSignal)
            if (workoutSignal != null) put(DrawerAttentionKey.WORKOUT, workoutSignal)
            if (goalsSignal != null) put(DrawerAttentionKey.GOALS, goalsSignal)
            if (backupSignal != null) put(DrawerAttentionKey.BACKUP, backupSignal)
        }

        val moreButtonSignal = drawerSignals.values
            .filter { it.isActive }
            .maxByOrNull { it.severity.rank }

        return NotyrAttentionSnapshot(
            tabSignals = tabSignals,
            drawerSignals = drawerSignals,
            moreButtonSignal = moreButtonSignal,
            homeSignals = HomeAttentionSignals(
                briefing = routineSignal?.severity ?: AttentionSeverity.NONE,
                tasks = tasksSignal?.severity ?: AttentionSeverity.NONE,
                agenda = agendaSignal?.severity ?: AttentionSeverity.NONE,
                finance = financeSignal?.severity ?: AttentionSeverity.NONE,
                events = eventsSignal?.severity ?: AttentionSeverity.NONE,
                goals = goalsSignal?.severity ?: AttentionSeverity.NONE,
                workout = workoutSignal?.severity ?: AttentionSeverity.NONE,
                crm = crmSignal?.severity ?: AttentionSeverity.NONE
            )
        )
    }

    private fun computeTasksSignal(input: NotyrAttentionInput): AttentionSignal? {
        val criticalTasks = input.allTasks.filter { tw ->
            val t = tw.task
            if (t.status.isTerminal) return@filter false
            val highOrUrgent = t.priority == TaskPriority.URGENT || t.priority == TaskPriority.HIGH
            if (!highOrUrgent) return@filter false
            val due = t.dueAt ?: return@filter false
            val dueDate = DateTimeUtils.toLocalDate(due)
            !dueDate.isAfter(input.today)
        }
        if (criticalTasks.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.CRITICAL,
                reason = "${criticalTasks.size} tarefa(s) prioritária(s) vencendo ou atrasada(s)",
                badgeCount = criticalTasks.size
            )
        }

        val overdueCount = input.overdueTasks.size
        if (overdueCount >= 2) {
            return AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "$overdueCount tarefa(s) pendente(s) de dias anteriores",
                badgeCount = overdueCount
            )
        }

        val urgentProjects = input.allProjects.filter { pw ->
            val p = pw.project
            val deadline = p.deadlineAt ?: return@filter false
            if (p.status != ProjectStatus.ACTIVE) return@filter false
            val diff = deadline - input.nowEpochMillis
            diff <= 48L * HOUR_MILLIS && pw.progressPercent < 80
        }
        if (urgentProjects.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "${urgentProjects.size} projeto(s) perto do prazo",
                badgeCount = urgentProjects.size
            )
        }
        return null
    }

    private fun computeAgendaSignal(input: NotyrAttentionInput): AttentionSignal? {
        val conflicts = input.todayAppointments.count { it.hasConflict }
        if (conflicts > 0) {
            return AttentionSignal(
                severity = AttentionSeverity.CRITICAL,
                reason = "$conflicts conflito(s) de horário hoje",
                badgeCount = conflicts
            )
        }

        val upcomingDeltasMinutes = input.todayAppointments.mapNotNull { item ->
            val start = item.appointment.startAt
            val deltaMillis = start - input.nowEpochMillis
            if (deltaMillis in 0L..(90L * MINUTE_MILLIS)) {
                deltaMillis / MINUTE_MILLIS
            } else {
                null
            }
        }
        val minDelta = upcomingDeltasMinutes.minOrNull() ?: return null
        return if (minDelta <= 30L) {
            AttentionSignal(
                severity = AttentionSeverity.CRITICAL,
                reason = "Compromisso em ${minDelta.coerceAtLeast(1)} min",
                badgeCount = 1
            )
        } else {
            AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "Compromisso em $minDelta min",
                badgeCount = 1
            )
        }
    }

    private fun computeFinanceSignal(input: NotyrAttentionInput): AttentionSignal? {
        fun isActionableExpense(tx: TransactionWithDetails): Boolean {
            val status = tx.transaction.status
            return tx.transaction.type == TransactionType.EXPENSE &&
                status != FinancialStatus.PLANNED &&
                status != FinancialStatus.CANCELLED &&
                status != FinancialStatus.SETTLED
        }

        val overdueBillsCount = input.dailyBriefing.overdueBills.count(::isActionableExpense)
        val billsDueTodayCount = input.dailyBriefing.billsDueToday.count(::isActionableExpense)
        val statementsDueCount = input.dailyBriefing.statementsDueTodayOrOverdue.size
        val overBudgetsCount = input.currentMonthBudgets.count { it.usedPercent > 100 }

        val criticalTotal = overdueBillsCount + billsDueTodayCount + statementsDueCount + overBudgetsCount
        if (criticalTotal > 0) {
            val reason = when {
                overdueBillsCount > 0 -> "$overdueBillsCount conta(s) vencida(s)"
                statementsDueCount > 0 -> "$statementsDueCount fatura(s) vencendo/vencida(s)"
                billsDueTodayCount > 0 -> "$billsDueTodayCount conta(s) vencendo hoje"
                else -> "$overBudgetsCount orçamento(s) estourado(s)"
            }
            return AttentionSignal(
                severity = AttentionSeverity.CRITICAL,
                reason = reason,
                badgeCount = criticalTotal
            )
        }

        val dueSoonCount = input.allTransactions.count { tx ->
            if (!isActionableExpense(tx)) return@count false
            val due = tx.transaction.dueAt ?: return@count false
            val daysAhead = ChronoUnit.DAYS.between(input.today, DateTimeUtils.toLocalDate(due))
            daysAhead in 1L..3L
        }
        val nearBudgetsCount = input.currentMonthBudgets.count { it.usedPercent in 85..100 }
        val warningTotal = dueSoonCount + nearBudgetsCount
        if (warningTotal > 0) {
            val reason = if (dueSoonCount > 0) {
                "$dueSoonCount conta(s) nos próximos 3 dias"
            } else {
                "$nearBudgetsCount orçamento(s) acima de 85%"
            }
            return AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = reason,
                badgeCount = warningTotal
            )
        }

        return null
    }

    private fun computeEventsSignal(input: NotyrAttentionInput): AttentionSignal? {
        fun hasEventPending(ew: EventWithDetails): Boolean {
            val ticketPending = ew.event.ticketStatus in setOf(
                TicketStatus.NOT_BOUGHT,
                TicketStatus.PENDING,
                TicketStatus.PARTIALLY_PAID
            )
            val checklistPending = ew.checklistTotalCount > 0 && ew.checklistDoneCount < ew.checklistTotalCount
            return ticketPending || checklistPending
        }

        val activeEvents = input.allEvents.filter { it.event.eventStatus != EventLifecycleStatus.CANCELLED }
        val todayPending = activeEvents.filter { ew ->
            val startDate = DateTimeUtils.toLocalDate(ew.event.startAt)
            val withinDay = startDate == input.today ||
                (ew.event.startAt - input.nowEpochMillis) in 0L..(24L * HOUR_MILLIS)
            withinDay && hasEventPending(ew)
        }
        if (todayPending.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.CRITICAL,
                reason = "${todayPending.size} evento(s) hoje com pendência",
                badgeCount = todayPending.size
            )
        }

        val soonPending = activeEvents.filter { ew ->
            val days = ChronoUnit.DAYS.between(input.today, DateTimeUtils.toLocalDate(ew.event.startAt))
            days in 1L..3L && hasEventPending(ew)
        }
        if (soonPending.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "${soonPending.size} evento(s) em até 3 dias com pendência",
                badgeCount = soonPending.size
            )
        }
        return null
    }

    private fun computeRoutineSignal(input: NotyrAttentionInput): AttentionSignal? {
        val hour = input.localTime.hour
        if (hour in MORNING_BRIEFING_START_HOUR..MORNING_BRIEFING_END_HOUR) {
            val hasMorningContent = input.dailyBriefing.todayAppointments.isNotEmpty() ||
                input.dailyBriefing.todayTasks.isNotEmpty() ||
                input.dailyBriefing.overdueTasks.isNotEmpty()
            if (!input.dailyBriefing.isReviewedToday && hasMorningContent) {
                return AttentionSignal(
                    severity = AttentionSeverity.WARNING,
                    reason = "Briefing da manhã pronto",
                    badgeCount = 1
                )
            }
        }
        if (hour in NIGHT_REVIEW_START_HOUR..NIGHT_REVIEW_END_HOUR) {
            val hasPendingClose = input.nightReview.pendingTasksTodayOrOverdue.isNotEmpty() ||
                input.nightReview.pendingBillsTodayOrOverdue.isNotEmpty()
            if (!input.nightReview.isReviewedTonight && hasPendingClose) {
                return AttentionSignal(
                    severity = AttentionSeverity.WARNING,
                    reason = "Fechamento da noite pendente",
                    badgeCount = 1
                )
            }
        }
        return null
    }

    private fun computeCrmSignal(input: NotyrAttentionInput): AttentionSignal? {
        val activeLeads = input.crmLeads.filter { lead ->
            !lead.status.equals("Fechado", ignoreCase = true) &&
                !lead.status.equals("Perdido", ignoreCase = true)
        }
        if (activeLeads.isEmpty()) return null

        val criticalStale = activeLeads.filter { lead ->
            lead.nextStep.isNotBlank() && (input.nowEpochMillis - lead.updatedAt) > 7L * DAY_MILLIS
        }
        if (criticalStale.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.CRITICAL,
                reason = "${criticalStale.size} lead(s) parado(s) há mais de 7d",
                badgeCount = criticalStale.size
            )
        }

        val coolingLeads = activeLeads.filter { lead ->
            val hotStage = lead.status.equals("Proposta", ignoreCase = true) ||
                lead.status.equals("Em contato", ignoreCase = true)
            hotStage && (input.nowEpochMillis - lead.updatedAt) > 3L * DAY_MILLIS
        }
        if (coolingLeads.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "${coolingLeads.size} lead(s) sem retorno há 3d+",
                badgeCount = coolingLeads.size
            )
        }
        return null
    }

    private fun computeWorkoutSignal(input: NotyrAttentionInput): AttentionSignal? {
        if (input.localTime.hour < WORKOUT_REMINDER_HOUR) return null
        val todayView = NotyrWellnessDomain.resolveTodayWorkoutView(input.wellnessState, input.today)
        val pendingToday = !todayView.scheduledPlan.isRestDay &&
            !todayView.isScheduledCompletedToday &&
            !todayView.isScheduledPostponedToday
        val pendingCarried = todayView.pendingCarriedOver.size
        return when {
            pendingToday && pendingCarried > 0 -> AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "Treino de hoje + $pendingCarried adiado(s)",
                badgeCount = 1 + pendingCarried
            )
            pendingToday -> AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "Treino de hoje pendente",
                badgeCount = 1
            )
            pendingCarried > 0 -> AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "$pendingCarried treino(s) adiado(s) pendente(s)",
                badgeCount = pendingCarried
            )
            else -> null
        }
    }

    private fun computeGoalsSignal(input: NotyrAttentionInput): AttentionSignal? {
        val soonGoals = input.personalGoals.filter { gw ->
            val target = gw.goal.targetDateAt ?: return@filter false
            if (gw.goal.status != GoalStatus.ACTIVE || gw.progressPercent >= 100) return@filter false
            val days = ChronoUnit.DAYS.between(input.today, DateTimeUtils.toLocalDate(target))
            days <= 7L
        }
        if (soonGoals.isNotEmpty()) {
            return AttentionSignal(
                severity = AttentionSeverity.WARNING,
                reason = "${soonGoals.size} objetivo(s) perto do prazo",
                badgeCount = soonGoals.size
            )
        }
        return null
    }

    private fun computeBackupSignal(input: NotyrAttentionInput): AttentionSignal? {
        val snoozed = input.backupSnoozedUntilEpochMs != null &&
            input.nowEpochMillis < input.backupSnoozedUntilEpochMs
        if (snoozed) return null

        val lastBackup = input.lastSuccessfulBackupEpochMs
        if (lastBackup == null) {
            return if (input.hasLocalDataForBackup) {
                AttentionSignal(
                    severity = AttentionSeverity.MAINTENANCE,
                    reason = "Nenhum backup salvo ainda",
                    badgeCount = 1
                )
            } else {
                null
            }
        }
        val daysSince = ((input.nowEpochMillis - lastBackup).coerceAtLeast(0L)) / DAY_MILLIS
        return if (daysSince >= BACKUP_STALE_DAYS) {
            AttentionSignal(
                severity = AttentionSeverity.MAINTENANCE,
                reason = "Último backup há ${daysSince}d",
                badgeCount = 1
            )
        } else {
            null
        }
    }
}
