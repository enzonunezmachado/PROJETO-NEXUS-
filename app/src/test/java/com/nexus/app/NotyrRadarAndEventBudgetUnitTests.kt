package com.nexus.app

import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.crm.resolveRadarCrmLeads
import com.nexus.app.data.events.evaluateEventBudget
import com.nexus.app.data.events.parseBrlInputToCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotyrRadarAndEventBudgetUnitTests {

    @Test
    fun `prioritizes active CRM leads with next step and excludes closed or lost`() {
        val leads = listOf(
            NotyrCrmLead(id = "1", name = "Fechado", status = "Fechado", nextStep = "Já pago", updatedAt = 5000L),
            NotyrCrmLead(id = "2", name = "Perdido", status = "Perdido", nextStep = "Recusou", updatedAt = 4000L),
            NotyrCrmLead(id = "3", name = "Sem passo recente", status = "Novo", nextStep = "", updatedAt = 9000L),
            NotyrCrmLead(id = "4", name = "Com passo antigo", status = "Proposta", nextStep = "Cobrar retorno", updatedAt = 1000L),
            NotyrCrmLead(id = "5", name = "Com passo novo", status = "Em contato", nextStep = "Enviar link", updatedAt = 3000L),
            NotyrCrmLead(id = "6", name = "Outro sem passo", status = "Aguardando", nextStep = "", updatedAt = 2000L)
        )

        val radar = resolveRadarCrmLeads(leads, maxItems = 3)
        assertEquals(listOf("5", "4", "3"), radar.map { it.id })
    }

    @Test
    fun `parses Brazilian and decimal currency inputs into cents`() {
        assertEquals(125050L, parseBrlInputToCents("1.250,50"))
        assertEquals(30000L, parseBrlInputToCents("R$ 300"))
        assertEquals(8990L, parseBrlInputToCents("89,90"))
        assertEquals(12050L, parseBrlInputToCents("120.50"))
        assertNull(parseBrlInputToCents("-50,00"))
        assertNull(parseBrlInputToCents("abc"))
        assertNull(parseBrlInputToCents(""))
    }

    @Test
    fun `evaluates event budget normal, near-limit, and over-budget states`() {
        val healthy = evaluateEventBudget(
            plannedBudgetCents = 100000L,
            estimatedSpentCents = 50000L,
            paidSpentCents = 30000L
        )
        assertEquals(20000L, healthy.pendingSpentCents)
        assertEquals(50000L, healthy.remainingCents)
        assertFalse(healthy.isNearLimit)
        assertFalse(healthy.isOverBudget)

        val near = evaluateEventBudget(
            plannedBudgetCents = 100000L,
            estimatedSpentCents = 90000L,
            paidSpentCents = 90000L
        )
        assertTrue(near.isNearLimit)
        assertFalse(near.isOverBudget)
        assertEquals(10000L, near.remainingCents)

        val over = evaluateEventBudget(
            plannedBudgetCents = 100000L,
            estimatedSpentCents = 125000L,
            paidSpentCents = 80000L
        )
        assertTrue(over.isOverBudget)
        assertFalse(over.isNearLimit)
        assertEquals(-25000L, over.remainingCents)
        assertEquals(45000L, over.pendingSpentCents)
        assertEquals(1f, over.usageFraction, 0.001f)
    }
}
