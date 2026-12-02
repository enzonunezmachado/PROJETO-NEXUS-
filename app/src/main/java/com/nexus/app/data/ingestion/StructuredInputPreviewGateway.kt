package com.nexus.app.data.ingestion

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity

/**
 * In-memory overlay wrapper used exclusively for dry-run previews so chained references
 * within the same batch validate faithfully with zero writes to Room / audit_history.
 */
internal class PreviewOverlayGateway(
    private val delegate: StructuredInputGateway
) : StructuredInputGateway {
    private val recordedOps = linkedMapOf<String, StructuredProcessingState>()
    private val tasks = linkedMapOf<String, TaskEntity>()
    private val subtasks = linkedMapOf<String, SubtaskEntity>()
    private val appointments = linkedMapOf<String, AppointmentEntity>()
    private val events = linkedMapOf<String, EventEntity>()
    private val taskRecurrences = linkedMapOf<String, TaskRecurrenceEntity>()
    private val scheduleChecklistItems = linkedMapOf<String, ScheduleChecklistItemEntity>()
    private val projects = linkedMapOf<String, ProjectEntity>()
    private val personalGoals = linkedMapOf<String, PersonalGoalEntity>()
    private val transactions = linkedMapOf<String, TransactionEntity>()

    override suspend fun <T> inTransaction(block: suspend () -> T): T = block()

    override suspend fun findRecordedOperationState(operationId: String): StructuredProcessingState? =
        recordedOps[operationId] ?: delegate.findRecordedOperationState(operationId)

    override suspend fun recordOperationOutcome(
        operationId: String,
        state: StructuredProcessingState,
        detail: String,
        occurredAt: Long
    ) {
        if (state == StructuredProcessingState.APPLIED ||
            state == StructuredProcessingState.UPDATED ||
            state == StructuredProcessingState.CONFLICT_PRESERVED_LOCAL
        ) {
            recordedOps[operationId] = state
        }
    }

    override suspend fun categoryExists(id: String): Boolean = delegate.categoryExists(id)
    override suspend fun projectExists(id: String): Boolean = projects.containsKey(id) || delegate.projectExists(id)
    override suspend fun personalGoalExists(id: String): Boolean = personalGoals.containsKey(id) || delegate.personalGoalExists(id)
    override suspend fun eventExists(id: String): Boolean = events.containsKey(id) || delegate.eventExists(id)
    override suspend fun taskExists(id: String): Boolean = tasks.containsKey(id) || delegate.taskExists(id)
    override suspend fun subtaskExists(id: String): Boolean = subtasks.containsKey(id) || delegate.subtaskExists(id)
    override suspend fun appointmentExists(id: String): Boolean = appointments.containsKey(id) || delegate.appointmentExists(id)
    override suspend fun transactionExists(id: String): Boolean = transactions.containsKey(id) || delegate.transactionExists(id)
    override suspend fun taskRecurrenceExists(id: String): Boolean = taskRecurrences.containsKey(id) || delegate.taskRecurrenceExists(id)
    override suspend fun creditCardExists(id: String): Boolean = delegate.creditCardExists(id)
    override suspend fun installmentPurchaseExists(id: String): Boolean = delegate.installmentPurchaseExists(id)
    override suspend fun recurringRuleExists(id: String): Boolean = delegate.recurringRuleExists(id)

    override suspend fun getTaskById(id: String): TaskEntity? = tasks[id] ?: delegate.getTaskById(id)
    override suspend fun getSubtaskById(id: String): SubtaskEntity? = subtasks[id] ?: delegate.getSubtaskById(id)
    override suspend fun getSubtasksByTaskId(taskId: String): List<SubtaskEntity> {
        val base = delegate.getSubtasksByTaskId(taskId).associateBy { it.id }.toMutableMap()
        subtasks.values.filter { it.taskId == taskId }.forEach { base[it.id] = it }
        return base.values.sortedWith(compareBy<SubtaskEntity> { it.sortOrder }.thenBy { it.createdAt })
    }

    override suspend fun getAppointmentById(id: String): AppointmentEntity? =
        appointments[id] ?: delegate.getAppointmentById(id)

    override suspend fun getEventById(id: String): EventEntity? =
        events[id] ?: delegate.getEventById(id)

    override suspend fun getTaskRecurrenceById(id: String): TaskRecurrenceEntity? =
        taskRecurrences[id] ?: delegate.getTaskRecurrenceById(id)

    override suspend fun getScheduleChecklistItemsByAppointmentId(appointmentId: String): List<ScheduleChecklistItemEntity> {
        val base = delegate.getScheduleChecklistItemsByAppointmentId(appointmentId).associateBy { it.id }.toMutableMap()
        scheduleChecklistItems.values.filter { it.appointmentId == appointmentId }.forEach { base[it.id] = it }
        return base.values.sortedWith(compareBy<ScheduleChecklistItemEntity> { it.sortOrder }.thenBy { it.createdAt })
    }

    override suspend fun getScheduleChecklistItemsByEventId(eventId: String): List<ScheduleChecklistItemEntity> {
        val base = delegate.getScheduleChecklistItemsByEventId(eventId).associateBy { it.id }.toMutableMap()
        scheduleChecklistItems.values.filter { it.eventId == eventId }.forEach { base[it.id] = it }
        return base.values.sortedWith(compareBy<ScheduleChecklistItemEntity> { it.sortOrder }.thenBy { it.createdAt })
    }

    override suspend fun getProjectById(id: String): ProjectEntity? =
        projects[id] ?: delegate.getProjectById(id)

    override suspend fun getPersonalGoalById(id: String): PersonalGoalEntity? =
        personalGoals[id] ?: delegate.getPersonalGoalById(id)

    override suspend fun getTransactionById(id: String): TransactionEntity? =
        transactions[id] ?: delegate.getTransactionById(id)

    override suspend fun getTaskByRecurrenceAndDate(recurrenceId: String, occurrenceDateIso: String): TaskEntity? =
        tasks.values.firstOrNull { it.recurrenceId == recurrenceId && it.occurrenceDateIso == occurrenceDateIso }
            ?: delegate.getTaskByRecurrenceAndDate(recurrenceId, occurrenceDateIso)

    override suspend fun getStatementById(id: String): CreditCardStatementEntity? = delegate.getStatementById(id)
    override suspend fun getAllStatementsOnce(): List<CreditCardStatementEntity> = delegate.getAllStatementsOnce()

    override suspend fun getTransactionByRecurringOccurrence(ruleId: String, occurrenceIndex: Int): TransactionEntity? =
        transactions.values.firstOrNull { it.recurringRuleId == ruleId && it.occurrenceIndex == occurrenceIndex }
            ?: delegate.getTransactionByRecurringOccurrence(ruleId, occurrenceIndex)

    override suspend fun getTransactionsByInstallmentPurchase(purchaseId: String): List<TransactionEntity> {
        val base = delegate.getTransactionsByInstallmentPurchase(purchaseId).associateBy { it.id }.toMutableMap()
        transactions.values.filter { it.installmentPurchaseId == purchaseId }.forEach { base[it.id] = it }
        return base.values.sortedBy { it.installmentNumber ?: Int.MAX_VALUE }
    }

    override suspend fun insertTask(entity: TaskEntity) { tasks[entity.id] = entity }
    override suspend fun insertSubtask(entity: SubtaskEntity) { subtasks[entity.id] = entity }
    override suspend fun insertSubtasks(entities: List<SubtaskEntity>) {
        entities.forEach { subtasks[it.id] = it }
    }
    override suspend fun insertAppointment(entity: AppointmentEntity) { appointments[entity.id] = entity }
    override suspend fun insertEvent(entity: EventEntity) { events[entity.id] = entity }
    override suspend fun insertTaskRecurrence(entity: TaskRecurrenceEntity) { taskRecurrences[entity.id] = entity }
    override suspend fun insertScheduleChecklistItems(entities: List<ScheduleChecklistItemEntity>) {
        entities.forEach { scheduleChecklistItems[it.id] = it }
    }
    override suspend fun insertProject(entity: ProjectEntity) { projects[entity.id] = entity }
    override suspend fun insertPersonalGoal(entity: PersonalGoalEntity) { personalGoals[entity.id] = entity }
    override suspend fun insertTransaction(entity: TransactionEntity) { transactions[entity.id] = entity }
}
