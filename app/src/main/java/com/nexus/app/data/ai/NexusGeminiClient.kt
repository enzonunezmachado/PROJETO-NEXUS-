package com.nexus.app.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.ZoneId
import java.time.ZonedDateTime

class NexusGeminiClient(
    val defaultModelName: String = DEFAULT_MODEL
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun generateContentUrl(modelId: String): String {
        val clean = modelId.trim().removePrefix("models/").ifEmpty { defaultModelName }
        return "https://generativelanguage.googleapis.com/v1beta/models/$clean:generateContent"
    }

    /**
     * Consulta os modelos Gemini realmente disponíveis para a chave informada (GET /v1beta/models)
     * e retorna apenas modelos de texto compatíveis com generateContent, ordenados por preferência Flash.
     */
    suspend fun listAvailableModels(apiKey: String): List<AiAvailableModel> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw AiException(
                kind = AiErrorKind.INVALID_API_KEY,
                userMessage = "Informe uma chave da API Gemini para consultar os modelos disponíveis."
            )
        }
        val raw = try {
            executeGet(
                url = "https://generativelanguage.googleapis.com/v1beta/models?pageSize=100",
                apiKey = cleanKey,
                connectTimeoutMs = 8_000,
                readTimeoutMs = 12_000
            )
        } catch (err: Throwable) {
            throw classifyThrowable(err)
        }
        parseAvailableModelsJson(raw)
    }

    suspend fun testConnection(
        apiKey: String,
        preferredModelId: String = defaultModelName,
        autoSelectFlash: Boolean = true
    ): AiConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AiConnectionTestResult(
                success = false,
                modelName = preferredModelId,
                latencyMs = 0L,
                message = "Informe uma chave da API Gemini antes de testar a conexão.",
                errorKind = AiErrorKind.INVALID_API_KEY
            )
        }
        val startedAt = System.currentTimeMillis()
        try {
            val discoveredModels = runCatching { listAvailableModels(cleanKey) }.getOrElse { err ->
                val mapped = classifyThrowable(err)
                if (mapped.kind == AiErrorKind.INVALID_API_KEY || mapped.kind == AiErrorKind.NO_INTERNET) {
                    throw mapped
                }
                emptyList()
            }

            val candidateModel = when {
                autoSelectFlash && discoveredModels.isNotEmpty() ->
                    pickBestFlashModel(discoveredModels)?.id ?: preferredModelId
                preferredModelId.isNotBlank() ->
                    preferredModelId.trim().removePrefix("models/")
                else ->
                    defaultModelName
            }

            val pingPayload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", "Responda apenas: OK") })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.0)
                    put("maxOutputTokens", 12)
                })
            }.toString()

            var activeModel = candidateModel
            try {
                executePostForModel(activeModel, cleanKey, pingPayload, connectTimeoutMs = 8_000, readTimeoutMs = 12_000)
            } catch (err: AiException) {
                if (err.kind == AiErrorKind.MODEL_UNAVAILABLE && discoveredModels.isNotEmpty()) {
                    val fallbackModel = discoveredModels.firstOrNull { it.id != activeModel }?.id
                    if (fallbackModel != null) {
                        activeModel = fallbackModel
                        executePostForModel(activeModel, cleanKey, pingPayload, connectTimeoutMs = 8_000, readTimeoutMs = 12_000)
                    } else {
                        throw err
                    }
                } else {
                    throw err
                }
            }

            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val modelsHint = if (discoveredModels.isNotEmpty()) {
                " · ${discoveredModels.size} modelo(s) compatível(is)"
            } else {
                ""
            }
            AiConnectionTestResult(
                success = true,
                modelName = activeModel,
                latencyMs = elapsed,
                message = "Conexão validada com $activeModel (${elapsed} ms)$modelsHint.",
                availableModels = discoveredModels
            )
        } catch (err: Throwable) {
            val mapped = classifyThrowable(err)
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            AiConnectionTestResult(
                success = false,
                modelName = preferredModelId,
                latencyMs = elapsed,
                message = mapped.userMessage,
                errorKind = mapped.kind
            )
        }
    }

    suspend fun generateStructuredPlan(
        prompt: String,
        apiKey: String,
        modelId: String = defaultModelName,
        context: AiPromptContext = AiPromptContext(),
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        image: AiInlineImage? = null
    ): SmartInputPlan = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().removePrefix("models/").ifEmpty { defaultModelName }
        if (cleanKey.isEmpty()) {
            throw AiException(
                kind = AiErrorKind.INVALID_API_KEY,
                userMessage = "Configure sua chave da API Gemini para usar a inteligência artificial na nuvem."
            )
        }
        val cleanPrompt = prompt.trim().ifEmpty {
            "Analise a imagem anexada (comprovante PIX, cupom, print de conversa ou flyer de evento) e extraia os registros reais para o NOTYR sem inventar campos ausentes."
        }
        val systemText = buildStructuredInputSystemInstruction(now = now, context = context)
        val payload = buildJsonObject {
            put("system_instruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemText) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        if (image != null && image.base64Data.isNotBlank()) {
                            add(buildJsonObject {
                                put("inline_data", buildJsonObject {
                                    put("mime_type", image.mimeType)
                                    put("data", image.base64Data)
                                })
                            })
                        }
                        add(buildJsonObject { put("text", cleanPrompt) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.15)
                put("responseMimeType", "application/json")
                put("responseSchema", buildSmartInputResponseSchema())
            })
        }.toString()

        val rawResponse = try {
            executePostForModel(cleanModel, cleanKey, payload, connectTimeoutMs = 10_000, readTimeoutMs = 20_000)
        } catch (err: Throwable) {
            throw classifyThrowable(err)
        }

        val candidateText = extractFirstCandidateText(rawResponse)
            ?: throw AiException(
                kind = AiErrorKind.EMPTY_RESPONSE,
                userMessage = "O Gemini retornou uma resposta vazia. Reformule a frase com um pouco mais de detalhe."
            )

        val parsed = try {
            GeminiSmartInputEngine.parseGeminiJsonPlan(candidateText, now.toLocalDate())
        } catch (err: Throwable) {
            throw AiException(
                kind = AiErrorKind.EMPTY_RESPONSE,
                userMessage = "Não foi possível interpretar a resposta estruturada do Gemini. Tente novamente.",
                technicalDetail = err.message,
                cause = err
            )
        }

        if (parsed.isEmpty) {
            throw AiException(
                kind = AiErrorKind.EMPTY_RESPONSE,
                userMessage = "Nenhum registro (tarefa, compromisso, evento ou lançamento) foi identificado nessa frase."
            )
        }
        parsed.copy(
            source = SmartPlanSource.GEMINI_FLASH,
            modelUsed = cleanModel
        )
    }

    /**
     * Gera um JSON estruturado compacto para renderizacao nativa no Widget Dinamico da NEXUS IA.
     */
    suspend fun generateDynamicWidgetLayout(
        userPrompt: String,
        localSnapshotContext: String,
        apiKey: String,
        modelId: String = defaultModelName
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().removePrefix("models/").ifEmpty { defaultModelName }
        if (cleanKey.isEmpty()) {
            throw AiException(
                kind = AiErrorKind.INVALID_API_KEY,
                userMessage = "Configure sua chave da API Gemini para atualizar o widget dinâmico."
            )
        }
        val systemInstruction = """
            Você é o motor do Widget Dinâmico da tela inicial do app NOTYR.
            Analise o pedido do usuário e os dados locais reais fornecidos no contexto.
            REGRAS ESTRITAS:
            1. Em `headline`, escreva no máximo 1 frase curta e objetiva em português (até 75 caracteres).
            2. Em `featuredEventId`, escolha APENAS um `id` exato de evento presente no contexto (ou null se não fizer sentido). Nunca invente IDs.
            3. Em `taskIds`, selecione até 4 `id`s exatos de tarefas presentes no contexto que melhor atendam ao pedido do usuário. Nunca invente IDs.
            4. Em `highlightChips`, retorne até 3 pílulas curtas (ex: "2 urgentes", "Saldo: R$ 1.850", "Hoje 19:30"), cada uma com até 22 caracteres.
        """.trimIndent()

        val schema = buildJsonObject {
            put("type", "OBJECT")
            put("properties", buildJsonObject {
                put("headline", buildJsonObject { put("type", "STRING") })
                put("featuredEventId", buildJsonObject {
                    put("type", "STRING")
                    put("nullable", true)
                })
                put("taskIds", buildJsonObject {
                    put("type", "ARRAY")
                    put("items", buildJsonObject { put("type", "STRING") })
                })
                put("highlightChips", buildJsonObject {
                    put("type", "ARRAY")
                    put("items", buildJsonObject { put("type", "STRING") })
                })
            })
            put("required", buildJsonArray {
                add(kotlinx.serialization.json.JsonPrimitive("headline"))
                add(kotlinx.serialization.json.JsonPrimitive("taskIds"))
                add(kotlinx.serialization.json.JsonPrimitive("highlightChips"))
            })
        }

        val fullUserMessage = """
            PEDIDO FIXO DO WIDGET:
            ${userPrompt.trim()}

            DADOS LOCAIS DO USUÁRIO:
            $localSnapshotContext
        """.trimIndent()

        val payload = buildJsonObject {
            put("system_instruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemInstruction) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", fullUserMessage) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.15)
                put("responseMimeType", "application/json")
                put("responseSchema", schema)
            })
        }.toString()

        val rawResponse = try {
            executePostForModel(cleanModel, cleanKey, payload, connectTimeoutMs = 10_000, readTimeoutMs = 18_000)
        } catch (err: Throwable) {
            throw classifyThrowable(err)
        }
        extractFirstCandidateText(rawResponse)
            ?: throw AiException(
                kind = AiErrorKind.EMPTY_RESPONSE,
                userMessage = "Resposta vazia ao atualizar widget dinâmico."
            )
    }

    internal fun buildStructuredInputSystemInstruction(
        now: ZonedDateTime,
        context: AiPromptContext
    ): String = NexusGeminiSchemas.buildStructuredInputSystemInstruction(now, context)

    internal fun buildSmartInputResponseSchema(): JsonObject =
        NexusGeminiSchemas.buildSmartInputResponseSchema()

    internal fun executePostForModel(
        modelId: String,
        apiKey: String,
        requestBody: String,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 20_000
    ): String {
        val conn = (URL(generateContentUrl(modelId)).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            conn.outputStream.use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw classifyHttpError(code, responseText, modelId)
            }
            responseText
        } finally {
            conn.disconnect()
        }
    }

    private fun executeGet(
        url: String,
        apiKey: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw classifyHttpError(code, responseText, "models")
            }
            responseText
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseAvailableModelsJson(rawJson: String): List<AiAvailableModel> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val modelsArray = root["models"]?.jsonArray ?: return emptyList()

        val parsed = modelsArray.mapNotNull { el ->
            val obj = el.jsonObject
            val rawName = obj["name"]?.jsonPrimitive?.content.orEmpty()
            val id = rawName.removePrefix("models/").trim()
            if (!isEligibleGeminiTextModel(id)) return@mapNotNull null

            val methods = obj["supportedGenerationMethods"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.content }
                .orEmpty()
            if (!methods.contains("generateContent")) return@mapNotNull null

            val displayName = obj["displayName"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
            AiAvailableModel(id = id, displayName = displayName)
        }.distinctBy { it.id }

        return parsed.sortedWith(
            compareByDescending<AiAvailableModel> { modelPriorityScore(it.id) }
                .thenBy { it.id }
        )
    }

    private fun extractFirstCandidateText(rawResponse: String): String? {
        val root = json.parseToJsonElement(rawResponse).jsonObject
        val parts = root["candidates"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("content")
            ?.jsonObject
            ?.get("parts")
            ?.jsonArray
            ?: return null

        return parts.firstNotNullOfOrNull { part ->
            part.jsonObject["text"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        }
    }

    internal fun classifyHttpError(
        code: Int,
        errorBody: String,
        modelId: String = defaultModelName
    ): AiException {
        val apiErrorMessage = extractApiErrorMessage(errorBody)
        val lower = "$apiErrorMessage $errorBody".lowercase()

        val isInvalidKey = code == 401 ||
            code == 403 ||
            lower.contains("api_key_invalid") ||
            lower.contains("api key not valid") ||
            lower.contains("permission_denied") ||
            lower.contains("unauthenticated")

        return when {
            isInvalidKey -> AiException(
                kind = AiErrorKind.INVALID_API_KEY,
                userMessage = "Chave da API Gemini inválida ou sem permissão (HTTP $code). Confira a chave copiada no Google AI Studio.",
                httpCode = code,
                technicalDetail = apiErrorMessage
            )
            code == 429 || lower.contains("resource_exhausted") || lower.contains("quota") -> AiException(
                kind = AiErrorKind.QUOTA_EXCEEDED,
                userMessage = "Limite de requisições ou cota da API Gemini atingido (HTTP 429). Aguarde um momento e tente novamente.",
                httpCode = code,
                technicalDetail = apiErrorMessage
            )
            code == 404 -> AiException(
                kind = AiErrorKind.MODEL_UNAVAILABLE,
                userMessage = "Modelo '$modelId' não encontrado ou descontinuado nesta conta (HTTP 404). Atualize a lista de modelos ou ative o modo Automático.",
                httpCode = code,
                technicalDetail = apiErrorMessage
            )
            code == 400 -> AiException(
                kind = AiErrorKind.BAD_REQUEST,
                userMessage = "A requisição ao Gemini foi recusada (HTTP 400). Tente reformular sua frase.",
                httpCode = code,
                technicalDetail = apiErrorMessage
            )
            code in 500..599 -> AiException(
                kind = AiErrorKind.SERVER_ERROR,
                userMessage = "Serviço do Gemini temporariamente instável (HTTP $code). Tente novamente em instantes.",
                httpCode = code,
                technicalDetail = apiErrorMessage
            )
            else -> AiException(
                kind = AiErrorKind.UNKNOWN,
                userMessage = "Erro inesperado ao falar com o Gemini (HTTP $code).",
                httpCode = code,
                technicalDetail = apiErrorMessage
            )
        }
    }

    internal fun classifyThrowable(err: Throwable): AiException {
        if (err is AiException) return err
        return when (err) {
            is SocketTimeoutException -> AiException(
                kind = AiErrorKind.TIMEOUT,
                userMessage = "Tempo esgotado aguardando resposta do Gemini. Verifique sua conexão e tente novamente.",
                technicalDetail = err.message,
                cause = err
            )
            is UnknownHostException, is ConnectException, is NoRouteToHostException -> AiException(
                kind = AiErrorKind.NO_INTERNET,
                userMessage = "Sem conexão com a internet. Verifique sua rede ou use o modo offline.",
                technicalDetail = err.message,
                cause = err
            )
            is IOException -> AiException(
                kind = AiErrorKind.NO_INTERNET,
                userMessage = "Falha de rede ao conectar ao Gemini. Verifique sua internet ou tente novamente.",
                technicalDetail = err.message,
                cause = err
            )
            else -> AiException(
                kind = AiErrorKind.UNKNOWN,
                userMessage = "Não foi possível processar com o Gemini agora. Tente novamente.",
                technicalDetail = err.message,
                cause = err
            )
        }
    }

    private fun extractApiErrorMessage(errorBody: String): String {
        if (errorBody.isBlank()) return ""
        return runCatching {
            val root = json.parseToJsonElement(errorBody).jsonObject
            val errObj = root["error"]?.jsonObject ?: return@runCatching ""
            val status = errObj["status"]?.jsonPrimitive?.content.orEmpty()
            val message = errObj["message"]?.jsonPrimitive?.content.orEmpty()
            listOf(status, message).filter { it.isNotBlank() }.joinToString(": ")
        }.getOrDefault("")
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"

        fun isEligibleGeminiTextModel(modelId: String): Boolean {
            val lower = modelId.lowercase()
            if (!lower.startsWith("gemini-")) return false
            val blockedTokens = listOf(
                "embedding", "imagen", "veo", "tts", "audio", "image",
                "vision", "aqa", "bisection", "robotics", "computer-use",
                "gemini-1.0", "gemini-1.5", "gemini-pro-vision"
            )
            return blockedTokens.none { lower.contains(it) }
        }

        fun pickBestFlashModel(models: List<AiAvailableModel>): AiAvailableModel? {
            if (models.isEmpty()) return null
            return models.maxByOrNull { modelPriorityScore(it.id) }
        }

        internal fun modelPriorityScore(modelId: String): Int {
            val lower = modelId.lowercase()
            val versionMatch = Regex("""gemini-(\d+)(?:\.(\d+))?""").find(lower)
            val major = versionMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val minor = versionMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0

            val isFlash = lower.contains("flash")
            val isLite = lower.contains("lite")
            val isPreviewOrExp = lower.contains("preview") || lower.contains("exp")
            val isLatestAlias = lower.endsWith("-latest")

            var score = major * 10_000 + minor * 1_000
            if (isFlash) score += 5_000
            if (isLite) score -= 400
            if (isPreviewOrExp) score -= 250
            if (isLatestAlias) score += 150
            return score
        }
    }
}
