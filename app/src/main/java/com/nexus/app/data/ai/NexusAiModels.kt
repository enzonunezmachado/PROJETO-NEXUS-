package com.nexus.app.data.ai

import kotlinx.serialization.Serializable
import java.util.UUID

enum class SmartPlanSource(val label: String) {
    GEMINI_FLASH("Gemini Flash"),
    OFFLINE_FALLBACK("Parser Local Offline")
}

enum class NexusAiTabMode(val label: String) {
    SMART_INPUT("Criar"),
    PRIVATE_QUERY("Consultar")
}

@Serializable
data class SmartTaskDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val dueDateIso: String? = null,
    val dueTime: String? = null,
    val priority: String = "NORMAL",
    val categoryName: String = "",
    val notes: String = "",
    val subtasks: List<String> = emptyList(),
    val selected: Boolean = true
)

@Serializable
data class SmartAppointmentDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val dateIso: String,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val location: String = "",
    val link: String = "",
    val categoryName: String = "",
    val notes: String = "",
    val checklist: List<String> = emptyList(),
    val recurrenceWeeklyDay: String? = null,
    val selected: Boolean = true
)

@Serializable
data class SmartEventDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val dateIso: String,
    val startTime: String = "12:00",
    val endTime: String = "14:00",
    val locationName: String = "",
    val address: String = "",
    val city: String = "",
    val officialLink: String = "",
    val mapsUrl: String = "",
    val categoryName: String = "",
    val notes: String = "",
    val checklist: List<String> = emptyList(),
    val imageKeywords: String = "",
    val suggestedCoverUri: String? = null,
    val useMonochromeCover: Boolean = true,
    val selected: Boolean = true
)

@Serializable
data class SmartTransactionDraft(
    val id: String = UUID.randomUUID().toString(),
    val description: String,
    val type: String = "EXPENSE",
    val amountCents: Long,
    val dateIso: String,
    val categoryName: String = "",
    val paymentMethod: String = "PIX",
    val creditCardName: String = "",
    val status: String = "SETTLED",
    val notes: String = "",
    val selected: Boolean = true
)

data class SmartInputPlan(
    val tasks: List<SmartTaskDraft> = emptyList(),
    val appointments: List<SmartAppointmentDraft> = emptyList(),
    val events: List<SmartEventDraft> = emptyList(),
    val transactions: List<SmartTransactionDraft> = emptyList(),
    val source: SmartPlanSource = SmartPlanSource.OFFLINE_FALLBACK,
    val modelUsed: String? = null,
    val notice: String? = null
) {
    val totalSelectedCount: Int
        get() = tasks.count { it.selected } +
            appointments.count { it.selected } +
            events.count { it.selected } +
            transactions.count { it.selected }

    val isEmpty: Boolean
        get() = tasks.isEmpty() && appointments.isEmpty() && events.isEmpty() && transactions.isEmpty()
}

/**
 * Contexto mínimo e seguro enviado à IA: contém apenas nomes e tipos (escopos),
 * nunca saldos, limites, faturas ou dados sensíveis do usuário.
 */
data class AiCategoryHint(
    val name: String,
    val scope: String
)

data class AiPromptContext(
    val categoryHints: List<AiCategoryHint> = emptyList(),
    val creditCardNames: List<String> = emptyList(),
    val personalMemoryText: String = ""
)

data class AiInlineImage(
    val mimeType: String = "image/jpeg",
    val base64Data: String
)

data class AiPersonalMemory(
    val enabled: Boolean = true,
    val allowExternalAssistant: Boolean = false,
    val content: String = ""
) {
    val lineCount: Int
        get() = if (content.isBlank()) 0 else content.lines().size

    val charCount: Int
        get() = content.length

    val isActive: Boolean
        get() = enabled && content.isNotBlank()

    fun effectiveContentForPrompt(): String {
        if (!enabled || content.isBlank()) return ""
        return sanitize(content)
    }

    companion object {
        const val MAX_LINES = 800
        const val MAX_CHARS = 32_000

        fun sanitize(raw: String): String {
            val normalizedNewlines = raw.replace("\r\n", "\n").replace("\r", "\n")
            val clampedLines = normalizedNewlines.lines().take(MAX_LINES).joinToString("\n")
            return if (clampedLines.length > MAX_CHARS) {
                clampedLines.take(MAX_CHARS)
            } else {
                clampedLines
            }
        }

        val SAMPLE_TEMPLATE = """
            # Perfil e preferências (NEXUS IA)
            - Idioma: português do Brasil, respostas curtas e diretas.
            - Quando eu citar "cartão principal" ou "roxo", usar o cartão Nubank.
            - Gastos de mercado, padaria e iFood vão na categoria Alimentação.
            - Uber e gasolina vão na categoria Transporte.

            # Regras de classificação
            - Academia, dentista, médico, reuniões e aulas são sempre Compromissos.
            - Shows, viagens, festas, aniversários e jogos são sempre Eventos.
            - Lembretes de fazer/enviar/revisar/estudar são sempre Tarefas.

            # Rotina e contexto pessoal
            - Horário comercial padrão: 09:00 às 18:00.
            - Evite sugerir horários livres antes das 08:00.
        """.trimIndent()
    }
}

