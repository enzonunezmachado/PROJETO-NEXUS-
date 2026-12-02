package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.InstallmentPurchaseEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.EventCostType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TransactionType
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

internal class RepositoryTransactionsAndCardsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives
) {
    private val transactionDao = database.transactionDao()
    private val creditCardDao = database.creditCardDao()
    private val statementDao = database.creditCardStatementDao()
    private val installmentPurchaseDao = database.installmentPurchaseDao()

    suspend fun saveTransaction(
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
        reminderMinutesBefore: Int? = null
    ): Result<String> = core.safeDbCall("Financeiro") {
        val cleanDesc = description.trim()
        require(cleanDesc.isNotEmpty()) { "A descrição do lançamento é obrigatória." }
        require(amountCents > 0L) { "O valor deve ser maior que zero." }

        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { transactionDao.getById(it) }
        val txId = existing?.id ?: UUID.randomUUID().toString()
        val resolvedCardId = if (type == TransactionType.EXPENSE && paymentMethod == PaymentMethod.CREDIT_CARD) {
            creditCardId
        } else null

        var savedTx: TransactionEntity? = null
        database.withTransaction {
            val stmtId = if (resolvedCardId != null) {
                syncPrimitives.ensureStatementForCardAndDate(resolvedCardId, dueAt ?: occurredAt, now)?.id
            } else null

            val finalSettledAt = when (status) {
                FinancialStatus.SETTLED -> settledAt ?: existing?.settledAt ?: now
                else -> null
            }

            val tx = TransactionEntity(
                id = txId,
                type = type,
                description = cleanDesc,
                amountCents = amountCents,
                categoryId = categoryId,
                status = status,
                paymentMethod = paymentMethod,
                occurredAt = occurredAt,
                dueAt = dueAt,
                settledAt = finalSettledAt,
                projectId = projectId,
                eventId = eventId,
                taskId = taskId,
                eventCostType = eventCostType,
                isTicketObligation = existing?.isTicketObligation ?: false,
                creditCardId = resolvedCardId,
                statementId = stmtId ?: existing?.statementId,
                installmentPurchaseId = existing?.installmentPurchaseId,
                installmentNumber = existing?.installmentNumber,
                installmentsTotal = existing?.installmentsTotal,
                recurringRuleId = existing?.recurringRuleId,
                occurrenceIndex = existing?.occurrenceIndex,
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            transactionDao.upsert(tx)
            savedTx = tx

            if (tx.isTicketObligation && tx.eventId != null) {
                syncPrimitives.syncEventTicketStatusFromTransactionsInternal(tx.eventId, now)
            }

            core.recordAudit(
                "Transaction",
                txId,
                if (existing == null) "${type.label} criada" else "${type.label} editada",
                "$cleanDesc · ${DateTimeUtils.formatBrl(amountCents)} · ${status.label}"
            )
        }
        savedTx?.let { syncPrimitives.syncTransactionReminder(it, reminderMinutesBefore) }
        core.notifyWidgetsChanged()
        txId
    }

    suspend fun settleTransaction(transactionId: String): Result<Unit> = core.safeDbCall("Financeiro") {
        val existing = transactionDao.getById(transactionId)
            ?: throw IllegalStateException("Lançamento não encontrado.")
        val now = DateTimeUtils.nowEpochMillis()
        lateinit var updatedTx: TransactionEntity
        database.withTransaction {
            val nextStatus = if (existing.status == FinancialStatus.SETTLED) {
                if (existing.dueAt != null && existing.dueAt < DateTimeUtils.localDateToStartOfDayEpoch(DateTimeUtils.todayLocalDate())) {
                    FinancialStatus.OVERDUE
                } else {
                    FinancialStatus.PENDING
                }
            } else {
                FinancialStatus.SETTLED
            }
            updatedTx = existing.copy(
                status = nextStatus,
                settledAt = if (nextStatus == FinancialStatus.SETTLED) now else null,
                updatedAt = now
            )
            transactionDao.upsert(updatedTx)
            if (existing.isTicketObligation && existing.eventId != null) {
                syncPrimitives.syncEventTicketStatusFromTransactionsInternal(existing.eventId, now)
            }
            core.recordAudit(
                "Transaction",
                transactionId,
                if (nextStatus == FinancialStatus.SETTLED) "Marcado como realizado" else "Reaberto como pendente",
                "${existing.description} · ${DateTimeUtils.formatBrl(existing.amountCents)}"
            )
        }
        syncPrimitives.syncTransactionReminder(updatedTx, overrideMinutesBefore = null)
        core.notifyWidgetsChanged()
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = core.safeDbCall("Financeiro") {
        val existing = transactionDao.getById(transactionId)
        syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, transactionId)
        database.withTransaction {
            transactionDao.deleteById(transactionId)
            if (existing != null) {
                if (existing.isTicketObligation && existing.eventId != null) {
                    syncPrimitives.syncEventTicketStatusFromTransactionsInternal(existing.eventId, DateTimeUtils.nowEpochMillis())
                }
                core.recordAudit(
                    "Transaction",
                    transactionId,
                    "Lançamento excluído",
                    "${existing.description} · ${DateTimeUtils.formatBrl(existing.amountCents)}"
                )
            }
        }
        core.notifyWidgetsChanged()
    }

    suspend fun saveCreditCard(
        id: String? = null,
        name: String,
        institution: String = "",
        totalLimitCents: Long,
        availableLimitCents: Long,
        closingDay: Int,
        dueDay: Int,
        colorHex: String = "#9A9A9A",
        notes: String = ""
    ): Result<String> = core.safeDbCall("Cartões") {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "O nome do cartão é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { creditCardDao.getById(it) }
        val cardId = existing?.id ?: UUID.randomUUID().toString()
        creditCardDao.upsert(
            CreditCardEntity(
                id = cardId,
                name = cleanName,
                institution = institution.trim(),
                totalLimitCents = totalLimitCents.coerceAtLeast(0L),
                availableLimitCents = availableLimitCents.coerceAtLeast(0L),
                closingDay = closingDay.coerceIn(1, 31),
                dueDay = dueDay.coerceIn(1, 31),
                colorHex = colorHex.ifBlank { "#9A9A9A" },
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        cardId
    }

    suspend fun deleteCreditCard(cardId: String): Result<Unit> = core.safeDbCall("Cartões") {
        val statements = statementDao.getAllOnce().filter { it.creditCardId == cardId }
        statements.forEach { stmt ->
            syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.STATEMENT, stmt.id)
        }
        creditCardDao.deleteById(cardId)
    }

    suspend fun payCreditCardStatement(statementId: String): Result<Unit> = core.safeDbCall("Faturas") {
        val stmt = statementDao.getById(statementId)
            ?: throw IllegalStateException("Fatura não encontrada.")
        val now = DateTimeUtils.nowEpochMillis()
        var affectedTxIds: List<String> = emptyList()
        database.withTransaction {
            val linkedTx = transactionDao.getByStatementId(statementId)
            val total = linkedTx
                .filter { it.type == TransactionType.EXPENSE && it.status != FinancialStatus.CANCELLED }
                .sumOf { it.amountCents }

            val affectedEvents = linkedTx.mapNotNull { if (it.isTicketObligation) it.eventId else null }.toSet()

            linkedTx.forEach { tx ->
                if (tx.status != FinancialStatus.CANCELLED && tx.status != FinancialStatus.SETTLED) {
                    transactionDao.upsert(
                        tx.copy(
                            status = FinancialStatus.SETTLED,
                            settledAt = now,
                            updatedAt = now
                        )
                    )
                    affectedTxIds = affectedTxIds + tx.id
                }
            }
            affectedEvents.forEach { evId ->
                syncPrimitives.syncEventTicketStatusFromTransactionsInternal(evId, now)
            }
            statementDao.upsert(
                stmt.copy(
                    status = StatementStatus.PAID,
                    paidAt = now,
                    paidAmountCents = total,
                    updatedAt = now
                )
            )
            core.recordAudit(
                "CreditCardStatement",
                statementId,
                "Fatura paga (sem duplicar compras)",
                "Competência ${stmt.yearMonth} · ${DateTimeUtils.formatBrl(total)}"
            )
        }
        syncPrimitives.cancelFinancialRemindersForSource(ReminderSourceType.STATEMENT, statementId)
        affectedTxIds.forEach { txId ->
            syncPrimitives.cancelFinancialRemindersForSource(ReminderSourceType.TRANSACTION, txId)
        }
        core.notifyWidgetsChanged()
    }

    suspend fun closeCreditCardStatement(statementId: String): Result<Unit> = core.safeDbCall("Faturas") {
        val stmt = statementDao.getById(statementId)
            ?: throw IllegalStateException("Fatura não encontrada.")
        statementDao.upsert(
            stmt.copy(
                status = StatementStatus.CLOSED,
                updatedAt = DateTimeUtils.nowEpochMillis()
            )
        )
        core.notifyWidgetsChanged()
    }

    suspend fun createInstallmentPurchase(
        description: String,
        totalAmountCents: Long,
        installmentsCount: Int,
        firstDueDate: LocalDate,
        creditCardId: String?,
        categoryId: String?,
        projectId: String? = null,
        eventId: String? = null,
        notes: String = ""
    ): Result<String> = core.safeDbCall("Parcelamentos") {
        val cleanDesc = description.trim()
        require(cleanDesc.isNotEmpty()) { "A descrição do parcelamento é obrigatória." }
        require(totalAmountCents > 0L) { "O valor total deve ser maior que zero." }
        val count = installmentsCount.coerceIn(2, 120)
        val now = DateTimeUtils.nowEpochMillis()
        val purchaseId = UUID.randomUUID().toString()
        val baseInstallment = totalAmountCents / count
        val remainder = totalAmountCents % count

        var generatedTransactions: List<TransactionEntity> = emptyList()
        database.withTransaction {
            installmentPurchaseDao.upsert(
                InstallmentPurchaseEntity(
                    id = purchaseId,
                    description = cleanDesc,
                    totalAmountCents = totalAmountCents,
                    installmentsCount = count,
                    installmentAmountCents = baseInstallment,
                    firstDueAt = DateTimeUtils.localDateTimeToEpoch(firstDueDate, LocalTime.of(12, 0)),
                    creditCardId = creditCardId,
                    categoryId = categoryId,
                    eventId = eventId,
                    projectId = projectId,
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )

            generatedTransactions = (1..count).map { number ->
                val dueDate = firstDueDate.plusMonths((number - 1).toLong())
                val dueEpoch = DateTimeUtils.localDateTimeToEpoch(dueDate, LocalTime.of(12, 0))
                val amount = baseInstallment + if (number == 1) remainder else 0L
                val stmtId = if (creditCardId != null) {
                    syncPrimitives.ensureStatementForCardAndDate(creditCardId, dueEpoch, now)?.id
                } else null

                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    type = TransactionType.EXPENSE,
                    description = "$cleanDesc ($number/$count)",
                    amountCents = amount,
                    categoryId = categoryId,
                    status = FinancialStatus.PENDING,
                    paymentMethod = if (creditCardId != null) PaymentMethod.CREDIT_CARD else PaymentMethod.OTHER,
                    occurredAt = now,
                    dueAt = dueEpoch,
                    projectId = projectId,
                    eventId = eventId,
                    creditCardId = creditCardId,
                    statementId = stmtId,
                    installmentPurchaseId = purchaseId,
                    installmentNumber = number,
                    installmentsTotal = count,
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            }
            transactionDao.insertAll(generatedTransactions)
            core.recordAudit(
                "InstallmentPurchase",
                purchaseId,
                "Parcelamento criado",
                "$cleanDesc · ${count}x · ${DateTimeUtils.formatBrl(totalAmountCents)}"
            )
        }
        generatedTransactions.forEach { syncPrimitives.syncTransactionReminder(it, overrideMinutesBefore = null) }
        core.notifyWidgetsChanged()
        purchaseId
    }

    suspend fun settleAllRemainingInstallments(purchaseId: String): Result<Unit> =
        core.safeDbCall("Parcelamentos") {
            val now = DateTimeUtils.nowEpochMillis()
            var settledIds: List<String> = emptyList()
            database.withTransaction {
                val items = transactionDao.getByInstallmentPurchaseId(purchaseId)
                val affectedEvents = items.mapNotNull { if (it.isTicketObligation) it.eventId else null }.toSet()
                items.filter { it.status != FinancialStatus.SETTLED && it.status != FinancialStatus.CANCELLED }
                    .forEach { tx ->
                        transactionDao.upsert(
                            tx.copy(
                                status = FinancialStatus.SETTLED,
                                settledAt = now,
                                updatedAt = now
                            )
                        )
                        settledIds = settledIds + tx.id
                    }
                affectedEvents.forEach { evId ->
                    syncPrimitives.syncEventTicketStatusFromTransactionsInternal(evId, now)
                }
                core.recordAudit("InstallmentPurchase", purchaseId, "Parcelamento quitado", "Parcelas restantes liquidadas")
            }
            settledIds.forEach { txId ->
                syncPrimitives.cancelFinancialRemindersForSource(ReminderSourceType.TRANSACTION, txId)
            }
            core.notifyWidgetsChanged()
        }

    suspend fun deleteInstallmentPurchase(purchaseId: String): Result<Unit> =
        core.safeDbCall("Parcelamentos") {
            val now = DateTimeUtils.nowEpochMillis()
            val items = transactionDao.getByInstallmentPurchaseId(purchaseId)
            val nonSettled = items.filter { it.status != FinancialStatus.SETTLED }
            nonSettled.forEach { syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, it.id) }

            database.withTransaction {
                val affectedEvents = items.mapNotNull { if (it.isTicketObligation) it.eventId else null }.toSet()
                transactionDao.deleteNonSettledByInstallmentPurchase(purchaseId)
                transactionDao.unlinkInstallmentPurchase(purchaseId, now)
                installmentPurchaseDao.deleteById(purchaseId)
                affectedEvents.forEach { evId ->
                    syncPrimitives.syncEventTicketStatusFromTransactionsInternal(evId, now)
                }
                core.recordAudit(
                    "InstallmentPurchase",
                    purchaseId,
                    "Parcelamento excluído",
                    "Parcelas em aberto removidas; parcelas já pagas preservadas no histórico."
                )
            }
            core.notifyWidgetsChanged()
        }
}
