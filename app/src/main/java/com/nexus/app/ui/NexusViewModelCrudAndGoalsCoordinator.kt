package com.nexus.app.ui

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.DashboardBlockConfig
import com.nexus.app.domain.model.DashboardBlockType
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.NexusDateFormat
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

internal class NexusViewModelCrudAndGoalsCoordinator(
    private val repository: NexusRepository,
    private val financeFilter: StateFlow<FinanceFilterState>,
    private val personalizationSettings: StateFlow<PersonalizationSettingsEntity>,
    private val scope: CoroutineScope,
    private val emitMessage: (String) -> Unit
) {
    // --- Tarefas e Projetos ---

    fun saveTask(
        id: String? = null,
        title: String,
        description: String = "",
        projectId: String? = null,
        categoryId: String? = null,
        eventId: String? = null,
        goalId: String? = null,
        priority: TaskPriority = TaskPriority.NORMAL,
        status: TaskStatus = TaskStatus.NOT_STARTED,
        dueAt: Long? = null,
        hasDueTime: Boolean = false,
        notes: String = "",
        subtaskDrafts: List<Triple<String?, String, Boolean>>? = null,
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        onSaved: (String) -> Unit = {}
    ) {
        scope.launch {
            repository.saveTask(
                id = id,
                title = title,
                description = description,
                projectId = projectId,
                categoryId = categoryId,
                eventId = eventId,
                goalId = goalId,
                priority = priority,
                status = status,
                dueAt = dueAt,
                hasDueTime = hasDueTime,
                notes = notes,
                subtaskDrafts = subtaskDrafts,
                reminderMinutesBefore = reminderMinutesBefore,
                recurrenceDraft = recurrenceDraft,
                recurringEditScope = recurringEditScope
            ).onSuccess { savedId ->
                emitMessage(if (id == null) "Tarefa criada" else "Tarefa atualizada")
                onSaved(savedId)
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar tarefa") }
        }
    }

    fun openOrMaterializeRecurringOccurrence(recurrenceId: String, occurrenceDateIso: String, onReady: (String) -> Unit) {
        scope.launch {
            repository.openOrMaterializeRecurringOccurrence(recurrenceId, occurrenceDateIso)
                .onSuccess { taskId -> onReady(taskId) }
                .onFailure { emitMessage(it.message ?: "Erro ao abrir ocorrência recorrente") }
        }
    }

    fun toggleTaskCompletion(taskId: String) {
        scope.launch {
            repository.toggleTaskCompletion(taskId)
                .onSuccess { nextStatus ->
                    emitMessage(if (nextStatus == TaskStatus.COMPLETED) "Tarefa concluída" else "Tarefa reaberta")
                }
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar tarefa") }
        }
    }

    fun updateTaskStatus(taskId: String, status: TaskStatus) {
        scope.launch {
            repository.updateTaskStatus(taskId, status)
                .onSuccess { emitMessage("Status alterado para ${status.label}") }
                .onFailure { emitMessage(it.message ?: "Erro ao alterar status") }
        }
    }

    fun deleteTask(
        taskId: String,
        scopeEdit: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        onDeleted: () -> Unit = {}
    ) {
        scope.launch {
            repository.deleteTask(taskId, scopeEdit)
                .onSuccess {
                    emitMessage(
                        if (scopeEdit == RecurringEditScope.ENTIRE_SERIES) "Série recorrente excluída" else "Tarefa excluída"
                    )
                    onDeleted()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir tarefa") }
        }
    }

    fun toggleSubtask(subtask: SubtaskEntity) {
        scope.launch {
            repository.toggleSubtask(subtask)
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar subtarefa") }
        }
    }

    fun saveProject(
        id: String? = null,
        name: String,
        description: String = "",
        deadlineAt: Long? = null,
        status: ProjectStatus = ProjectStatus.ACTIVE,
        priority: TaskPriority = TaskPriority.NORMAL,
        goalId: String? = null,
        onSaved: (String) -> Unit = {}
    ) {
        scope.launch {
            repository.saveProject(id, name, description, deadlineAt, status, priority, goalId)
                .onSuccess { savedId ->
                    emitMessage(if (id == null) "Projeto criado" else "Projeto atualizado")
                    onSaved(savedId)
                }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar projeto") }
        }
    }

    fun deleteProject(projectId: String, onDeleted: () -> Unit = {}) {
        scope.launch {
            repository.deleteProjectAndUnlinkTasks(projectId)
                .onSuccess {
                    emitMessage("Projeto excluído e tarefas desvinculadas")
                    onDeleted()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir projeto") }
        }
    }

    // --- Checklists e Compromissos ---

    fun addScheduleChecklistItem(appointmentId: String? = null, eventId: String? = null, title: String) {
        scope.launch {
            repository.addScheduleChecklistItem(appointmentId, eventId, title)
                .onFailure { emitMessage(it.message ?: "Erro ao adicionar item ao checklist") }
        }
    }

    fun toggleScheduleChecklistItem(item: ScheduleChecklistItemEntity) {
        scope.launch {
            repository.toggleScheduleChecklistItem(item)
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar checklist") }
        }
    }

    fun updateScheduleChecklistItemTitle(itemId: String, title: String) {
        scope.launch {
            repository.updateScheduleChecklistItemTitle(itemId, title)
                .onFailure { emitMessage(it.message ?: "Erro ao renomear item do checklist") }
        }
    }

    fun deleteScheduleChecklistItem(itemId: String) {
        scope.launch {
            repository.deleteScheduleChecklistItem(itemId)
                .onFailure { emitMessage(it.message ?: "Erro ao remover item do checklist") }
        }
    }

    fun moveScheduleChecklistItem(itemId: String, directionDelta: Int) {
        scope.launch {
            repository.moveScheduleChecklistItem(itemId, directionDelta)
                .onFailure { emitMessage(it.message ?: "Erro ao reordenar checklist") }
        }
    }

    fun openOrMaterializeRecurringAppointmentOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String,
        onReady: (String) -> Unit
    ) {
        scope.launch {
            repository.openOrMaterializeRecurringAppointmentOccurrence(recurrenceId, occurrenceDateIso)
                .onSuccess { apptId -> onReady(apptId) }
                .onFailure { emitMessage(it.message ?: "Erro ao abrir compromisso recorrente") }
        }
    }

    fun saveAppointment(
        id: String? = null,
        title: String,
        description: String = "",
        categoryId: String? = null,
        eventId: String? = null,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean = false,
        location: String = "",
        link: String = "",
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null,
        onSaved: (String) -> Unit = {}
    ) {
        scope.launch {
            repository.saveAppointment(
                id = id,
                title = title,
                description = description,
                categoryId = categoryId,
                eventId = eventId,
                startAt = startAt,
                endAt = endAt,
                isAllDay = isAllDay,
                location = location,
                link = link,
                reminderMinutesBefore = reminderMinutesBefore,
                recurrenceDraft = recurrenceDraft,
                recurringEditScope = recurringEditScope,
                checklistDrafts = checklistDrafts
            ).onSuccess { savedId ->
                emitMessage(if (id == null) "Compromisso salvo" else "Compromisso atualizado")
                onSaved(savedId)
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar compromisso") }
        }
    }

    fun deleteAppointment(
        appointmentId: String,
        scopeEdit: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        onDeleted: () -> Unit = {}
    ) {
        scope.launch {
            repository.deleteAppointment(appointmentId, scopeEdit)
                .onSuccess {
                    emitMessage(
                        if (scopeEdit == RecurringEditScope.ENTIRE_SERIES) "Série recorrente excluída" else "Compromisso excluído"
                    )
                    onDeleted()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir compromisso") }
        }
    }

    // --- Eventos ---

    fun openOrMaterializeRecurringEventOccurrence(
        recurrenceId: String,
        occurrenceDateIso: String,
        onReady: (String) -> Unit
    ) {
        scope.launch {
            repository.openOrMaterializeRecurringEventOccurrence(recurrenceId, occurrenceDateIso)
                .onSuccess { eventId -> onReady(eventId) }
                .onFailure { emitMessage(it.message ?: "Erro ao abrir evento recorrente") }
        }
    }

    fun saveEvent(
        id: String? = null,
        name: String,
        description: String = "",
        categoryId: String? = null,
        startAt: Long,
        endAt: Long,
        isAllDay: Boolean = false,
        officialLink: String = "",
        ticketLink: String = "",
        locationName: String = "",
        address: String = "",
        city: String = "",
        state: String = "",
        notes: String = "",
        eventStatus: EventLifecycleStatus = EventLifecycleStatus.PLANNED,
        ticketStatus: TicketStatus = TicketStatus.FREE,
        ticketPriceCents: Long = 0L,
        ticketQuantity: Int = 1,
        ticketFeesCents: Long = 0L,
        ticketPurchaseDate: Long? = null,
        ticketDueDate: Long? = null,
        paymentMethod: PaymentMethod = PaymentMethod.PIX,
        creditCardId: String? = null,
        installmentsCount: Int = 1,
        reminderMinutesBefore: Int? = null,
        recurrenceDraft: TaskRecurrenceDraft? = null,
        recurringEditScope: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        checklistDrafts: List<Triple<String?, String, Boolean>>? = null,
        onSaved: (String) -> Unit = {}
    ) {
        scope.launch {
            repository.saveEvent(
                id = id,
                name = name,
                description = description,
                categoryId = categoryId,
                startAt = startAt,
                endAt = endAt,
                isAllDay = isAllDay,
                officialLink = officialLink,
                ticketLink = ticketLink,
                locationName = locationName,
                address = address,
                city = city,
                state = state,
                notes = notes,
                eventStatus = eventStatus,
                ticketStatus = ticketStatus,
                ticketPriceCents = ticketPriceCents,
                ticketQuantity = ticketQuantity,
                ticketFeesCents = ticketFeesCents,
                ticketPurchaseDate = ticketPurchaseDate,
                ticketDueDate = ticketDueDate,
                paymentMethod = paymentMethod,
                creditCardId = creditCardId,
                installmentsCount = installmentsCount,
                reminderMinutesBefore = reminderMinutesBefore,
                recurrenceDraft = recurrenceDraft,
                recurringEditScope = recurringEditScope,
                checklistDrafts = checklistDrafts
            ).onSuccess { savedId ->
                emitMessage(if (id == null) "Evento salvo" else "Evento atualizado")
                onSaved(savedId)
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar evento") }
        }
    }

    fun updateEventCover(eventId: String, coverUri: String?, coverTintMonochrome: Boolean = true) {
        scope.launch {
            repository.updateEventCover(eventId, coverUri, coverTintMonochrome)
                .onSuccess { emitMessage(if (coverUri.isNullOrBlank()) "Capa removida" else "Capa atualizada") }
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar capa") }
        }
    }

    fun deleteEvent(
        eventId: String,
        scopeEdit: RecurringEditScope = RecurringEditScope.THIS_OCCURRENCE_ONLY,
        onDeleted: () -> Unit = {}
    ) {
        scope.launch {
            repository.deleteEvent(eventId, scopeEdit)
                .onSuccess {
                    emitMessage(
                        if (scopeEdit == RecurringEditScope.ENTIRE_SERIES) "Série recorrente excluída" else "Evento excluído"
                    )
                    onDeleted()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir evento") }
        }
    }

    // --- Financeiro ---

    fun updateDeclaredBalance(balanceCents: Long) {
        scope.launch {
            repository.updateDeclaredBalance(balanceCents)
                .onSuccess { emitMessage("Saldo atualizado") }
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar saldo") }
        }
    }

    fun saveTransaction(
        id: String? = null,
        type: TransactionType,
        description: String,
        amountCents: Long,
        categoryId: String? = null,
        status: FinancialStatus = FinancialStatus.PENDING,
        paymentMethod: PaymentMethod = PaymentMethod.PIX,
        occurredAt: Long = DateTimeUtils.nowEpochMillis(),
        dueAt: Long? = null,
        settledAt: Long? = null,
        projectId: String? = null,
        eventId: String? = null,
        taskId: String? = null,
        eventCostType: EventCostType? = null,
        creditCardId: String? = null,
        notes: String = "",
        reminderMinutesBefore: Int? = null,
        onSaved: (String) -> Unit = {}
    ) {
        scope.launch {
            repository.saveTransaction(
                id = id,
                type = type,
                description = description,
                amountCents = amountCents,
                categoryId = categoryId,
                status = status,
                paymentMethod = paymentMethod,
                occurredAt = occurredAt,
                dueAt = dueAt,
                settledAt = settledAt,
                projectId = projectId,
                eventId = eventId,
                taskId = taskId,
                eventCostType = eventCostType,
                creditCardId = creditCardId,
                notes = notes,
                reminderMinutesBefore = reminderMinutesBefore
            ).onSuccess { savedId ->
                emitMessage(if (id == null) "${type.label} registrada" else "${type.label} atualizada")
                onSaved(savedId)
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar lançamento") }
        }
    }

    fun settleTransaction(transactionId: String) {
        scope.launch {
            repository.settleTransaction(transactionId)
                .onSuccess { emitMessage("Situação financeira atualizada") }
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar lançamento") }
        }
    }

    fun deleteTransaction(transactionId: String, onDeleted: () -> Unit = {}) {
        scope.launch {
            repository.deleteTransaction(transactionId)
                .onSuccess {
                    emitMessage("Lançamento excluído")
                    onDeleted()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir lançamento") }
        }
    }

    fun saveCreditCard(
        id: String? = null,
        name: String,
        institution: String = "",
        totalLimitCents: Long,
        availableLimitCents: Long,
        closingDay: Int,
        dueDay: Int,
        colorHex: String = "#9A9A9A",
        notes: String = "",
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.saveCreditCard(
                id, name, institution, totalLimitCents, availableLimitCents, closingDay, dueDay, colorHex, notes
            ).onSuccess {
                emitMessage(if (id == null) "Cartão adicionado" else "Cartão atualizado")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar cartão") }
        }
    }

    fun deleteCreditCard(cardId: String) {
        scope.launch {
            repository.deleteCreditCard(cardId)
                .onSuccess { emitMessage("Cartão removido") }
                .onFailure { emitMessage(it.message ?: "Erro ao remover cartão") }
        }
    }

    fun payCreditCardStatement(statementId: String) {
        scope.launch {
            repository.payCreditCardStatement(statementId)
                .onSuccess { emitMessage("Fatura quitada sem duplicar compras") }
                .onFailure { emitMessage(it.message ?: "Erro ao pagar fatura") }
        }
    }

    fun closeCreditCardStatement(statementId: String) {
        scope.launch {
            repository.closeCreditCardStatement(statementId)
                .onSuccess { emitMessage("Fatura fechada") }
                .onFailure { emitMessage(it.message ?: "Erro ao fechar fatura") }
        }
    }

    fun createInstallmentPurchase(
        description: String,
        totalAmountCents: Long,
        installmentsCount: Int,
        firstDueDate: LocalDate,
        creditCardId: String?,
        categoryId: String?,
        projectId: String? = null,
        eventId: String? = null,
        notes: String = "",
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.createInstallmentPurchase(
                description, totalAmountCents, installmentsCount, firstDueDate,
                creditCardId, categoryId, projectId, eventId, notes
            ).onSuccess {
                emitMessage("Parcelamento gerado (${installmentsCount}x)")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Erro ao criar parcelamento") }
        }
    }

    fun settleAllRemainingInstallments(purchaseId: String) {
        scope.launch {
            repository.settleAllRemainingInstallments(purchaseId)
                .onSuccess { emitMessage("Parcelamento quitado") }
                .onFailure { emitMessage(it.message ?: "Erro ao quitar parcelamento") }
        }
    }

    fun deleteInstallmentPurchase(purchaseId: String) {
        scope.launch {
            repository.deleteInstallmentPurchase(purchaseId)
                .onSuccess { emitMessage("Parcelamento excluído (parcelas pagas preservadas)") }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir parcelamento") }
        }
    }

    fun saveRecurringRule(
        title: String,
        type: TransactionType,
        amountCents: Long,
        categoryId: String?,
        paymentMethod: PaymentMethod,
        creditCardId: String?,
        frequency: RecurrenceFrequency,
        customIntervalDays: Int = 30,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        maxOccurrences: Int? = null,
        notes: String = "",
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.saveRecurringRule(
                title, type, amountCents, categoryId, paymentMethod, creditCardId,
                frequency, customIntervalDays, startDate, endDate, maxOccurrences, notes
            ).onSuccess {
                emitMessage("Recorrência criada e ocorrências geradas")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar recorrência") }
        }
    }

    fun toggleRecurringRuleActive(rule: RecurringRuleEntity) {
        scope.launch {
            repository.toggleRecurringRuleActive(rule)
                .onSuccess { emitMessage(if (rule.isActive) "Recorrência pausada" else "Recorrência ativada") }
        }
    }

    fun deleteRecurringRule(ruleId: String) {
        scope.launch {
            repository.deleteRecurringRule(ruleId)
                .onSuccess { emitMessage("Recorrência excluída (histórico pago preservado)") }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir recorrência") }
        }
    }

    fun saveLoan(
        id: String? = null,
        creditor: String,
        originalAmountCents: Long,
        contractedAmountCents: Long,
        installmentsTotal: Int,
        installmentAmountCents: Long,
        paidInstallments: Int,
        nextDueAt: Long?,
        remainingBalanceCents: Long,
        finalDateAt: Long?,
        notes: String = "",
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.saveLoan(
                id, creditor, originalAmountCents, contractedAmountCents,
                installmentsTotal, installmentAmountCents, paidInstallments,
                nextDueAt, remainingBalanceCents, finalDateAt, notes
            ).onSuccess {
                emitMessage("Empréstimo salvo")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar empréstimo") }
        }
    }

    fun registerLoanInstallmentPaid(loan: LoanEntity, newRemainingBalanceCents: Long) {
        scope.launch {
            repository.registerLoanInstallmentPaid(loan, newRemainingBalanceCents)
                .onSuccess { emitMessage("Parcela de empréstimo registrada") }
                .onFailure { emitMessage(it.message ?: "Erro ao registrar parcela") }
        }
    }

    fun deleteLoan(loanId: String) {
        scope.launch {
            repository.deleteLoan(loanId)
                .onSuccess { emitMessage("Empréstimo excluído") }
        }
    }

    fun saveBudget(categoryId: String, limitCents: Long, onSaved: () -> Unit = {}) {
        scope.launch {
            val targetYm = financeFilter.value.selectedMonth.toString()
            repository.saveBudget(categoryId, targetYm, limitCents)
                .onSuccess {
                    emitMessage("Orçamento salvo")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar orçamento") }
        }
    }

    fun deleteBudget(budgetId: String) {
        scope.launch {
            repository.deleteBudget(budgetId)
                .onSuccess { emitMessage("Orçamento removido") }
        }
    }

    fun copyBudgetsFromPreviousMonth() {
        scope.launch {
            val targetMonth = financeFilter.value.selectedMonth
            repository.copyBudgetsFromPreviousMonth(targetMonth)
                .onSuccess { copiedCount ->
                    when {
                        copiedCount > 0 -> emitMessage("$copiedCount orçamento(s) copiado(s) do mês anterior")
                        copiedCount == 0 -> emitMessage("Os orçamentos deste mês já estão definidos.")
                        else -> emitMessage("Nenhum orçamento encontrado no mês anterior.")
                    }
                }
                .onFailure { emitMessage(it.message ?: "Erro ao copiar orçamentos") }
        }
    }

    fun saveFinancialGoal(
        id: String? = null,
        name: String,
        targetAmountCents: Long,
        currentAmountCents: Long,
        deadlineAt: Long?,
        categoryId: String? = null,
        notes: String = "",
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.saveFinancialGoal(id, name, targetAmountCents, currentAmountCents, deadlineAt, categoryId, notes)
                .onSuccess {
                    emitMessage("Meta financeira salva")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar meta") }
        }
    }

    fun updateFinancialGoalAmount(goal: FinancialGoalEntity, newCurrentCents: Long) {
        scope.launch {
            repository.updateFinancialGoalAmount(goal, newCurrentCents)
                .onSuccess { emitMessage("Progresso da meta atualizado") }
        }
    }

    fun deleteFinancialGoal(goalId: String) {
        scope.launch {
            repository.deleteFinancialGoal(goalId)
                .onSuccess { emitMessage("Meta removida") }
        }
    }

    // --- Configuracoes, Categorias, Personalizacao, Frases e Objetivos ---

    fun saveSettings(userName: String, darkTheme: Boolean) {
        scope.launch {
            repository.saveSettings(userName, darkTheme)
                .onSuccess { emitMessage("Configurações salvas") }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar configurações") }
        }
    }

    fun saveCategory(id: String? = null, name: String, colorHex: String, scopeCat: CategoryScope = CategoryScope.GENERAL) {
        scope.launch {
            repository.saveCategory(id, name, colorHex, scopeCat)
                .onSuccess { emitMessage(if (id == null) "Categoria adicionada" else "Categoria atualizada") }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar categoria") }
        }
    }

    fun deleteCategory(categoryId: String) {
        scope.launch {
            repository.deleteCategory(categoryId)
                .onSuccess { emitMessage("Categoria removida") }
                .onFailure { emitMessage(it.message ?: "Erro ao remover categoria") }
        }
    }

    fun saveGreetingAndPresentation(
        greetingEnabled: Boolean,
        greetingTemplate: String,
        dateFormatPattern: NexusDateFormat,
        showDailyQuoteOnDashboard: Boolean,
        compactDashboardMode: Boolean,
        showMetricSummaryOnDashboard: Boolean
    ) {
        scope.launch {
            repository.saveGreetingAndPresentation(
                greetingEnabled = greetingEnabled,
                greetingTemplate = greetingTemplate,
                dateFormatPattern = dateFormatPattern,
                showDailyQuoteOnDashboard = showDailyQuoteOnDashboard,
                compactDashboardMode = compactDashboardMode,
                showMetricSummaryOnDashboard = showMetricSummaryOnDashboard
            ).onSuccess { emitMessage("Preferências de apresentação salvas") }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar personalização") }
        }
    }

    fun saveDashboardBlocks(blocks: List<DashboardBlockConfig>) {
        scope.launch {
            repository.saveDashboardBlocks(blocks)
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar blocos") }
        }
    }

    fun toggleDashboardBlock(type: DashboardBlockType, enabled: Boolean) {
        val current = NexusRepository.parseDashboardBlocks(personalizationSettings.value.dashboardBlocksJson)
        saveDashboardBlocks(NexusRepository.toggleDashboardBlock(current, type, enabled))
    }

    fun moveDashboardBlock(type: DashboardBlockType, delta: Int) {
        val current = NexusRepository.parseDashboardBlocks(personalizationSettings.value.dashboardBlocksJson)
        saveDashboardBlocks(NexusRepository.moveDashboardBlock(current, type, delta))
    }

    fun updateDashboardBlockConfig(updated: DashboardBlockConfig) {
        val current = NexusRepository.parseDashboardBlocks(personalizationSettings.value.dashboardBlocksJson)
        saveDashboardBlocks(NexusRepository.updateDashboardBlockConfig(current, updated))
    }

    fun resetDashboardToDefault() {
        scope.launch {
            repository.resetDashboardToDefault()
                .onSuccess { emitMessage("Organização padrão do dashboard restaurada") }
                .onFailure { emitMessage(it.message ?: "Erro ao restaurar padrão") }
        }
    }

    fun refreshDailyQuote() {
        scope.launch { repository.refreshDailyQuoteIfNeeded() }
    }

    fun saveQuote(
        id: String? = null,
        text: String,
        author: String = "",
        isActive: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.saveQuote(id, text, author, isActive)
                .onSuccess {
                    repository.refreshDailyQuoteIfNeeded()
                    emitMessage(if (id == null) "Frase adicionada à biblioteca" else "Frase atualizada")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar frase") }
        }
    }

    fun toggleQuoteActive(quoteId: String) {
        scope.launch {
            repository.toggleQuoteActive(quoteId)
                .onSuccess { repository.refreshDailyQuoteIfNeeded() }
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar frase") }
        }
    }

    fun deleteQuote(quoteId: String) {
        scope.launch {
            repository.deleteQuote(quoteId)
                .onSuccess {
                    repository.refreshDailyQuoteIfNeeded()
                    emitMessage("Frase removida")
                }
                .onFailure { emitMessage(it.message ?: "Erro ao remover frase") }
        }
    }

    fun importQuotesFromText(rawContent: String) {
        scope.launch {
            repository.importQuotesFromText(rawContent)
                .onSuccess { count ->
                    repository.refreshDailyQuoteIfNeeded()
                    emitMessage(
                        if (count == 0) "Nenhuma frase nova importada (duplicadas ignoradas)"
                        else "$count frase(s) importada(s) localmente"
                    )
                }
                .onFailure { emitMessage(it.message ?: "Arquivo de frases inválido") }
        }
    }

    fun notifyQuotesExported() {
        emitMessage("Biblioteca de frases exportada em JSON")
    }

    fun savePersonalGoal(
        id: String? = null,
        title: String,
        description: String = "",
        categoryId: String? = null,
        targetDateAt: Long? = null,
        status: GoalStatus = GoalStatus.ACTIVE,
        progressMode: GoalProgressMode = GoalProgressMode.AUTO,
        manualProgressPercent: Int = 0,
        notes: String = "",
        onSaved: (String) -> Unit = {}
    ) {
        scope.launch {
            repository.savePersonalGoal(
                id, title, description, categoryId, targetDateAt,
                status, progressMode, manualProgressPercent, notes
            ).onSuccess { savedId ->
                emitMessage(if (id == null) "Objetivo criado" else "Objetivo atualizado")
                onSaved(savedId)
            }.onFailure { emitMessage(it.message ?: "Erro ao salvar objetivo") }
        }
    }

    fun updatePersonalGoalStatus(goalId: String, status: GoalStatus) {
        scope.launch {
            repository.updatePersonalGoalStatus(goalId, status)
                .onSuccess { emitMessage("Status do objetivo alterado para ${status.label}") }
                .onFailure { emitMessage(it.message ?: "Erro ao alterar status do objetivo") }
        }
    }

    fun addGoalProgressLog(goalId: String, progressPercent: Int, note: String) {
        scope.launch {
            repository.addGoalProgressLog(goalId, progressPercent, note)
                .onSuccess { emitMessage("Evolução registrada") }
                .onFailure { emitMessage(it.message ?: "Erro ao registrar evolução") }
        }
    }

    fun deletePersonalGoal(goalId: String, onDeleted: () -> Unit = {}) {
        scope.launch {
            repository.deletePersonalGoal(goalId)
                .onSuccess {
                    emitMessage("Objetivo excluído (tarefas e projetos mantidos)")
                    onDeleted()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao excluir objetivo") }
        }
    }

    fun saveMilestone(
        id: String? = null,
        goalId: String,
        title: String,
        description: String = "",
        dueAt: Long? = null,
        onSaved: () -> Unit = {}
    ) {
        scope.launch {
            repository.saveMilestone(id, goalId, title, description, dueAt)
                .onSuccess {
                    emitMessage(if (id == null) "Marco adicionado" else "Marco atualizado")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar marco") }
        }
    }

    fun toggleMilestoneCompleted(milestone: GoalMilestoneEntity) {
        scope.launch {
            repository.toggleMilestoneCompleted(milestone)
                .onFailure { emitMessage(it.message ?: "Erro ao atualizar marco") }
        }
    }

    fun deleteMilestone(milestoneId: String) {
        scope.launch {
            repository.deleteMilestone(milestoneId)
                .onSuccess { emitMessage("Marco removido") }
                .onFailure { emitMessage(it.message ?: "Erro ao remover marco") }
        }
    }

    fun linkTaskToGoal(taskId: String, goalId: String?) {
        scope.launch {
            repository.linkTaskToGoal(taskId, goalId)
                .onSuccess {
                    emitMessage(if (goalId != null) "Tarefa vinculada ao objetivo" else "Tarefa desvinculada do objetivo")
                }
                .onFailure { emitMessage(it.message ?: "Erro ao vincular tarefa") }
        }
    }

    fun linkProjectToGoal(projectId: String, goalId: String?) {
        scope.launch {
            repository.linkProjectToGoal(projectId, goalId)
                .onSuccess {
                    emitMessage(if (goalId != null) "Projeto vinculado ao objetivo" else "Projeto desvinculado do objetivo")
                }
                .onFailure { emitMessage(it.message ?: "Erro ao vincular projeto") }
        }
    }
}
