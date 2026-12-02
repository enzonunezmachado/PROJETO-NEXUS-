package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.InstallmentPurchaseEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.model.TransactionType
import java.time.LocalTime
import java.util.UUID

internal data class TicketObligationSyncResult(
    val affectedTicketTransactions: List<TransactionEntity>,
    val removedTicketTransactionIds: List<String>
)

internal suspend fun syncEventTicketObligationsInternal(
    database: NexusDatabase,
    core: RepositoryCore,
    syncPrimitives: RepositorySyncPrimitives,
    eventId: String,
    cleanName: String,
    categoryId: String?,
    ticketStatus: TicketStatus,
    computedTotal: Long,
    safeInstallments: Int,
    ticketPurchaseDate: Long?,
    ticketDueDate: Long?,
    finalStartAt: Long,
    paymentMethod: PaymentMethod,
    resolvedCardId: String?,
    existingCreatedAt: Long?,
    now: Long
): TicketObligationSyncResult {
    val transactionDao = database.transactionDao()
    val installmentPurchaseDao = database.installmentPurchaseDao()

    var affectedTicketTransactions: List<TransactionEntity> = emptyList()
    var removedTicketTransactionIds: List<String> = emptyList()

    val existingObligations = transactionDao.getTicketObligationsByEvent(eventId)
    val existingPurchaseId = existingObligations.firstNotNullOfOrNull { it.installmentPurchaseId }

    if (!ticketStatus.requiresFinancialObligation || computedTotal <= 0L) {
        if (ticketStatus == TicketStatus.CANCELLED) {
            existingObligations.forEach { tx ->
                val updatedTx = tx.copy(status = FinancialStatus.CANCELLED, updatedAt = now)
                transactionDao.upsert(updatedTx)
                affectedTicketTransactions = affectedTicketTransactions + updatedTx
            }
        } else {
            removedTicketTransactionIds = existingObligations.map { it.id }
            transactionDao.deleteTicketObligationForEvent(eventId)
            if (existingPurchaseId != null) {
                installmentPurchaseDao.deleteById(existingPurchaseId)
            }
        }
    } else if (safeInstallments > 1 && paymentMethod == PaymentMethod.CREDIT_CARD) {
        val firstDueEpoch = ticketDueDate ?: ticketPurchaseDate ?: finalStartAt
        val firstDueDate = DateTimeUtils.epochToLocalDate(firstDueEpoch)
        val purchaseId = existingPurchaseId ?: UUID.randomUUID().toString()
        val baseInstallment = computedTotal / safeInstallments
        val remainder = computedTotal % safeInstallments

        val unlinkedOld = existingObligations.filter { it.installmentPurchaseId == null }
        removedTicketTransactionIds = removedTicketTransactionIds + unlinkedOld.map { it.id }
        unlinkedOld.forEach { transactionDao.deleteById(it.id) }

        installmentPurchaseDao.upsert(
            InstallmentPurchaseEntity(
                id = purchaseId,
                description = "Ingresso: $cleanName",
                totalAmountCents = computedTotal,
                installmentsCount = safeInstallments,
                installmentAmountCents = baseInstallment,
                firstDueAt = firstDueEpoch,
                creditCardId = resolvedCardId,
                categoryId = categoryId ?: "cat-fin-eventos",
                eventId = eventId,
                notes = "Parcelamento vinculado automaticamente ao evento $cleanName",
                createdAt = existingCreatedAt ?: now,
                updatedAt = now
            )
        )

        val existingByNumber = existingObligations
            .filter { it.installmentNumber != null }
            .associateBy { it.installmentNumber!! }

        val upsertedList = (1..safeInstallments).map { number ->
            val oldTx = existingByNumber[number]
            val dueDate = firstDueDate.plusMonths((number - 1).toLong())
            val dueEpoch = DateTimeUtils.localDateTimeToEpoch(dueDate, LocalTime.of(12, 0))
            val amount = baseInstallment + if (number == 1) remainder else 0L
            val stmtId = if (resolvedCardId != null) {
                syncPrimitives.ensureStatementForCardAndDate(resolvedCardId, dueEpoch, now)?.id
            } else null

            val targetStatus = when {
                ticketStatus.isPaidOrBought -> FinancialStatus.SETTLED
                oldTx?.status == FinancialStatus.SETTLED && ticketStatus == TicketStatus.PARTIALLY_PAID -> FinancialStatus.SETTLED
                else -> FinancialStatus.PENDING
            }

            TransactionEntity(
                id = oldTx?.id ?: UUID.randomUUID().toString(),
                type = TransactionType.EXPENSE,
                description = "Ingresso: $cleanName ($number/$safeInstallments)",
                amountCents = amount,
                categoryId = categoryId ?: "cat-fin-eventos",
                status = targetStatus,
                paymentMethod = PaymentMethod.CREDIT_CARD,
                occurredAt = ticketPurchaseDate ?: now,
                dueAt = dueEpoch,
                settledAt = if (targetStatus == FinancialStatus.SETTLED) (oldTx?.settledAt ?: ticketPurchaseDate ?: now) else null,
                eventId = eventId,
                eventCostType = EventCostType.TICKET,
                isTicketObligation = true,
                creditCardId = resolvedCardId,
                statementId = stmtId,
                installmentPurchaseId = purchaseId,
                installmentNumber = number,
                installmentsTotal = safeInstallments,
                notes = "Parcela de ingresso vinculada ao evento $cleanName",
                createdAt = oldTx?.createdAt ?: now,
                updatedAt = now
            )
        }
        val excessOld = existingObligations.filter { (it.installmentNumber ?: 0) > safeInstallments }
        removedTicketTransactionIds = removedTicketTransactionIds + excessOld.map { it.id }
        excessOld.forEach { transactionDao.deleteById(it.id) }

        transactionDao.insertAll(upsertedList)
        affectedTicketTransactions = upsertedList
        syncPrimitives.syncEventTicketStatusFromTransactionsInternal(eventId, now)
        core.recordAudit(
            "EventTicket",
            eventId,
            "Ingresso parcelado vinculado",
            "$cleanName · ${safeInstallments}x · ${DateTimeUtils.formatBrl(computedTotal)}"
        )
    } else {
        if (existingPurchaseId != null) {
            val purchaseTxs = existingObligations.filter { it.installmentPurchaseId == existingPurchaseId }
            removedTicketTransactionIds = removedTicketTransactionIds + purchaseTxs.drop(1).map { it.id }
            purchaseTxs.drop(1).forEach { transactionDao.deleteById(it.id) }
            installmentPurchaseDao.deleteById(existingPurchaseId)
        }
        val keeper = existingObligations.firstOrNull()
        val dueEpoch = ticketDueDate ?: finalStartAt
        val occurredEpoch = ticketPurchaseDate ?: now
        val targetFinancialStatus = if (ticketStatus.isPaidOrBought) {
            FinancialStatus.SETTLED
        } else {
            FinancialStatus.PENDING
        }
        val stmtId = if (resolvedCardId != null) {
            syncPrimitives.ensureStatementForCardAndDate(resolvedCardId, occurredEpoch, now)?.id
        } else null

        val tx = TransactionEntity(
            id = keeper?.id ?: UUID.randomUUID().toString(),
            type = TransactionType.EXPENSE,
            description = "Ingresso: $cleanName",
            amountCents = computedTotal,
            categoryId = categoryId ?: "cat-fin-eventos",
            status = targetFinancialStatus,
            paymentMethod = paymentMethod,
            occurredAt = occurredEpoch,
            dueAt = dueEpoch,
            settledAt = if (targetFinancialStatus == FinancialStatus.SETTLED) (ticketPurchaseDate ?: now) else null,
            eventId = eventId,
            eventCostType = EventCostType.TICKET,
            isTicketObligation = true,
            creditCardId = resolvedCardId,
            statementId = stmtId,
            installmentPurchaseId = null,
            installmentNumber = null,
            installmentsTotal = null,
            notes = "Obrigação vinculada automaticamente ao evento $cleanName",
            createdAt = keeper?.createdAt ?: now,
            updatedAt = now
        )
        transactionDao.upsert(tx)
        affectedTicketTransactions = listOf(tx)
        core.recordAudit(
            "EventTicket",
            eventId,
            if (keeper == null) "Ingresso vinculado ao financeiro" else "Ingresso atualizado",
            "$cleanName · ${ticketStatus.label} · ${DateTimeUtils.formatBrl(computedTotal)}"
        )
    }

    return TicketObligationSyncResult(
        affectedTicketTransactions = affectedTicketTransactions,
        removedTicketTransactionIds = removedTicketTransactionIds
    )
}