@Serializable
data class AiAvailableModel(
    val id: String,
    val displayName: String = id
)

data class AiModelPreferences(
    val autoSelectFlash: Boolean = true,
    val selectedModelId: String = NexusGeminiClient.DEFAULT_MODEL,
    val cachedModels: List<AiAvailableModel> = emptyList()
)

data class AiDiscretionConfig(
    val discreetModeEnabled: Boolean = false,
    val sensitiveKeywords: List<String> = DEFAULT_SENSITIVE_KEYWORDS,
    val sensitiveCategoryNames: List<String> = emptyList()
) {
    companion object {
        val DEFAULT_SENSITIVE_KEYWORDS = listOf(
            "terapia",
            "psicologo",
            "psiquiatra",
            "medico",
            "exame",
            "particular",
            "privado",
            "sigiloso",
            "senha"
        )
    }
}

enum class AiErrorKind {
    INVALID_API_KEY,
    QUOTA_EXCEEDED,
    NO_INTERNET,
    TIMEOUT,
    MODEL_UNAVAILABLE,
    BAD_REQUEST,
    EMPTY_RESPONSE,
    SERVER_ERROR,
    UNKNOWN
}

class AiException(
    val kind: AiErrorKind,
    val userMessage: String,
    val httpCode: Int? = null,
    val technicalDetail: String? = null,
    cause: Throwable? = null
) : Exception(userMessage, cause)

sealed interface AiAnalysisOutcome {
    data class Success(val plan: SmartInputPlan) : AiAnalysisOutcome
    data class Failure(
        val error: AiException,
        val canUseOfflineFallback: Boolean = true
    ) : AiAnalysisOutcome
}

data class AiExecutedToolBadge(
    val toolName: String,
    val summaryLabel: String
)

data class AiQueryAnswer(
    val answerText: String,
    val modelUsed: String,
    val executedTools: List<AiExecutedToolBadge> = emptyList(),
    val maskedItemsCount: Int = 0,
    val discreetModeWasActive: Boolean = false
)

sealed interface AiQueryOutcome {
    data class Success(val answer: AiQueryAnswer) : AiQueryOutcome
    data class Failure(val error: AiException) : AiQueryOutcome
}

data class AiConnectionTestResult(
    val success: Boolean,
    val modelName: String,
    val latencyMs: Long,
    val message: String,
    val errorKind: AiErrorKind? = null,
    val availableModels: List<AiAvailableModel> = emptyList()
)

data class AiApplyPlanSummary(
    val savedTasks: Int = 0,
    val savedAppointments: Int = 0,
    val savedEvents: Int = 0,
    val savedTransactions: Int = 0,
    val failedCount: Int = 0
) {
    val totalSaved: Int
        get() = savedTasks + savedAppointments + savedEvents + savedTransactions

    fun toUserMessage(): String {
        val parts = buildList {
            if (savedAppointments > 0) add("$savedAppointments compromisso(s)")
            if (savedEvents > 0) add("$savedEvents evento(s)")
            if (savedTasks > 0) add("$savedTasks tarefa(s)")
            if (savedTransactions > 0) add("$savedTransactions lançamento(s)")
        }
        return when {
            parts.isNotEmpty() && failedCount > 0 ->
                "Salvos pela IA: ${parts.joinToString(", ")} ($failedCount item(ns) falharam)."
            parts.isNotEmpty() ->
                "Salvos pela IA: ${parts.joinToString(", ")}"
            else ->
                "Nenhum item foi salvo."
        }
    }
}
