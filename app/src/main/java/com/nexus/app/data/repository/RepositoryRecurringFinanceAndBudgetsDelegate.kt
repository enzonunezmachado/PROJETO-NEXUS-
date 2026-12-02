package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.BudgetEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.FinanceRules
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

internal class RepositoryRecurringFinanceAndBudgetsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val syncPrimitives: RepositorySyncPrimitives
) {
    private val recurringRuleDao = database.recurringRuleDao()
    private val transactionDao = database.transactionDao()
    private val loanDao = database.loanDao()
    private val budgetDao = database.budgetDao()
    private val financialGoalDao = database.financialGoalDao()

    suspend fun saveRecurringRule(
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
        notes: String = ""
    ): Result<String> = core.safeDbCall("Contas Recorrentes") {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "O título da recorrência é obrigatório." }
        require(amountCents > 0L) { "O valor deve ser maior que zero." }
        val now = DateTimeUtils.nowEpochMillis()
        val ruleId = UUID.randomUUID().toString()
        val rule = RecurringRuleEntity(
            id = ruleId,
            title = cleanTitle,
            type = type,
            amountCents = amountCents,
            categoryId = categoryId,
            paymentMethod = paymentMethod,
            creditCardId = if (paymentMethod == PaymentMethod.CREDIT_CARD) creditCardId else null,
            frequency = frequency,
            customIntervalDays = customIntervalDays.coerceAtLeast(1),
            startAt = DateTimeUtils.localDateTimeToEpoch(startDate, LocalTime.of(9, 0)),
            endAt = endDate?.let { DateTimeUtils.localDateToEndOfDayEpoch(it) },
            maxOccurrences = maxOccurrences?.coerceAtLeast(1),
            isActive = true,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        var createdTransactions: List<TransactionEntity> = emptyList()
        database.withTransaction {
            recurringRuleDao.upsert(rule)
            createdTransactions = generateOccurrencesForRuleInternal(rule, now)
        }
        createdTransactions.forEach { syncPrimitives.syncTransactionReminder(it, overrideMinutesBefore = null) }
        core.notifyWidgetsChanged()
        ruleId
    }

    suspend fun generateAllUpcomingRecurringOccurrences(): Result<Unit> =
        core.safeDbCall("Contas Recorrentes") {
            val now = DateTimeUtils.nowEpochMillis()
            val rules = recurringRuleDao.getAllOnce().filter { it.isActive }
            var createdTransactions: List<TransactionEntity> = emptyList()
            database.withTransaction {
                rules.forEach { rule ->
                    createdTransactions = createdTransactions + generateOccurrencesForRuleInternal(rule, now)
                }
            }
            createdTransactions.forEach { syncPrimitives.syncTransactionReminder(it, overrideMinutesBefore = null) }
            if (createdTransactions.isNotEmpty()) {
                core.notifyWidgetsChanged()
            }
        }

    suspend fun toggleRecurringRuleActive(rule: RecurringRuleEntity): Result<Unit> =
        core.safeDbCall("Contas Recorrentes") {
            val now = DateTimeUtils.nowEpochMillis()
            val updated = rule.copy(
                isActive = !rule.isActive,
                updatedAt = now
            )
            var createdTransactions: List<TransactionEntity> = emptyList()
            database.withTransaction {
                recurringRuleDao.upsert(updated)
                if (updated.isActive) {
                    createdTransactions = generateOccurrencesForRuleInternal(updated, now)
                }
            }
            createdTransactions.forEach { syncPrimitives.syncTransactionReminder(it, overrideMinutesBefore = null) }
            core.notifyWidgetsChanged()
        }

    suspend fun deleteRecurringRule(ruleId: String): Result<Unit> =
        core.safeDbCall("Contas Recorrentes") {
            val now = DateTimeUtils.nowEpochMillis()
            val allTxForRule = transactionDao.getAllOnce().filter { it.recurringRuleId == ruleId }
            val nonSettled = allTxForRule.filter { it.status != FinancialStatus.SETTLED }
            nonSettled.forEach { syncPrimitives.cancelAndDeleteRemindersForSource(ReminderSourceType.TRANSACTION, it.id) }

            database.withTransaction {
                transactionDao.deleteNonSettledByRecurringRule(ruleId)
                transactionDao.unlinkRecurringRule(ruleId, now)
                recurringRuleDao.deleteById(ruleId)
                core.recordAudit(
                    "RecurringRule",
                    ruleId,
                    "Recorrência excluída",
                    "Lançamentos pendentes removidos; histórico liquidado preservado."
                )
            }
            core.notifyWidgetsChanged()
        }

    private suspend fun generateOccurrencesForRuleInternal(
        rule: RecurringRuleEntity,
        now: Long
    ): List<TransactionEntity> {
        val horizonDate = DateTimeUtils.todayLocalDate().plusMonths(6)
        val startDate = DateTimeUtils.epochToLocalDate(rule.startAt)
        val endDate = rule.endAt?.let { DateTimeUtils.epochToLocalDate(it) }
        val maxCap = (rule.maxOccurrences ?: 60).coerceAtMost(60)
        val generated = mutableListOf<TransactionEntity>()

        var index = 0
        var currentDate = startDate
        while (index < maxCap && !currentDate.isAfter(horizonDate)) {
            if (endDate != null && currentDate.isAfter(endDate)) break
            val existing = transactionDao.getRecurringOccurrence(rule.id, index)
            if (existing == null) {
                val dueEpoch = DateTimeUtils.localDateTimeToEpoch(currentDate, LocalTime.of(9, 0))
                val stmtId = if (rule.creditCardId != null) {
                    syncPrimitives.ensureStatementForCardAndDate(rule.creditCardId, dueEpoch, now)?.id
                } else null
                val tx = TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    type = rule.type,
                    description = rule.title,
                    amountCents = rule.amountCents,
                    categoryId = rule.categoryId,
                    status = FinancialStatus.PENDING,
                    paymentMethod = rule.paymentMethod,
                    occurredAt = dueEpoch,
                    dueAt = dueEpoch,
                    creditCardId = rule.creditCardId,
                    statementId = stmtId,
                    recurringRuleId = rule.id,
                    occurrenceIndex = index,
                    notes = rule.notes,
                    createdAt = now,
                    updatedAt = now
                )
                val insertedRow = transactionDao.insertIgnore(tx)
                if (insertedRow != -1L) {
                    generated.add(tx)
                }
            }
            index++
            currentDate = advanceDateByFrequencyImpl(currentDate, rule.frequency, rule.customIntervalDays)
        }
        return generated
    }

    suspend fun saveLoan(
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
        notes: String = ""
    ): Result<String> = core.safeDbCall("Empréstimos") {
        val cleanCreditor = creditor.trim()
        require(cleanCreditor.isNotEmpty()) { "O nome do credor é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { loanDao.getById(it) }
        val loanId = existing?.id ?: UUID.randomUUID().toString()
        loanDao.upsert(
            LoanEntity(
                id = loanId,
                creditor = cleanCreditor,
                originalAmountCents = originalAmountCents.coerceAtLeast(0L),
                contractedAmountCents = contractedAmountCents.coerceAtLeast(0L),
                installmentsTotal = installmentsTotal.coerceAtLeast(1),
                installmentAmountCents = installmentAmountCents.coerceAtLeast(0L),
                paidInstallments = paidInstallments.coerceIn(0, installmentsTotal.coerceAtLeast(1)),
                nextDueAt = nextDueAt,
                remainingBalanceCents = remainingBalanceCents.coerceAtLeast(0L),
                finalDateAt = finalDateAt,
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        loanId
    }

    suspend fun registerLoanInstallmentPaid(loan: LoanEntity, newRemainingBalanceCents: Long): Result<Unit> =
        core.safeDbCall("Empréstimos") {
            val now = DateTimeUtils.nowEpochMillis()
            val nextPaid = (loan.paidInstallments + 1).coerceAtMost(loan.installmentsTotal)
            val nextDue = loan.nextDueAt?.let {
                val d = DateTimeUtils.epochToLocalDate(it).plusMonths(1)
                DateTimeUtils.localDateTimeToEpoch(d, LocalTime.of(12, 0))
            }
            database.withTransaction {
                loanDao.upsert(
                    loan.copy(
                        paidInstallments = nextPaid,
                        remainingBalanceCents = newRemainingBalanceCents.coerceAtLeast(0L),
                        nextDueAt = if (nextPaid >= loan.installmentsTotal) null else nextDue,
                        updatedAt = now
                    )
                )
                core.recordAudit(
                    "Loan",
                    loan.id,
                    "Parcela de empréstimo registrada",
                    "${loan.creditor} · $nextPaid/${loan.installmentsTotal} · Saldo informado: ${DateTimeUtils.formatBrl(newRemainingBalanceCents)}"
                )
            }
        }

    suspend fun deleteLoan(loanId: String): Result<Unit> = core.safeDbCall("Empréstimos") {
        loanDao.deleteById(loanId)
    }

    suspend fun saveBudget(
        categoryId: String,
        yearMonth: String,
        limitCents: Long
    ): Result<Unit> = core.safeDbCall("Orçamentos") {
        require(limitCents > 0L) { "O limite do orçamento deve ser maior que zero." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = budgetDao.getByCategoryAndMonth(categoryId, yearMonth)
        budgetDao.upsert(
            BudgetEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                categoryId = categoryId,
                yearMonth = yearMonth,
                limitCents = limitCents,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteBudget(budgetId: String): Result<Unit> = core.safeDbCall("Orçamentos") {
        budgetDao.deleteById(budgetId)
    }

    suspend fun copyBudgetsFromPreviousMonth(targetMonth: YearMonth): Result<Int> = core.safeDbCall("Orçamentos") {
        val allBudgets = budgetDao.getAllOnce()
        val prevMonthStr = targetMonth.minusMonths(1).toString()
        val hadPrevious = allBudgets.any { it.yearMonth == prevMonthStr }
        if (!hadPrevious) return@safeDbCall -1
        val now = DateTimeUtils.nowEpochMillis()
        val toInsert = FinanceRules.buildCopiedBudgetsForMonth(
            allBudgets = allBudgets,
            targetMonth = targetMonth,
            nowEpochMillis = now
        )
        if (toInsert.isNotEmpty()) {
            budgetDao.insertAll(toInsert)
        }
        toInsert.size
    }

    suspend fun saveFinancialGoal(
        id: String? = null,
        name: String,
        targetAmountCents: Long,
        currentAmountCents: Long,
        deadlineAt: Long?,
        categoryId: String? = null,
        notes: String = ""
    ): Result<String> = core.safeDbCall("Metas Financeiras") {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "O nome da meta é obrigatório." }
        require(targetAmountCents > 0L) { "O valor desejado deve ser maior que zero." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { financialGoalDao.getById(it) }
        val goalId = existing?.id ?: UUID.randomUUID().toString()
        financialGoalDao.upsert(
            FinancialGoalEntity(
                id = goalId,
                name = cleanName,
                targetAmountCents = targetAmountCents,
                currentAmountCents = currentAmountCents.coerceAtLeast(0L),
                deadlineAt = deadlineAt,
                categoryId = categoryId,
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        core.notifyWidgetsChanged()
        goalId
    }

    suspend fun updateFinancialGoalAmount(goal: FinancialGoalEntity, newCurrentCents: Long): Result<Unit> =
        core.safeDbCall("Metas Financeiras") {
            financialGoalDao.upsert(
                goal.copy(
                    currentAmountCents = newCurrentCents.coerceAtLeast(0L),
                    updatedAt = DateTimeUtils.nowEpochMillis()
                )
            )
            core.notifyWidgetsChanged()
        }

    suspend fun deleteFinancialGoal(goalId: String): Result<Unit> = core.safeDbCall("Metas Financeiras") {
        financialGoalDao.deleteById(goalId)
        core.notifyWidgetsChanged()
    }
}
