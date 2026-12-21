package com.nexus.app

import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.crm.searchCrmLeads
import com.nexus.app.ui.screens.home.buildBriefingHeadlineSummary
import com.nexus.app.ui.screens.home.isNightReviewWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotyrSearchAndBriefingUnitTests {

    @Test
    fun `searches CRM leads ignoring accents and matching phone digits`() {
        val leads = listOf(
            NotyrCrmLead(
                id = "a",
                name = "João Gonçalves",
                company = "Clínica São Paulo",
                phone = "(11) 99888-7766",
                status = "Proposta",
                nextStep = "Enviar revisão do orçamento"
            ),
            NotyrCrmLead(
                id = "b",
                name = "Marina Costa",
                company = "Studio Norte",
                phone = "(21) 98765-4321",
                status = "Novo",
                nextStep = "Ligar sexta"
            )
        )

        assertTrue(searchCrmLeads(leads, "   ").isEmpty())
        assertEquals(listOf("a"), searchCrmLeads(leads, "joao goncalves").map { it.id })
        assertEquals(listOf("a"), searchCrmLeads(leads, "clinica sao").map { it.id })
        assertEquals(listOf("b"), searchCrmLeads(leads, "987654321").map { it.id })
        assertEquals(listOf("a"), searchCrmLeads(leads, "orcamento").map { it.id })
    }

    @Test
    fun `switches briefing window to night review from 19h onwards`() {
        assertFalse(isNightReviewWindow(8))
        assertFalse(isNightReviewWindow(17))
        assertFalse(isNightReviewWindow(18))
        assertTrue(isNightReviewWindow(19))
        assertTrue(isNightReviewWindow(22))
    }

    @Test
    fun `builds readable briefing headline summary with real metrics or free-day fallback`() {
        val busy = buildBriefingHeadlineSummary(
            todayTasksCount = 3,
            overdueTasksCount = 1,
            todayAppointmentsCount = 2,
            billsDueAmountCents = 15000L,
            activeCrmCount = 4
        )
        assertTrue(busy.contains("3 tarefa(s) hoje"))
        assertTrue(busy.contains("1 atrasada(s)"))
        assertTrue(busy.contains("2 compromisso(s)"))
        assertTrue(busy.contains("4 lead(s) CRM"))

        val free = buildBriefingHeadlineSummary(0, 0, 0, 0L, 0)
        assertTrue(free.contains("Dia livre"))
    }
}
