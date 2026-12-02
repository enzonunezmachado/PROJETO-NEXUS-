package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TransactionType

internal fun mergeTransactions(
    dtos: List<TransactionBackupDto>,
    localItems: List<TransactionEntity>,
    validCategoryIds: Set<String>,
    validProjectIds: Set<String>,
    validEventIds: Set<String>,
    validTaskIds: Set<String>,
    validCardIds: Set<String>,
    localStatementsById: Map<String, CreditCardStatementEntity>,
    allStatementsById: Map<String, CreditCardStatementEntity>,
    validPurchaseIds: Set<String>,
    validRuleIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<TransactionEntity> {
    val table = "transactions"
    val stats = TableStatsBuilder(table, "Transações", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localByRecurrenceOcc = localItems
        .filter { it.recurringRuleId != null && it.occurrenceIndex != null }
        .associateBy { it.recurringRuleId!! to it.occurrenceIndex!! }
    val localByInstallmentNum = localItems
        .filter { it.installmentPurchaseId != null && it.installmentNumber != null }
        .associateBy { it.installmentPurchaseId!! to it.installmentNumber!! }

    val accepted = mutableMapOf<String, TransactionEntity>()
    val acceptedRecOcc = mutableSetOf<Pair<String, Int>>()
    val acceptedInstNum = mutableSetOf<Pair<String, Int>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.description.isBlank() || dto.amountCents < 0L) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Lançamento sem ID estável, descrição ou valor válido."))
            return@forEach
        }

        // Strict financial FK validation (Regra 5 & Regra 7)
        val rawCard = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawCard != null && rawCard !in validCardIds) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Lançamento referencia cartão inexistente ($rawCard)."))
            return@forEach
        }
        val rawStatement = dto.statementId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawStatement != null && rawStatement !in allStatementsById) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Lançamento referencia fatura inexistente ($rawStatement)."))
            return@forEach
        }
        val rawPurchase = dto.installmentPurchaseId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawPurchase != null && rawPurchase !in validPurchaseIds) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Lançamento referencia parcelamento inexistente ($rawPurchase)."))
            return@forEach
        }
        val rawRule = dto.recurringRuleId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawRule != null && rawRule !in validRuleIds) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Lançamento referencia regra recorrente inexistente ($rawRule)."))
            return@forEach
        }

        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val rawProj = dto.projectId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedProj = rawProj?.takeIf { it in validProjectIds }
        val rawEvent = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedEvent = rawEvent?.takeIf { it in validEventIds }
        val rawTask = dto.taskId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedTask = rawTask?.takeIf { it in validTaskIds }
        val sanitizedRef = (rawCat != null && resolvedCat == null) ||
            (rawProj != null && resolvedProj == null) ||
            (rawEvent != null && resolvedEvent == null) ||
            (rawTask != null && resolvedTask == null)

        val candidate = TransactionEntity(
            id = id,
            type = TransactionType.fromStringOrDefault(dto.type),
            description = dto.description.trim(),
            amountCents = dto.amountCents,
            categoryId = resolvedCat,
            status = FinancialStatus.fromStringOrDefault(dto.status),
            paymentMethod = PaymentMethod.fromStringOrDefault(dto.paymentMethod),
            occurredAt = if (dto.occurredAt > 0L) dto.occurredAt else now,
            dueAt = dto.dueAt,
            settledAt = dto.settledAt,
            projectId = resolvedProj,
            eventId = resolvedEvent,
            taskId = resolvedTask,
            eventCostType = dto.eventCostType?.let { EventCostType.fromStringOrDefault(it) },
            isTicketObligation = dto.isTicketObligation,
            creditCardId = rawCard,
            statementId = rawStatement,
            installmentPurchaseId = rawPurchase,
            installmentNumber = if (rawPurchase != null) dto.installmentNumber else null,
            installmentsTotal = if (rawPurchase != null) dto.installmentsTotal else null,
            recurringRuleId = rawRule,
            occurrenceIndex = if (rawRule != null) dto.occurrenceIndex else null,
            notes = dto.notes,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        // Match existing local ID first
        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Lançamento já existe localmente com valores/status diferentes; mantido local."))
            }
            return@forEach
        }

        // Regra 7: Pagamento de fatura não deve ser importado como despesa independente duplicada
        if (isStandaloneStatementPaymentExpense(dto, allStatementsById.keys, allStatementsById.values)) {
            stats.invalid++
            stats.needsReview++
            issues.add(
                MergeIssueItem(
                    tableName = table,
                    recordId = id,
                    kind = MergeIssueKind.FINANCIAL_INTEGRITY_GUARD,
                    reason = "Pagamento de fatura ignorado para evitar dupla contabilização de despesas."
                )
            )
            return@forEach
        }

        // Regra 7: Coerência cartão × fatura
        if (candidate.statementId != null) {
            val stmt = allStatementsById[candidate.statementId]!!
            if (candidate.paymentMethod != PaymentMethod.CREDIT_CARD) {
                stats.invalid++
                stats.needsReview++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.FINANCIAL_INTEGRITY_GUARD, "Lançamento vinculado à fatura exige método CREDIT_CARD."))
                return@forEach
            }
            if (candidate.creditCardId != null && candidate.creditCardId != stmt.creditCardId) {
                stats.invalid++
                stats.needsReview++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.FINANCIAL_INTEGRITY_GUARD, "Cartão do lançamento difere do cartão da fatura vinculada."))
                return@forEach
            }
            val existingLocalStmt = localStatementsById[stmt.id]
            if (existingLocalStmt != null &&
                existingLocalStmt.status == StatementStatus.PAID &&
                candidate.status != FinancialStatus.SETTLED &&
                candidate.status != FinancialStatus.CANCELLED
            ) {
                stats.conflicts++
                stats.needsReview++
                issues.add(
                    MergeIssueItem(
                        tableName = table,
                        recordId = id,
                        kind = MergeIssueKind.FINANCIAL_INTEGRITY_GUARD,
                        reason = "Lançamento pendente não pode ser inserido em fatura local já quitada (${existingLocalStmt.yearMonth})."
                    )
                )
                return@forEach
            }
        }

        // Regra 7: Unicidade de ocorrência recorrente
        if (candidate.recurringRuleId != null && candidate.occurrenceIndex != null) {
            val recKey = candidate.recurringRuleId to candidate.occurrenceIndex
            val colliding = localByRecurrenceOcc[recKey]
            if (colliding != null) {
                seenLocal.add(colliding.id)
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.FINANCIAL_INTEGRITY_GUARD, "Ocorrência #${recKey.second} da recorrência já existe localmente; duplicidade evitada."))
                return@forEach
            }
            if (recKey in acceptedRecOcc) {
                stats.alreadyExisting++
                return@forEach
            }
            acceptedRecOcc.add(recKey)
        }

        // Regra 7: Unicidade de parcela dentro do mesmo parcelamento
        if (candidate.installmentPurchaseId != null && candidate.installmentNumber != null) {
            val instKey = candidate.installmentPurchaseId to candidate.installmentNumber
            val colliding = localByInstallmentNum[instKey]
            if (colliding != null) {
                seenLocal.add(colliding.id)
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.FINANCIAL_INTEGRITY_GUARD, "Parcela ${instKey.second} do parcelamento já existe localmente; duplicidade evitada."))
                return@forEach
            }
            if (instKey in acceptedInstNum) {
                stats.alreadyExisting++
                return@forEach
            }
            acceptedInstNum.add(instKey)
        }

        if (id in accepted) {
            stats.alreadyExisting++
            return@forEach
        }
        accepted[id] = candidate
        stats.newRecords++
        stats.inserted++
        if (sanitizedRef) {
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Referência opcional do lançamento não encontrada; vínculo limpo."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

private fun isStandaloneStatementPaymentExpense(
    dto: TransactionBackupDto,
    validStatementIds: Set<String>,
    allStatements: Collection<CreditCardStatementEntity>
): Boolean {
    if (dto.statementId != null && dto.statementId in validStatementIds) return false
    if (dto.installmentPurchaseId != null) return false
    if (TransactionType.fromStringOrDefault(dto.type) != TransactionType.EXPENSE) return false
    val normalizedDesc = dto.description.trim().lowercase()
    val looksLikeStatementPayment = normalizedDesc.contains("pagamento de fatura") ||
        normalizedDesc.contains("pagamento fatura") ||
        normalizedDesc.contains("quitação de fatura") ||
        normalizedDesc.contains("quitacao de fatura") ||
        normalizedDesc == "fatura paga"
    if (!looksLikeStatementPayment) return false
    return !dto.creditCardId.isNullOrBlank() ||
        allStatements.any { stmt ->
            stmt.status == StatementStatus.PAID &&
                (stmt.paidAmountCents == dto.amountCents || stmt.creditCardId == dto.creditCardId)
        }
}
