package com.nexus.app

import com.nexus.app.core.BrlAmountValidationResult
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class NexusE0ValidationAndFilterUnitTests {

    @Test
    fun `parseBrlToCents rejects malformed numeric strings and handles negative and zero`() {
        assertNull(DateTimeUtils.parseBrlToCents("NaN"))
        assertNull(DateTimeUtils.parseBrlToCents("Infinity"))
        assertNull(DateTimeUtils.parseBrlToCents("12f"))
        assertNull(DateTimeUtils.parseBrlToCents("12d"))
        assertNull(DateTimeUtils.parseBrlToCents("1e5"))
        assertNull(DateTimeUtils.parseBrlToCents("12,3,4"))
        assertNull(DateTimeUtils.parseBrlToCents("1.2.3"))

        assertEquals(-25050L, DateTimeUtils.parseBrlToCents("-250,50"))
        assertEquals(0L, DateTimeUtils.parseBrlToCents("0,00"))
    }

    @Test
    fun `validateBrlAmountInput rejects malformed input without falling back to zero`() {
        val malformed = DateTimeUtils.validateBrlAmountInput(
            raw = "abc12",
            allowBlankAsZero = true,
            allowZero = true,
            allowNegative = true
        )
        assertTrue(malformed is BrlAmountValidationResult.Invalid)

        val blankDisallowed = DateTimeUtils.validateBrlAmountInput(
            raw = "   ",
            allowBlankAsZero = false,
            allowZero = true
        )
        assertTrue(blankDisallowed is BrlAmountValidationResult.Invalid)

        val blankAllowed = DateTimeUtils.validateBrlAmountInput(
            raw = "",
            allowBlankAsZero = true,
            allowZero = true
        )
        assertEquals(BrlAmountValidationResult.Valid(0L), blankAllowed)
    }

    @Test
    fun `validateBrlAmountInput enforces positive and negative bounds`() {
        val zeroRejected = DateTimeUtils.validateBrlAmountInput(
            raw = "0,00",
            allowBlankAsZero = false,
            allowZero = false
        )
        assertTrue(zeroRejected is BrlAmountValidationResult.Invalid)

        val minPositive = DateTimeUtils.validateBrlAmountInput(
            raw = "0,01",
            allowBlankAsZero = false,
            allowZero = false
        )
        assertEquals(BrlAmountValidationResult.Valid(1L), minPositive)

        val negativeRejected = DateTimeUtils.validateBrlAmountInput(
            raw = "-10,00",
            allowNegative = false
        )
        assertTrue(negativeRejected is BrlAmountValidationResult.Invalid)

        val negativeAllowed = DateTimeUtils.validateBrlAmountInput(
            raw = "-10,00",
            allowNegative = true
        )
        assertEquals(BrlAmountValidationResult.Valid(-1000L), negativeAllowed)
    }

    @Test
    fun `agenda expand filters by category even when kindFilter is null`() {
        val day = LocalDate.of(2026, 12, 1)
        val window = DateRange(day, day)
        val finCat = CategoryEntity(
            id = "c-fin",
            name = "Moradia",
            colorHex = "#F59E0B",
            scope = CategoryScope.FINANCE,
            createdAt = 1L,
            updatedAt = 1L
        )
        val taskCat = CategoryEntity(
            id = "c-task",
            name = "Trabalho",
            colorHex = "#60A5FA",
            scope = CategoryScope.TASK,
            createdAt = 1L,
            updatedAt = 1L
        )
        val appt = AppointmentEntity(
            id = "a1",
            title = "Reunião",
            startAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(9, 0)),
            endAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(10, 0)),
            categoryId = "c-task",
            createdAt = 1L,
            updatedAt = 1L
        )
        val task = TaskEntity(
            id = "t1",
            title = "Enviar relatório",
            status = TaskStatus.NOT_STARTED,
            dueAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(14, 0)),
            hasDueTime = true,
            categoryId = "c-task",
            createdAt = 1L,
            updatedAt = 1L
        )
        val tx = TransactionEntity(
            id = "tx1",
            type = TransactionType.EXPENSE,
            description = "Aluguel",
            amountCents = 150000L,
            status = FinancialStatus.PENDING,
            paymentMethod = PaymentMethod.PIX,
            occurredAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(12, 0)),
            dueAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(12, 0)),
            categoryId = "c-fin",
            createdAt = 1L,
            updatedAt = 1L
        )

        val sources = AgendaSources(
            appointments = listOf(appt),
            tasks = listOf(task),
            transactions = listOf(tx),
            categories = listOf(finCat, taskCat)
        )

        val filtered = AgendaEngine.expand(
            window = window,
            sources = sources,
            filters = AgendaFilters(kindFilter = null, categoryId = "c-fin"),
            today = day,
            nowEpoch = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(8, 0))
        )

        assertEquals(1, filtered.size)
        assertEquals("tx1", filtered.first().sourceId)
        assertEquals("c-fin", filtered.first().categoryId)
    }
}
