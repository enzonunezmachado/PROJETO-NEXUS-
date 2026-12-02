package com.nexus.app

import com.nexus.app.data.ai.AiDiscretionConfig
import com.nexus.app.data.ai.AiPrivacyMasker
import com.nexus.app.data.ai.NexusAiQueryTools
import com.nexus.app.data.ai.NexusGeminiClient
import com.nexus.app.data.ai.NexusGeminiQueryClient
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class NexusAiPhase2Test {

    private val client = NexusGeminiClient()

    @Test
    fun parseAvailableModelsJson_filtersIncompatibleAndPicksNewestStableFlash() {
        val raw = """
            {
              "models": [
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Embedding",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-1.5-flash",
                  "displayName": "Gemini 1.5 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash-lite",
                  "displayName": "Gemini 2.5 Flash-Lite",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.5-flash",
                  "displayName": "Gemini 3.5 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-pro",
                  "displayName": "Gemini 2.5 Pro",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/imagen-3.0-generate-002",
                  "displayName": "Imagen 3",
                  "supportedGenerationMethods": ["generateContent"]
                }
              ]
            }
        """.trimIndent()

        val models = client.parseAvailableModelsJson(raw)
        val ids = models.map { it.id }

        assertFalse(ids.contains("text-embedding-004"))
        assertFalse(ids.contains("gemini-1.5-flash"))
        assertFalse(ids.contains("imagen-3.0-generate-002"))
        assertTrue(ids.contains("gemini-2.5-flash"))
        assertTrue(ids.contains("gemini-3.5-flash"))

        val best = NexusGeminiClient.pickBestFlashModel(models)
        assertEquals("gemini-3.5-flash", best?.id)
    }

    @Test
    fun privacyMasker_masksDiscreetModeKeywordsAndSensitiveCategories() {
        val baseConfig = AiDiscretionConfig(
            discreetModeEnabled = false,
            sensitiveKeywords = listOf("terapia", "psicologo", "medico"),
            sensitiveCategoryNames = listOf("Saúde")
        )

        val (maskedKeyword, wasMasked1) = AiPrivacyMasker.maskTitle(
            originalTitle = "Sessão de psicólogo",
            fallbackLabel = "Compromisso privado",
            config = baseConfig
        )
        assertTrue(wasMasked1)
        assertEquals("Compromisso privado", maskedKeyword)

        val (maskedCategory, wasMasked2) = AiPrivacyMasker.maskTitle(
            originalTitle = "Retorno Dr. Carlos",
            categoryName = "Saúde",
            fallbackLabel = "Compromisso privado",
            config = baseConfig
        )
        assertTrue(wasMasked2)
        assertEquals("Compromisso privado", maskedCategory)

        val (normalTitle, wasMasked3) = AiPrivacyMasker.maskTitle(
            originalTitle = "Reunião de Sprint",
            categoryName = "Trabalho",
            fallbackLabel = "Compromisso privado",
            config = baseConfig
        )
        assertFalse(wasMasked3)
        assertEquals("Reunião de Sprint", normalTitle)

        val fullDiscreet = baseConfig.copy(discreetModeEnabled = true)
        val (allMasked, wasMasked4) = AiPrivacyMasker.maskTitle(
            originalTitle = "Reunião de Sprint",
            categoryName = "Trabalho",
            fallbackLabel = "Compromisso privado",
            config = fullDiscreet
        )
        assertTrue(wasMasked4)
        assertEquals("Compromisso privado", allMasked)
    }

    @Test
    fun computeFreeSlots_mergesOverlappingBlocksAndRespectsAllDay() {
        val busy = listOf(
            LocalTime.of(9, 0) to LocalTime.of(10, 30),
            LocalTime.of(10, 0) to LocalTime.of(11, 30),
            LocalTime.of(14, 0) to LocalTime.of(16, 0)
        )
        val free = NexusAiQueryTools.computeFreeSlots(
            busyBlocks = busy,
            dayStart = LocalTime.of(8, 0),
            dayEnd = LocalTime.of(20, 0)
        )

        assertEquals(
            listOf(
                LocalTime.of(8, 0) to LocalTime.of(9, 0),
                LocalTime.of(11, 30) to LocalTime.of(14, 0),
                LocalTime.of(16, 0) to LocalTime.of(20, 0)
            ),
            free
        )

        val allDay = NexusAiQueryTools.computeFreeSlots(
            busyBlocks = emptyList(),
            allDayBlocked = true
        )
        assertTrue(allDay.isEmpty())
    }

    @Test
    fun queryClient_declaresAllFourSurgicalLocalToolsAndTemporalContext() {
        val queryClient = NexusGeminiQueryClient(client)
        val declarations = queryClient.buildToolDeclarations()
            .first().jsonObject["functionDeclarations"]!!.jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }

        assertEquals(
            listOf(
                NexusAiQueryTools.TOOL_AGENDA_PERIODO,
                NexusAiQueryTools.TOOL_HORARIOS_LIVRES,
                NexusAiQueryTools.TOOL_RESUMO_FINANCEIRO,
                NexusAiQueryTools.TOOL_TAREFAS_FILTRO
            ),
            declarations
        )

        val now = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneId.of("America/Sao_Paulo"))
        val sys = queryClient.buildQuerySystemInstruction(now, AiDiscretionConfig(discreetModeEnabled = true))
        assertTrue(sys.contains("2026-12-02"))
        assertTrue(sys.contains("America/Sao_Paulo"))
        assertTrue(sys.contains("Modo Discreto"))
    }
}
