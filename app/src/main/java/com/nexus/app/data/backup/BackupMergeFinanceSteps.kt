package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.BudgetEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.InstallmentPurchaseEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TransactionType

internal fun mergeStatements(
    dtos: List<CreditCardStatementBackupDto>,
    localItems: List<CreditCardStatementEntity>,
    validCardIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<CreditCardStatementEntity> {
    val table = "credit_card_statements"
    val stats = TableStatsBuilder(table, "Faturas de cartão", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localByCardMonth = localItems.associateBy { it.creditCardId to it.yearMonth }
    val accepted = mutableMapOf<String, CreditCardStatementEntity>()
    val acceptedCardMonths = mutableSetOf<Pair<String, String>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val cardId = dto.creditCardId.trim()
        val ym = dto.yearMonth.trim()
        if (id.isEmpty() || cardId.isEmpty() || ym.isEmpty() || cardId !in validCardIds) {
            if (id.isNotEmpty() && id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Fatura inválida ou sem cartão válido ($cardId)."))
            return@forEach
        }
        val candidate = CreditCardStatementEntity(
            id = id,
            creditCardId = cardId,
            yearMonth = ym,
            closingAt = dto.closingAt,
            dueAt = dto.dueAt,
            status = StatementStatus.fromStringOrDefault(dto.status),
            paidAt = dto.paidAt,
            paidAmountCents = dto.paidAmountCents.coerceAtLeast(0L),
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Fatura já existe com status/valores diferentes; mantida local."))
            }
            return@forEach
        }

        val naturalColliding = localByCardMonth[cardId to ym]
        if (naturalColliding != null) {
            seenLocal.add(naturalColliding.id)
            stats.conflicts++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Fatura para cartão $cardId competência $ym já existe sob outro ID; mantida local."))
            return@forEach
        }

        if (id in accepted || (cardId to ym) in acceptedCardMonths) {
            stats.alreadyExisting++
            return@forEach
        }
        accepted[id] = candidate
        acceptedCardMonths.add(cardId to ym)
        stats.newRecords++
        stats.inserted++
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeInstallmentPurchases(
    dtos: List<InstallmentPurchaseBackupDto>,
    localItems: List<InstallmentPurchaseEntity>,
    validCardIds: Set<String>,
    validCategoryIds: Set<String>,
    validEventIds: Set<String>,
    validProjectIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<InstallmentPurchaseEntity> {
    val table = "installment_purchases"
    val stats = TableStatsBuilder(table, "Parcelamentos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, InstallmentPurchaseEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.description.isBlank() || dto.installmentsCount < 1) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Parcelamento inválido ou sem ID estável."))
            return@forEach
        }
        val rawCard = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawCard != null && rawCard !in validCardIds) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Parcelamento referencia cartão inexistente ($rawCard)."))
            return@forEach
        }

        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val rawEvent = dto.eventId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedEvent = rawEvent?.takeIf { it in validEventIds }
        val rawProj = dto.projectId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedProj = rawProj?.takeIf { it in validProjectIds }
        val sanitizedRef = (rawCat != null && resolvedCat == null) ||
            (rawEvent != null && resolvedEvent == null) ||
            (rawProj != null && resolvedProj == null)

        val candidate = InstallmentPurchaseEntity(
            id = id,
            description = dto.description.trim(),
            totalAmountCents = dto.totalAmountCents,
            installmentsCount = dto.installmentsCount.coerceAtLeast(1),
            installmentAmountCents = dto.installmentAmountCents,
            firstDueAt = if (dto.firstDueAt > 0L) dto.firstDueAt else now,
            creditCardId = rawCard,
            categoryId = resolvedCat,
            eventId = resolvedEvent,
            projectId = resolvedProj,
            notes = dto.notes,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Parcelamento já existe com alterações locais; mantido local."))
            }
            return@forEach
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Referência opcional de parcelamento não encontrada; removida."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeRecurringRules(
    dtos: List<RecurringRuleBackupDto>,
    localItems: List<RecurringRuleEntity>,
    validCategoryIds: Set<String>,
    validCardIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<RecurringRuleEntity> {
    val table = "recurring_rules"
    val stats = TableStatsBuilder(table, "Recorrências financeiras", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, RecurringRuleEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.title.isBlank()) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Regra financeira sem ID estável ou título."))
            return@forEach
        }
        val rawCard = dto.creditCardId?.trim()?.takeIf { it.isNotEmpty() }
        if (rawCard != null && rawCard !in validCardIds) {
            if (id in localById) seenLocal.add(id)
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.INVALID_REJECTED, "Regra recorrente referencia cartão inexistente ($rawCard)."))
            return@forEach
        }
        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val sanitizedRef = rawCat != null && resolvedCat == null

        val candidate = RecurringRuleEntity(
            id = id,
            title = dto.title.trim(),
            type = TransactionType.fromStringOrDefault(dto.type),
            amountCents = dto.amountCents,
            categoryId = resolvedCat,
            paymentMethod = PaymentMethod.fromStringOrDefault(dto.paymentMethod),
            creditCardId = rawCard,
            frequency = RecurrenceFrequency.fromStringOrDefault(dto.frequency),
            customIntervalDays = dto.customIntervalDays.coerceAtLeast(1),
            startAt = if (dto.startAt > 0L) dto.startAt else now,
            endAt = dto.endAt,
            maxOccurrences = dto.maxOccurrences,
            isActive = dto.isActive,
            notes = dto.notes,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )

        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Recorrência financeira já existe com dados diferentes; mantida local."))
            }
            return@forEach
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Categoria ($rawCat) ausente; vínculo opcional removido."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeBudgets(
    dtos: List<BudgetBackupDto>,
    localItems: List<BudgetEntity>,
    validCategoryIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<BudgetEntity> {
    val table = "budgets"
    val stats = TableStatsBuilder(table, "Orçamentos", dtos.size)
    val localById = localItems.associateBy { it.id }
    val localByCatMonth = localItems.associateBy { it.categoryId to it.yearMonth }
    val accepted = mutableMapOf<String, BudgetEntity>()
    val acceptedCatMonths = mutableSetOf<Pair<String, String>>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        val catId = dto.categoryId.trim()
        val ym = dto.yearMonth.trim()
        if (id.isEmpty() || catId.isEmpty() || ym.isEmpty() || catId !in validCategoryIds) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Orçamento inválido ou categoria inexistente ($catId)."))
            return@forEach
        }
        val candidate = BudgetEntity(
            id = id,
            categoryId = catId,
            yearMonth = ym,
            limitCents = dto.limitCents.coerceAtLeast(0L),
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Orçamento já existe com limite diferente; mantido local."))
            }
            return@forEach
        }
        val colliding = localByCatMonth[catId to ym]
        if (colliding != null) {
            seenLocal.add(colliding.id)
            stats.conflicts++
            issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Orçamento para categoria $catId em $ym já existe sob outro ID; mantido local."))
            return@forEach
        }
        if (id in accepted || (catId to ym) in acceptedCatMonths) {
            stats.alreadyExisting++
            return@forEach
        }
        accepted[id] = candidate
        acceptedCatMonths.add(catId to ym)
        stats.newRecords++
        stats.inserted++
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}

