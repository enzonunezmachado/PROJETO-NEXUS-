package com.nexus.app

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.FinanceRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class NotyrFinanceDuplicateUnitTests {

    private fun sampleTx(
        id: String,
        description: String,
        amountCents: Long,
        date: LocalDate,
        type: TransactionType = TransactionType.EXPENSE,
        status: FinancialStatus = FinancialStatus.SETTLED
    ): TransactionEntity = TransactionEntity(
        id = id,
        type = type,
        description = description,
        amountCents = amountCents,
        categoryId = null,
        status = status,
        paymentMethod = PaymentMethod.PIX,
        occurredAt = DateTimeUtils.startOfDayEpoch(date),
        dueAt = DateTimeUtils.startOfDayEpoch(date),
        settledAt = if (status == FinancialStatus.SETTLED) DateTimeUtils.startOfDayEpoch(date) else null,
        creditCardId = null,
        statementId = null,
        createdAt = 1L,
        updatedAt = 1L
    )

    @Test
    fun `detects duplicate with accents and nearby date within 3 days`() {
        val baseDate = LocalDate.of(2026, 12, 18)
        val existing = listOf(
            sampleTx(id = "tx-1", description = "Almoço Executivo", amountCents = 42_50L, date = baseDate)
        )

        val duplicate = FinanceRules.findPotentialDuplicateTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 42_50L,
            description = "almoco",
            targetDate = baseDate.plusDays(2),
            existingTransactions = existing
        )

        assertEquals("tx-1", duplicate?.id)
    }

    @Test
    fun `ignores transactions outside date window`() {
        val baseDate = LocalDate.of(2026, 12, 18)
        val existing = listOf(
            sampleTx(id = "tx-1", description = "Uber Centro", amountCents = 28_00L, date = baseDate)
        )

        val duplicate = FinanceRules.findPotentialDuplicateTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 28_00L,
            description = "Uber Centro",
            targetDate = baseDate.plusDays(7),
            existingTransactions = existing
        )

        assertNull(duplicate)
    }

    @Test
    fun `ignores cancelled transactions and self id when editing`() {
        val baseDate = LocalDate.of(2026, 12, 18)
        val existing = listOf(
            sampleTx(
                id = "tx-cancelled",
                description = "Academia",
                amountCents = 120_00L,
                date = baseDate,
                status = FinancialStatus.CANCELLED
            ),
            sampleTx(
                id = "tx-self",
                description = "Academia",
                amountCents = 120_00L,
                date = baseDate,
                status = FinancialStatus.SETTLED
            )
        )

        val duplicate = FinanceRules.findPotentialDuplicateTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 120_00L,
            description = "Academia",
            targetDate = baseDate,
            existingTransactions = existing,
            excludeId = "tx-self"
        )

        assertNull(duplicate)
    }

    @Test
    fun `does not flag unrelated description with generic pix keyword`() {
        val baseDate = LocalDate.of(2026, 12, 18)
        val existing = listOf(
            sampleTx(id = "tx-1", description = "Pix Padaria", amountCents = 30_00L, date = baseDate)
        )

        val duplicate = FinanceRules.findPotentialDuplicateTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 30_00L,
            description = "Pix Farmácia",
            targetDate = baseDate,
            existingTransactions = existing
        )

        assertNull(duplicate)
    }
}
