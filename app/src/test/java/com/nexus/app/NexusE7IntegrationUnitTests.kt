package com.nexus.app

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.RecurrenceDomain
import com.nexus.app.domain.model.RecurrenceExceptionType
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaSourceType
import com.nexus.app.domain.rules.AgendaSources
import com.nexus.app.domain.rules.DateRange
import com.nexus.app.ui.screens.editors.buildFinalChecklistDrafts
import com.nexus.app.ui.screens.editors.hasTaskChecklistDraftChanges
import com.nexus.app.ui.screens.editors.hasTaskChecklistStructureChanged
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.TimeZone

class NexusE7IntegrationUnitTests {

    private var savedDefaultTimeZone: TimeZone? = null

    @Before
    fun captureTimeZone() {
        savedDefaultTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))
    }

    @After
    fun restoreTimeZone() {
        savedDefaultTimeZone?.let { TimeZone.setDefault(it) }
    }

    // --- INT-01: Projeção direta de AgendaOccurrence via AgendaEngine ---

    @Test
    fun `AgendaEngine toAppointmentItem preserves overrides and metadata for virtual recurring appointment`() {
        val day = LocalDate.of(2026, 12, 7)
        val startAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(14, 0))
        val endAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(15, 0))
        val category = CategoryEntity(
            id = "cat-work",
            name = "Trabalho",
            colorHex = "#4C8BF5",
            scope = CategoryScope.APPOINTMENT,
            createdAt = 1L,
            updatedAt = 1L
        )
        val recurrence = TaskRecurrenceEntity(
            id = "rec-appt-1",
            title = "Daily Sync",
            description = "Original desc",
            categoryId = category.id,
            hasDueTime = true,
            dueTimeMinutesOfDay = 14 * 60,
            frequency = TaskRecurrenceFrequency.WEEKLY,
            startDateIso = "2026-12-07",
            domain = RecurrenceDomain.APPOINTMENT,
            durationMillis = 3_600_000L,
            location = "Sala A",
            link = "https://meet.example/orig",
            templateSubtasksJson = "[\"Pauta 1\",\"Pauta 2\"]",
            createdAt = 1L,
            updatedAt = 1L
        )
        val exception = RecurrenceExceptionEntity(
            id = "ex-1",
            recurrenceId = recurrence.id,
            occurrenceDateIso = "2026-12-07",
            exceptionType = RecurrenceExceptionType.OVERRIDE,
            overrideTitle = "Sync com Cliente",
            overrideDescription = "Desc alterada",
            overrideLocation = "Sala B",
            overrideLink = "https://meet.example/override",
            createdAt = 2L,
            updatedAt = 2L
        )
        val existingOverlap = AppointmentEntity(
            id = "appt-overlap",
            title = "Call 1:1",
            startAt = startAt,
            endAt = endAt,
            createdAt = 1L,
            updatedAt = 1L
        )
        val sources = AgendaSources(
            appointments = listOf(existingOverlap),
            categories = listOf(category),
            taskRecurrences = listOf(recurrence),
            recurrenceExceptions = listOf(exception)
        )

        val occurrences = AgendaEngine.expand(
            window = DateRange(day, day),
            sources = sources,
            filters = AgendaFilters(showPaid = true),
            today = day,
            nowEpoch = startAt - 60_000L
        )
        val virtualOcc = occurrences.firstOrNull {
            it.sourceType == AgendaSourceType.APPOINTMENT && it.isVirtualRecurrence
        }
        assertNotNull(virtualOcc)

        val mapped = AgendaEngine.toAppointmentItem(virtualOcc!!, sources)
        assertNotNull(mapped)
        assertEquals("Sync com Cliente", mapped!!.appointment.title)
        assertEquals("Desc alterada", mapped.appointment.description)
        assertEquals("Sala B", mapped.appointment.location)
        assertEquals("https://meet.example/override", mapped.appointment.link)
        assertEquals(category, mapped.category)
        assertTrue(mapped.isVirtualRecurrence)
        assertEquals(listOf("Call 1:1"), mapped.conflictTitles)
        assertEquals(2, mapped.checklistTotalCount)
    }

    @Test
    fun `AgendaEngine toVirtualEventWithDetails resolves card and category for virtual recurring event`() {
        val day = LocalDate.of(2026, 12, 10)
        val startAt = DateTimeUtils.localDateTimeToEpoch(day, LocalTime.of(20, 0))
        val category = CategoryEntity(
            id = "cat-ev",
            name = "Shows",
            colorHex = "#34C759",
            scope = CategoryScope.EVENT,
            createdAt = 1L,
            updatedAt = 1L
        )
        val card = CreditCardEntity(
            id = "card-1",
            name = "Black Card",
            createdAt = 1L,
            updatedAt = 1L
        )
        val recurrence = TaskRecurrenceEntity(
            id = "rec-ev-1",
            title = "Clube de Jazz",
            categoryId = category.id,
            hasDueTime = true,
            dueTimeMinutesOfDay = 20 * 60,
            frequency = TaskRecurrenceFrequency.MONTHLY,
            startDateIso = "2026-12-10",
            domain = RecurrenceDomain.EVENT,
            durationMillis = 7_200_000L,
            locationName = "Blue Note",
            creditCardId = card.id,
            createdAt = 1L,
            updatedAt = 1L
        )
        val sources = AgendaSources(
            categories = listOf(category),
            creditCards = listOf(card),
            taskRecurrences = listOf(recurrence)
        )

        val occ = AgendaEngine.expand(
            window = DateRange(day, day),
            sources = sources,
            filters = AgendaFilters(showPaid = true),
            today = day,
            nowEpoch = startAt - 60_000L
        ).firstOrNull { it.sourceType == AgendaSourceType.EVENT && it.isVirtualRecurrence }

        assertNotNull(occ)
        val eventDetails = AgendaEngine.toVirtualEventWithDetails(occ!!, sources)
        assertNotNull(eventDetails)
        assertEquals("Clube de Jazz", eventDetails!!.event.name)
        assertEquals("Blue Note", eventDetails.event.locationName)
        assertEquals(category, eventDetails.category)
        assertEquals(card, eventDetails.creditCard)
    }

    // --- INT-03: Draft de subtarefas no editor só persiste ao salvar e dispara descarte ---

    @Test
    fun `INT-03 toggling subtask in draft marks editor dirty without altering structure or persisting early`() {
        val initial = listOf<Triple<String?, String, Boolean>>(
            Triple("sub-1", "Comprar passagens", false),
            Triple("sub-2", "Reservar hotel", false)
        )
        val toggledDraft = listOf<Triple<String?, String, Boolean>>(
            Triple("sub-1", "Comprar passagens", true),
            Triple("sub-2", "Reservar hotel", false)
        )

        assertFalse(hasTaskChecklistDraftChanges(initial, initial, ""))
        assertTrue(hasTaskChecklistDraftChanges(initial, toggledDraft, ""))
        assertFalse(hasTaskChecklistStructureChanged(initial, toggledDraft, ""))

        val dirtyPendingInput = hasTaskChecklistDraftChanges(initial, initial, "Levar documento")
        assertTrue(dirtyPendingInput)
        assertTrue(hasTaskChecklistStructureChanged(initial, initial, "Levar documento"))

        val committed = buildFinalChecklistDrafts(toggledDraft, "  Levar documento  ")
        assertEquals(3, committed.size)
        assertEquals(Triple("sub-1", "Comprar passagens", true), committed[0])
        assertEquals(Triple(null, "Levar documento", false), committed[2])
    }
}
