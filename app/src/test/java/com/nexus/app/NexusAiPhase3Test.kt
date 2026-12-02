package com.nexus.app

import com.nexus.app.data.ai.AiCategoryHint
import com.nexus.app.data.ai.AiDiscretionConfig
import com.nexus.app.data.ai.AiPersonalMemory
import com.nexus.app.data.ai.AiPromptContext
import com.nexus.app.data.ai.GeminiSmartInputEngine
import com.nexus.app.data.ai.InMemoryAiPreferencesStore
import com.nexus.app.data.ai.NexusGeminiClient
import com.nexus.app.data.ai.NexusGeminiQueryClient
import com.nexus.app.data.ai.NexusGeminiSchemas
import com.nexus.app.data.ai.NexusOfflineSmartParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class NexusAiPhase3Test {

    private val refDate = LocalDate.of(2026, 12, 1) // Terça-feira
    private val refNow = ZonedDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneId.of("America/Sao_Paulo"))

    @Test
    fun personalMemory_clampsTo800LinesAndRespectsEnabledToggle() {
        val raw900Lines = (1..900).joinToString("\n") { "Linha $it de preferencia" }
        val sanitized = AiPersonalMemory.sanitize(raw900Lines)
        assertEquals(AiPersonalMemory.MAX_LINES, sanitized.lines().size)

        val enabledMem = AiPersonalMemory(enabled = true, content = sanitized)
        assertEquals(800, enabledMem.lineCount)
        assertTrue(enabledMem.isActive)
        assertTrue(enabledMem.effectiveContentForPrompt().contains("Linha 800"))
        assertFalse(enabledMem.effectiveContentForPrompt().contains("Linha 801"))

        val disabledMem = enabledMem.copy(enabled = false)
        assertFalse(disabledMem.isActive)
        assertEquals("", disabledMem.effectiveContentForPrompt())

        val store = InMemoryAiPreferencesStore()
        store.savePersonalMemory(AiPersonalMemory(enabled = true, allowExternalAssistant = false, content = raw900Lines))
        assertEquals(800, store.loadPersonalMemory().lineCount)
        assertFalse(store.loadPersonalMemory().allowExternalAssistant)
    }

    @Test
    fun personalMemory_isInjectedIntoBothStructuredInputAndPrivateQueryInstructions() {
        val memoryText = "- Cartao roxo significa Nubank.\n- Academia e sempre Compromisso."
        val context = AiPromptContext(
            categoryHints = listOf(AiCategoryHint("Alimentação", "FINANCE")),
            creditCardNames = listOf("Nubank"),
            personalMemoryText = memoryText
        )

        val inputInstruction = NexusGeminiSchemas.buildStructuredInputSystemInstruction(refNow, context)
        assertTrue(inputInstruction.contains("<memoria_pessoal>"))
        assertTrue(inputInstruction.contains("Cartao roxo significa Nubank."))

        val queryClient = NexusGeminiQueryClient(NexusGeminiClient())
        val queryInstruction = queryClient.buildQuerySystemInstruction(
            now = refNow,
            discretionConfig = AiDiscretionConfig(),
            personalMemoryText = memoryText
        )
        assertTrue(queryInstruction.contains("<memoria_pessoal>"))
        assertTrue(queryInstruction.contains("Academia e sempre Compromisso."))
    }

    @Test
    fun offlineParser_handlesExplicitPrefixesMultiLineWithoutMixingDomains() {
        val context = AiPromptContext(
            categoryHints = listOf(
                AiCategoryHint("Alimentação", "FINANCE"),
                AiCategoryHint("Saúde", "APPOINTMENT")
            ),
            creditCardNames = listOf("Nubank", "Inter")
        )
        val prompt = """
            Tarefa: revisar apresentação até sexta (slides, revisar números, enviar PDF) prioridade alta
            Compromisso: dentista amanhã das 14h às 15h30 na Av. Paulista, 1000
            Evento: show do Coldplay dia 20/12 às 20h no Morumbi (levar ingresso)
            Gasto: R$ 1.250,90 no mercado hoje no Nubank
            Receita: R$ 1.200 pix freela
        """.trimIndent()

        val plan = GeminiSmartInputEngine.parseOfflineFallback(prompt, refDate, context)

        assertEquals(1, plan.tasks.size)
        val task = plan.tasks.first()
        assertEquals("HIGH", task.priority)
        assertEquals("2026-12-04", task.dueDateIso)
        assertEquals(listOf("Slides", "Revisar números", "Enviar PDF"), task.subtasks)

        assertEquals(1, plan.appointments.size)
        val appt = plan.appointments.first()
        assertEquals("2026-12-02", appt.dateIso)
        assertEquals("14:00", appt.startTime)
        assertEquals("15:30", appt.endTime)
        assertTrue(appt.location.contains("Av. Paulista, 1000"))

        assertEquals(1, plan.events.size)
        val ev = plan.events.first()
        assertEquals("2026-12-20", ev.dateIso)
        assertEquals("20:00", ev.startTime)
        assertEquals(listOf("Levar ingresso"), ev.checklist)

        assertEquals(2, plan.transactions.size)
        val expense = plan.transactions[0]
        assertEquals("EXPENSE", expense.type)
        assertEquals(125090L, expense.amountCents)
        assertEquals("CREDIT_CARD", expense.paymentMethod)
        assertEquals("Nubank", expense.creditCardName)
        assertEquals("Alimentação", expense.categoryName)

        val income = plan.transactions[1]
        assertEquals("INCOME", income.type)
        assertEquals(120000L, income.amountCents)
        assertEquals("PIX", income.paymentMethod)
    }

    @Test
    fun offlineParser_doesNotTurnTaskWithDeadlineIntoAppointmentAndPreservesNaturalConjunctions() {
        val singleTask = GeminiSmartInputEngine.parseOfflineFallback(
            "Comprar arroz e feijão até sexta",
            refDate
        )
        assertEquals(1, singleTask.tasks.size)
        assertEquals(0, singleTask.appointments.size)
        assertTrue(singleTask.tasks.first().title.lowercase().contains("arroz e feij"))
        assertEquals("2026-12-04", singleTask.tasks.first().dueDateIso)

        val multiInline = GeminiSmartInputEngine.parseOfflineFallback(
            "Gastei R$ 35 no uber e tenho dentista amanhã às 15h e tarefa: revisar contrato",
            refDate
        )
        assertEquals(1, multiInline.transactions.size)
        assertEquals(3500L, multiInline.transactions.first().amountCents)
        assertEquals(1, multiInline.appointments.size)
        assertEquals("15:00", multiInline.appointments.first().startTime)
        assertEquals(1, multiInline.tasks.size)
        assertTrue(multiInline.tasks.first().title.lowercase().contains("revisar contrato"))
    }

    @Test
    fun offlineParser_parsesBrazilianCurrencyFormatsAccurately() {
        assertEquals(125090L, NexusOfflineSmartParser.parseBrazilianAmountCents("1.250,90"))
        assertEquals(120000L, NexusOfflineSmartParser.parseBrazilianAmountCents("1.200"))
        assertEquals(4550L, NexusOfflineSmartParser.parseBrazilianAmountCents("45,50"))
        assertEquals(8000L, NexusOfflineSmartParser.parseBrazilianAmountCents("80"))
    }
}