internal fun mergeFinancialGoals(
    dtos: List<FinancialGoalBackupDto>,
    localItems: List<FinancialGoalEntity>,
    validCategoryIds: Set<String>,
    now: Long,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<FinancialGoalEntity> {
    val table = "financial_goals"
    val stats = TableStatsBuilder(table, "Metas financeiras", dtos.size)
    val localById = localItems.associateBy { it.id }
    val accepted = mutableMapOf<String, FinancialGoalEntity>()
    val seenLocal = mutableSetOf<String>()

    dtos.forEach { dto ->
        val id = dto.id.trim()
        if (id.isEmpty() || dto.name.isBlank() || dto.targetAmountCents < 1L) {
            stats.invalid++
            stats.needsReview++
            issues.add(MergeIssueItem(table, id.ifEmpty { "(sem id)" }, MergeIssueKind.INVALID_REJECTED, "Meta financeira inválida ou sem ID estável."))
            return@forEach
        }
        val rawCat = dto.categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCat = rawCat?.takeIf { it in validCategoryIds }
        val sanitizedRef = rawCat != null && resolvedCat == null

        val candidate = FinancialGoalEntity(
            id = id,
            name = dto.name.trim(),
            targetAmountCents = dto.targetAmountCents.coerceAtLeast(1L),
            currentAmountCents = dto.currentAmountCents.coerceAtLeast(0L),
            deadlineAt = dto.deadlineAt,
            categoryId = resolvedCat,
            notes = dto.notes,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
        val local = localById[id]
        if (local != null) {
            seenLocal.add(id)
            if (local.copy(createdAt = 0L, updatedAt = 0L) == candidate.copy(createdAt = 0L, updatedAt = 0L) && !sanitizedRef) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(MergeIssueItem(table, id, MergeIssueKind.CONFLICT_KEPT_LOCAL, "Meta financeira já existe com valores diferentes; mantida local."))
            }
            return@forEach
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
            issues.add(MergeIssueItem(table, id, MergeIssueKind.REFERENCE_SANITIZED_NEEDS_REVIEW, "Categoria ($rawCat) ausente; vínculo opcional removido."))
        }
    }
    stats.preservedLocalOnly = localItems.count { it.id !in seenLocal }
    perEntity.add(stats.build())
    return accepted.values.toList()
}
