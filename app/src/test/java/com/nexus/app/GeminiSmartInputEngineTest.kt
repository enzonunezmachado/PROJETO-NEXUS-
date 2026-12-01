package com.nexus.app

import com.nexus.app.data.ai.GeminiSmartInputEngine
import com.nexus.app.data.ai.SmartPlanSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GeminiSmartInputEngineTest {

    private val refDate = LocalDate.of(2026, 12, 1) // Terça-feira

    @Test
    fun parseGeminiJsonPlan_handlesMarkdownFencesAndAllEntityTypes() {
        val raw = """
            ```json
            {
              "tasks": [
                {
                  "title": "Revisar slides de compiladores",
                  "dueDateIso": "2026-12-03",
                  "dueTime": "18:30",
                  "priority": "HIGH",
                  "subtasks": ["Slides 4", "Slides 5"]
                }
              ],
              "appointments": [
                {
                  "title": "Treino A - Peito",
                  "dateIso": "2026-12-07",
                  "startTime": "18:00",
                  "endTime": "19:00",
                  "checklist": ["Supino Inclinado", "Crucifixo"],
                  "recurrenceWeeklyDay": "MONDAY"
                }
              ],
              "events": [
                {
                  "name": "Almoço na casa da vó",
                  "dateIso": "2026-12-06",
                  "startTime": "12:30",
                  "endTime": "15:00",
                  "locationName": "Casa da Vó",
                  "checklist": ["Levar sobremesa"],
                  "imageKeywords": "cozy family lunch coffee"
                }
              ],
              "transactions": [
                {
                  "description": "Mercado da semana",
                  "type": "EXPENSE",
                  "amountCents": 14590,
                  "dateIso": "2026-12-01"
                }
              ]
            }
            ```
        """.trimIndent()

        val plan = GeminiSmartInputEngine.parseGeminiJsonPlan(raw, refDate)

        assertEquals(SmartPlanSource.GEMINI_FLASH, plan.source)
        assertEquals(1, plan.tasks.size)
        assertEquals("HIGH", plan.tasks.first().priority)
        assertEquals(listOf("Slides 4", "Slides 5"), plan.tasks.first().subtasks)

        assertEquals(1, plan.appointments.size)
        assertEquals("MONDAY", plan.appointments.first().recurrenceWeeklyDay)
        assertEquals(2, plan.appointments.first().checklist.size)

        assertEquals(1, plan.events.size)
        assertEquals("cozy family lunch coffee", plan.events.first().imageKeywords)

        assertEquals(1, plan.transactions.size)
        assertEquals(14590L, plan.transactions.first().amountCents)
        assertEquals(4, plan.totalSelectedCount)
    }

    @Test
    fun parseOfflineFallback_extractsWorkoutsChecklistsAndRecurringRun() {
        val prompt =
            "Segunda treino de peito (Supino Inclinado, Crucifixo, Elevação Lateral, Tríceps Corda), " +
                "terça costas, quarta perna, corridinha recorrente toda quinta 07h."

        val plan = GeminiSmartInputEngine.parseOfflineFallback(prompt, refDate)

        assertEquals(SmartPlanSource.OFFLINE_FALLBACK, plan.source)
        assertEquals(4, plan.appointments.size)

        val chestDay = plan.appointments[0]
        assertTrue(chestDay.title.lowercase().contains("treino de peito"))
        assertEquals(4, chestDay.checklist.size)
        assertEquals("Supino Inclinado", chestDay.checklist.first())

        val runDay = plan.appointments[3]
        assertEquals("07:00", runDay.startTime)
        assertEquals("THURSDAY", runDay.recurrenceWeeklyDay)
    }

    @Test
    fun parseOfflineFallback_extractsEventWithImageKeywordsAndTransaction() {
        val prompt =
            "Domingo 12:30 almoço na casa da vó (levar sobremesa, passar na padaria), " +
                "gastei R$ 45,90 no mercado hoje"

        val plan = GeminiSmartInputEngine.parseOfflineFallback(prompt, refDate)

        assertEquals(1, plan.events.size)
        val lunch = plan.events.first()
        assertEquals("12:30", lunch.startTime)
        assertEquals(2, lunch.checklist.size)
        assertTrue(lunch.imageKeywords.isNotBlank())

        assertEquals(1, plan.transactions.size)
        val tx = plan.transactions.first()
        assertEquals("EXPENSE", tx.type)
        assertEquals(4590L, tx.amountCents)
        assertNotNull(tx.dateIso)
    }
}
