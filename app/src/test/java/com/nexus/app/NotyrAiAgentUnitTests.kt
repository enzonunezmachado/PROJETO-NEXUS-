package com.nexus.app

import com.nexus.app.data.ai.AiChatActionKind
import com.nexus.app.data.ai.AiChatMessage
import com.nexus.app.data.ai.AiChatRole
import com.nexus.app.data.ai.AiChatSession
import com.nexus.app.data.ai.NexusAiAgentEngine
import com.nexus.app.data.ai.NexusAiChatStore
import com.nexus.app.data.ai.NexusAiQueryTools
import com.nexus.app.data.ai.NexusGeminiClient
import com.nexus.app.data.ai.NexusGeminiQueryClient
import com.nexus.app.data.ai.SmartEventDraft
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.ai.SmartTransactionDraft
import com.nexus.app.domain.model.FinancialStatus
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NotyrAiAgentUnitTests {

    @Test
    fun plannedFinanceSafety_marksFutureAndBatchTransactionsAsPlannedAndUnselected() {
        val today = LocalDate.of(2026, 6, 10)
        val tripPlan = SmartInputPlan(
            events = listOf(
                SmartEventDraft(name = "Jantar em Gramado", dateIso = "2026-07-15")
            ),
            transactions = listOf(
                SmartTransactionDraft(
                    description = "Hotel Gramado",
                    amountCents = 120_000L,
                    dateIso = "2026-07-15",
                    status = "SETTLED",
                    selected = true
                )
            )
        )

        val safePlan = NexusAiAgentEngine.applyPlannedFinanceSafety(tripPlan, today = today)
        assertEquals(1, safePlan.transactions.size)
        val tx = safePlan.transactions.first()
        assertEquals(FinancialStatus.PLANNED.name, tx.status)
        assertFalse("Lançamento previsto de viagem deve vir desmarcado por padrão", tx.selected)
        assertTrue(safePlan.notice.orEmpty().contains("Previsto"))
    }

    @Test
    fun plannedFinanceSafety_keepsSingleTodayExpenseSelectedAsSettled() {
        val today = LocalDate.of(2026, 6, 10)
        val singleToday = SmartInputPlan(
            transactions = listOf(
                SmartTransactionDraft(
                    description = "Almoço",
                    amountCents = 4_500L,
                    dateIso = "2026-06-10",
                    status = "SETTLED",
                    selected = true
                )
            )
        )

        val safePlan = NexusAiAgentEngine.applyPlannedFinanceSafety(singleToday, today = today)
        val tx = safePlan.transactions.first()
        assertEquals("SETTLED", tx.status)
        assertTrue(tx.selected)
    }

    @Test
    fun directTaskCommandDetection_handlesCompleteAndPostponeWithoutTriggeringOnQuestions() {
        val complete = NexusAiAgentEngine.detectDirectTaskCommand(
            rawText = "Conclui a tarefa enviar contrato",
            normalized = NexusAiAgentEngine.normalize("Conclui a tarefa enviar contrato")
        )
        assertNotNull(complete)
        assertEquals(AiChatActionKind.COMPLETE_TASK, complete?.first)
        assertEquals("enviar contrato", complete?.second)

        val postpone = NexusAiAgentEngine.detectDirectTaskCommand(
            rawText = "Adia revisar slides para amanhã",
            normalized = NexusAiAgentEngine.normalize("Adia revisar slides para amanhã")
        )
        assertNotNull(postpone)
        assertEquals(AiChatActionKind.POSTPONE_TASK_TOMORROW, postpone?.first)
        assertEquals("revisar slides", postpone?.second)

        val question = NexusAiAgentEngine.detectDirectTaskCommand(
            rawText = "Quais tarefas devo concluir hoje?",
            normalized = NexusAiAgentEngine.normalize("Quais tarefas devo concluir hoje?")
        )
        assertNull(question)
    }

    @Test
    fun memoryExtraction_capturesIncrementalPersonalPreference() {
        val raw = "Lembra que eu prefiro treinar às 7h da manhã"
        val fact = NexusAiAgentEngine.extractMemoryFact(raw, NexusAiAgentEngine.normalize(raw))
        assertEquals("eu prefiro treinar às 7h da manhã", fact)
    }

    @Test
    fun rollingSummary_compactsOlderMessagesWhenChatExceedsThreshold() {
        val messages = (1..20).map { idx ->
            AiChatMessage(
                role = if (idx % 2 == 1) AiChatRole.USER else AiChatRole.ASSISTANT,
                text = "Mensagem de planejamento número $idx sobre viagem e restaurantes"
            )
        }
        val session = AiChatSession(messages = messages)
        val updated = NexusAiChatStore.updateRollingSummaryIfNeeded(session)

        assertTrue(updated.rollingSummary.isNotBlank())
        assertEquals(20 - NexusAiChatStore.RECENT_WINDOW_MESSAGES, updated.summarizedMessageCount)
        assertEquals(20, updated.messages.size)
        assertTrue(updated.title.startsWith("Mensagem de planejamento"))
    }

    @Test
    fun agentToolDeclarations_includeCrmToolWhenEnabledAndPreserveDefault4Tools() {
        val queryClient = NexusGeminiQueryClient(NexusGeminiClient())

        val defaultNames = queryClient.buildToolDeclarations(includeCrmTool = false)
            .first().jsonObject["function_declarations"]!!.jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(4, defaultNames.size)
        assertFalse(defaultNames.contains(NexusAiQueryTools.TOOL_CRM_LEADS))

        val agentNames = queryClient.buildToolDeclarations(includeCrmTool = true)
            .first().jsonObject["function_declarations"]!!.jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(6, agentNames.size)
        assertTrue(agentNames.contains(NexusAiQueryTools.TOOL_CRM_LEADS))
        assertTrue(agentNames.contains(NexusAiQueryTools.TOOL_TREINO_HABITOS))
    }
}
