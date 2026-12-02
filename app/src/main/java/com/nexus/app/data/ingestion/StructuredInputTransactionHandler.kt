package com.nexus.app.data.ingestion

import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TransactionType
import kotlinx.serialization.json.JsonElement

internal suspend fun prepareAndApplyTransaction(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    opAction: StructuredOperationAction,
    dataObj: JsonElement,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long
): StructuredOperationReceipt {
    val dto = decodeData<StructuredTransactionData>(dataObj).getOrElse { err ->
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, err)
    }
    val desc = dto.description.trim()
    if (desc.isEmpty()) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Descrição do lançamento financeiro é obrigatória.")
    }
    if (dto.amountCents <= 0L) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Valor financeiro (amountCents) deve ser maior que zero.", desc)
    }
    if (dto.occurredAt <= 0L) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Data de ocorrência (occurredAt) obrigatória e positiva.", desc)
    }
    val type = parseEnumStrict<TransactionType>(dto.type, "type")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Tipo financeiro inválido: '${dto.type}'.", desc)
    val status = parseEnumStrict<FinancialStatus>(dto.status, "status")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Status financeiro inválido: '${dto.status}'.", desc)
    val paymentMethod = parseEnumStrict<PaymentMethod>(dto.paymentMethod, "paymentMethod")
        ?: return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Método de pagamento inválido: '${dto.paymentMethod}'.", desc)
    val eventCostType = dto.eventCostType?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        parseEnumStrict<EventCostType>(raw, "eventCostType")
            ?: return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "eventCostType inválido: '$raw'.", desc)
    }

    if (dto.installmentNumber != null && dto.installmentNumber < 1) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Número da parcela inválido (${dto.installmentNumber}).", desc)
    }
    if (dto.installmentsTotal != null && dto.installmentsTotal < 1) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Total de parcelas inválido (${dto.installmentsTotal}).", desc)
    }
    if (dto.installmentNumber != null && dto.installmentsTotal != null && dto.installmentNumber > dto.installmentsTotal) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Parcela ${dto.installmentNumber}/${dto.installmentsTotal} inconsistente.", desc)
    }

    val entityId = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: "ing-tx-$opId"
    val existing = activeGateway.getTransactionById(entityId)
    when {
        existing != null && opAction == StructuredOperationAction.CREATE ->
            return recordLocalConflict(activeGateway, opId, operation, StructuredEntityType.TRANSACTION, entityId, effectiveSource, effectiveCreatedAt, now, "Transação '$entityId' já existe localmente; versão local preservada.", existing.description)
        existing == null && opAction == StructuredOperationAction.UPDATE ->
            return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Transação '$entityId' não encontrada localmente para atualização.", desc)
    }

    val categoryId = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
    if (categoryId != null && !activeGateway.categoryExists(categoryId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Categoria vinculada '$categoryId' não existe localmente.", desc)
    }
    val projectId = dto.projectId?.trim()?.takeIf { it.isNotEmpty() }
    if (projectId != null && !activeGateway.projectExists(projectId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Projeto vinculado '$projectId' não existe localmente.", desc)
    }
    val eventId = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
    if (eventId != null && !activeGateway.eventExists(eventId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Evento vinculado '$eventId' não existe localmente.", desc)
    }
    val taskId = dto.taskId?.trim()?.takeIf { it.isNotEmpty() }
    if (taskId != null && !activeGateway.taskExists(taskId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Tarefa vinculada '$taskId' não existe localmente.", desc)
    }

    val creditCardId = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
    if (creditCardId != null && !activeGateway.creditCardExists(creditCardId)) {
        return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Cartão vinculado '$creditCardId' não existe localmente.", desc)
    }

    val statementId = dto.statementId?.trim()?.takeIf { it.isNotEmpty() }
    val statement = if (statementId != null) {
        activeGateway.getStatementById(statementId)
            ?: return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Fatura vinculada '$statementId' não existe localmente.", desc)
    } else {
        null
    }
    if (statement != null) {
        if (creditCardId != null && statement.creditCardId != creditCardId) {
            return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Fatura '$statementId' pertence a outro cartão (${statement.creditCardId}).", desc)
        }
        if (statement.status == StatementStatus.PAID && status != FinancialStatus.SETTLED) {
            return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Lançamento não quitado bloqueado em fatura já paga ($statementId).", desc)
        }
    }

    val installmentPurchaseId = dto.installmentPurchaseId?.trim()?.takeIf { it.isNotEmpty() }
    if (installmentPurchaseId != null) {
        if (!activeGateway.installmentPurchaseExists(installmentPurchaseId)) {
            return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Parcelamento '$installmentPurchaseId' não existe localmente.", desc)
        }
        if (dto.installmentNumber != null && existing == null) {
            val existingInstallment = activeGateway.getTransactionsByInstallmentPurchase(installmentPurchaseId)
                .firstOrNull { it.installmentNumber == dto.installmentNumber }
            if (existingInstallment != null) {
                return recordLocalConflict(
                    activeGateway, opId, operation, StructuredEntityType.TRANSACTION, entityId, effectiveSource, effectiveCreatedAt, now,
                    "Parcela ${dto.installmentNumber} de '$installmentPurchaseId' já existe localmente; versão local preservada.",
                    existingInstallment.description
                )
            }
        }
    }

    val recurringRuleId = dto.recurringRuleId?.trim()?.takeIf { it.isNotEmpty() }
    if (recurringRuleId != null) {
        if (!activeGateway.recurringRuleExists(recurringRuleId)) {
            return rejectReceipt(opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt, "Regra recorrente '$recurringRuleId' não existe localmente.", desc)
        }
        if (dto.occurrenceIndex != null && existing == null) {
            val existingOccurrence = activeGateway.getTransactionByRecurringOccurrence(recurringRuleId, dto.occurrenceIndex)
            if (existingOccurrence != null) {
                return recordLocalConflict(
                    activeGateway, opId, operation, StructuredEntityType.TRANSACTION, entityId, effectiveSource, effectiveCreatedAt, now,
                    "Ocorrência ${dto.occurrenceIndex} da recorrência '$recurringRuleId' já existe localmente; versão local preservada.",
                    existingOccurrence.description
                )
            }
        }
    }

    if (isStandaloneStatementPaymentExpense(activeGateway, type, desc, creditCardId, statementId, installmentPurchaseId, dto.amountCents)) {
        return rejectReceipt(
            opId, operation, StructuredEntityType.TRANSACTION, effectiveSource, effectiveCreatedAt,
            "Despesa avulsa de pagamento de fatura bloqueada para evitar dupla contagem financeira.",
            desc
        )
    }

    val entity = TransactionEntity(
        id = entityId,
        type = type,
        description = desc,
        amountCents = dto.amountCents,
        categoryId = categoryId,
        status = status,
        paymentMethod = paymentMethod,
        occurredAt = dto.occurredAt,
        dueAt = dto.dueAt,
        settledAt = if (status == FinancialStatus.SETTLED) (dto.settledAt ?: existing?.settledAt ?: dto.occurredAt) else null,
        projectId = projectId,
        eventId = eventId,
        taskId = taskId,
        eventCostType = eventCostType,
        isTicketObligation = dto.isTicketObligation,
        creditCardId = creditCardId,
        statementId = statementId,
        installmentPurchaseId = installmentPurchaseId,
        installmentNumber = dto.installmentNumber,
        installmentsTotal = dto.installmentsTotal,
        recurringRuleId = recurringRuleId,
        occurrenceIndex = dto.occurrenceIndex,
        notes = dto.notes.trim(),
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )
    val isUpdate = existing != null
    val detail = if (isUpdate) {
        "Transação '$desc' atualizada via entrada estruturada."
    } else {
        "Transação '$desc' registrada via entrada estruturada."
    }
    return applyPlan(
        activeGateway = activeGateway,
        opId = opId,
        operation = operation,
        entityType = StructuredEntityType.TRANSACTION,
        plan = OperationPlan.UpsertTransaction(entity),
        effectiveSource = effectiveSource,
        effectiveCreatedAt = effectiveCreatedAt,
        now = now,
        detail = detail,
        isUpdate = isUpdate,
        entityTitle = desc
    )
}

private suspend fun isStandaloneStatementPaymentExpense(
    activeGateway: StructuredInputGateway,
    type: TransactionType,
    description: String,
    creditCardId: String?,
    statementId: String?,
    installmentPurchaseId: String?,
    amountCents: Long
): Boolean {
    if (statementId != null || installmentPurchaseId != null) return false
    if (type != TransactionType.EXPENSE) return false
    val normalized = description.trim().lowercase()
    val looksLikePayment = normalized.contains("pagamento de fatura") ||
        normalized.contains("pagamento fatura") ||
        normalized.contains("quitação de fatura") ||
        normalized.contains("quitacao de fatura") ||
        normalized == "fatura paga"
    if (!looksLikePayment) return false
    return creditCardId != null || activeGateway.getAllStatementsOnce().any { stmt ->
        stmt.status == StatementStatus.PAID &&
            (stmt.paidAmountCents == amountCents || stmt.creditCardId == creditCardId)
    }
}
