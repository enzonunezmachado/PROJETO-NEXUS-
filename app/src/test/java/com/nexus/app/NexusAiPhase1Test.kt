package com.nexus.app

import com.nexus.app.data.ai.AiErrorKind
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.NexusGeminiClient
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.ZoneId
import java.time.ZonedDateTime

class NexusAiPhase1Test {

    private val client = NexusGeminiClient()

    @Test
    fun systemInstruction_includesTemporalContextAndOnlySafeNames() {
        val categories = listOf(
            CategoryEntity("cat-1", "Alimentação", "#FFFFFF", CategoryScope.FINANCE, true, 0L, 0L),
            CategoryEntity("cat-2", "Faculdade", "#FFFFFF", CategoryScope.TASK, false, 0L, 0L)
        )
        val cards = listOf(
            CreditCardEntity(
                id = "card-1",
                name = "Nubank Ultravioleta",
                institution = "Nubank",
                totalLimitCents = 1_500_000L,
                availableLimitCents = 987_654L,
                closingDay = 5,
                dueDay = 12,
                notes = "Senha secreta 9999",
                createdAt = 0L,
                updatedAt = 0L
            )
        )

        val safeContext = NexusAiService.buildSafePromptContext(categories, cards)
        val now = ZonedDateTime.of(2026, 12, 2, 14, 30, 0, 0, ZoneId.of("America/Sao_Paulo"))
        val instruction = client.buildStructuredInputSystemInstruction(now, safeContext)

        assertTrue(instruction.contains("2026-12-02"))
        assertTrue(instruction.contains("WEDNESDAY"))
        assertTrue(instruction.contains("America/Sao_Paulo"))
        assertTrue(instruction.contains("Alimentação (FINANCE)"))
        assertTrue(instruction.contains("Faculdade (TASK)"))
        assertTrue(instruction.contains("Nubank Ultravioleta"))

        // Garantia de privacidade: nenhum saldo, limite ou anotação de cartão vai no contexto
        assertFalse(instruction.contains("1500000"))
        assertFalse(instruction.contains("987654"))
        assertFalse(instruction.contains("Senha secreta"))
    }

    @Test
    fun responseSchema_containsAllFourCoreCollections() {
        val schema = client.buildSmartInputResponseSchema()
        val props = schema["properties"]?.jsonObject
        assertNotNull(props)
        assertTrue(props!!.containsKey("tasks"))
        assertTrue(props.containsKey("appointments"))
        assertTrue(props.containsKey("events"))
        assertTrue(props.containsKey("transactions"))
    }

    @Test
    fun errorClassification_mapsHttpAndNetworkErrorsToClearPtBr() {
        val invalidKey = client.classifyHttpError(403, """{"error":{"status":"PERMISSION_DENIED","message":"API key not valid"}}""")
        assertEquals(AiErrorKind.INVALID_API_KEY, invalidKey.kind)
        assertTrue(invalidKey.userMessage.contains("inválida", ignoreCase = true))

        val quota = client.classifyHttpError(429, """{"error":{"status":"RESOURCE_EXHAUSTED"}}""")
        assertEquals(AiErrorKind.QUOTA_EXCEEDED, quota.kind)
        assertTrue(quota.userMessage.contains("429"))

        val timeout = client.classifyThrowable(SocketTimeoutException("read timed out"))
        assertEquals(AiErrorKind.TIMEOUT, timeout.kind)
        assertTrue(timeout.userMessage.contains("Tempo esgotado", ignoreCase = true))

        val noInternet = client.classifyThrowable(UnknownHostException("generativelanguage.googleapis.com"))
        assertEquals(AiErrorKind.NO_INTERNET, noInternet.kind)
        assertTrue(noInternet.userMessage.contains("internet", ignoreCase = true))
    }

    @Test
    fun domainResolution_matchesCategoriesCardsAndPaymentMethodsAccurately() {
        val categories = listOf(
            CategoryEntity("c-task", "Saúde", "#FFF", CategoryScope.TASK, false, 0L, 0L),
            CategoryEntity("c-fin", "Saúde", "#FFF", CategoryScope.FINANCE, false, 0L, 0L),
            CategoryEntity("c-food", "Alimentação", "#FFF", CategoryScope.FINANCE, true, 0L, 0L)
        )
        val cards = listOf(
            CreditCardEntity("card-nu", "Nubank", "Nu Pagamentos", 0L, 0L, 10, 17, "#FFF", "", 0L, 0L),
            CreditCardEntity("card-itau", "Itaú Black", "Itaú", 0L, 0L, 10, 17, "#FFF", "", 0L, 0L)
        )

        assertEquals("c-fin", NexusAiService.resolveCategoryId("saude", CategoryScope.FINANCE, categories))
        assertEquals("c-task", NexusAiService.resolveCategoryId("Saúde", CategoryScope.TASK, categories))
        assertEquals("c-food", NexusAiService.resolveCategoryId("alimentacao", CategoryScope.FINANCE, categories))

        assertEquals("card-nu", NexusAiService.resolveCreditCardId("nubank", cards))
        assertEquals("card-itau", NexusAiService.resolveCreditCardId("Itau", cards))

        assertEquals(PaymentMethod.CREDIT_CARD, NexusAiService.resolvePaymentMethod("", hasResolvedCreditCard = true))
        assertEquals(PaymentMethod.CREDIT_CARD, NexusAiService.resolvePaymentMethod("cartão de crédito", hasResolvedCreditCard = false))
        assertEquals(PaymentMethod.DEBIT, NexusAiService.resolvePaymentMethod("débito", hasResolvedCreditCard = false))
        assertEquals(FinancialStatus.PENDING, NexusAiService.resolveFinancialStatus("PENDING"))
        assertEquals(FinancialStatus.SETTLED, NexusAiService.resolveFinancialStatus("SETTLED"))
    }
}
