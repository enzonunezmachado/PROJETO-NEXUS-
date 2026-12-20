package com.nexus.app.data.ai

import com.nexus.app.core.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/**
 * Cliente de Consultas Privadas Sob Demanda usando Function Calling (Tools) do Gemini.
 * Nunca envia o banco inteiro: o modelo solicita apenas a ferramenta cirúrgica necessária,
 * o app executa localmente no Room com o Escudo de Discrição e devolve somente o recorte.
 */
internal class NexusGeminiQueryClient(
    private val geminiClient: NexusGeminiClient
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun answerWithLocalTools(
        question: String,
        apiKey: String,
        modelId: String,
        toolsExecutor: NexusAiQueryTools,
        discretionConfig: AiDiscretionConfig,
        personalMemoryText: String = "",
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiQueryAnswer = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().removePrefix("models/").ifEmpty { geminiClient.defaultModelName }
        if (cleanKey.isEmpty()) {
            throw AiException(
                kind = AiErrorKind.INVALID_API_KEY,
                userMessage = "Configure sua chave da API Gemini para fazer consultas privadas."
            )
        }

        val systemText = buildQuerySystemInstruction(now, discretionConfig, personalMemoryText)
        val conversation = mutableListOf<JsonObject>(
            buildJsonObject {
                put("role", "user")
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", question.trim()) })
                })
            }
        )

        val executedBadges = mutableListOf<AiExecutedToolBadge>()
        var totalMaskedCount = 0

        repeat(MAX_TOOL_TURNS) {
            val payload = buildJsonObject {
                put("system_instruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", systemText) })
                    })
                })
                put("contents", JsonArray(conversation))
                put("tools", buildToolDeclarations())
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.2)
                })
            }.toString()

            val rawResponse = try {
                geminiClient.executePostForModel(
                    modelId = cleanModel,
                    apiKey = cleanKey,
                    requestBody = payload,
                    connectTimeoutMs = 10_000,
                    readTimeoutMs = 22_000
                )
            } catch (err: Throwable) {
                throw geminiClient.classifyThrowable(err)
            }

            val modelContent = extractFirstCandidateContent(rawResponse)
                ?: throw AiException(
                    kind = AiErrorKind.EMPTY_RESPONSE,
                    userMessage = "O Gemini não retornou uma resposta válida para sua consulta."
                )

            val parts = modelContent["parts"]?.jsonArray ?: JsonArray(emptyList())
            val functionCalls = parts.mapNotNull { part ->
                part.jsonObject["functionCall"]?.jsonObject
            }

            if (functionCalls.isEmpty()) {
                val finalText = parts.mapNotNull { part ->
                    part.jsonObject["text"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                }.joinToString("\n").trim()

                if (finalText.isEmpty()) {
                    throw AiException(
                        kind = AiErrorKind.EMPTY_RESPONSE,
                        userMessage = "O Gemini retornou uma resposta vazia. Tente reformular a pergunta."
                    )
                }

                return@withContext AiQueryAnswer(
                    answerText = finalText,
                    modelUsed = cleanModel,
                    executedTools = executedBadges.toList(),
                    maskedItemsCount = totalMaskedCount,
                    discreetModeWasActive = discretionConfig.discreetModeEnabled
                )
            }

            // Adiciona o turno do modelo com os functionCalls solicitados
            conversation.add(modelContent)

            // Executa localmente cada ferramenta solicitada e devolve somente o recorte mascarado
            val responseParts = buildJsonArray {
                for (call in functionCalls) {
                    val toolName = call["name"]?.jsonPrimitive?.content.orEmpty()
                    val toolArgs = call["args"]?.jsonObject ?: JsonObject(emptyMap())
                    val result = toolsExecutor.execute(
                        toolName = toolName,
                        args = toolArgs,
                        today = now.toLocalDate(),
                        discretionConfig = discretionConfig
                    )
                    executedBadges.add(result.badge)
                    totalMaskedCount += result.maskedCount

                    add(buildJsonObject {
                        put("functionResponse", buildJsonObject {
                            put("name", toolName)
                            put("response", result.responsePayload)
                        })
                    })
                }
            }

            conversation.add(buildJsonObject {
                put("role", "user")
                put("parts", responseParts)
            })
        }

        throw AiException(
            kind = AiErrorKind.EMPTY_RESPONSE,
            userMessage = "A consulta exigiu mais etapas do que o esperado. Tente fazer uma pergunta mais direta."
        )
    }

    suspend fun answerAgentConversation(
        userMessage: String,
        recentHistory: List<AiChatHistoryTurn>,
        rollingSummary: String,
        apiKey: String,
        modelId: String,
        toolsExecutor: NexusAiQueryTools,
        discretionConfig: AiDiscretionConfig,
        personalMemoryText: String = "",
        image: AiInlineImage? = null,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiQueryAnswer = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().removePrefix("models/").ifEmpty { geminiClient.defaultModelName }
        if (cleanKey.isEmpty()) {
            throw AiException(
                kind = AiErrorKind.INVALID_API_KEY,
                userMessage = "Configure sua chave da API Gemini para conversar com o agente na nuvem."
            )
        }

        val systemText = buildAgentSystemInstruction(
            now = now,
            discretionConfig = discretionConfig,
            personalMemoryText = personalMemoryText,
            rollingSummary = rollingSummary
        )
        val conversation = mutableListOf<JsonObject>()
        recentHistory.forEach { turn ->
            val roleStr = if (turn.role == AiChatRole.USER) "user" else "model"
            conversation.add(
                buildJsonObject {
                    put("role", roleStr)
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", turn.text) })
                    })
                }
            )
        }
        val currentUserParts = buildJsonArray {
            if (userMessage.isNotBlank()) {
                add(buildJsonObject { put("text", userMessage.trim()) })
            } else {
                add(buildJsonObject { put("text", "Analise a imagem enviada e me ajude com ela.") })
            }
            if (image != null && image.base64Data.isNotBlank()) {
                add(buildJsonObject {
                    put("inline_data", buildJsonObject {
                        put("mime_type", image.mimeType)
                        put("data", image.base64Data)
                    })
                })
            }
        }
        conversation.add(
            buildJsonObject {
                put("role", "user")
                put("parts", currentUserParts)
            }
        )

        val executedBadges = mutableListOf<AiExecutedToolBadge>()
        var totalMaskedCount = 0

        repeat(MAX_TOOL_TURNS) {
            val payload = buildJsonObject {
                put("system_instruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", systemText) })
                    })
                })
                put("contents", JsonArray(conversation))
                put("tools", buildToolDeclarations(includeCrmTool = true))
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.35)
                })
            }.toString()

            val rawResponse = try {
                geminiClient.executePostForModel(
                    modelId = cleanModel,
                    apiKey = cleanKey,
                    requestBody = payload,
                    connectTimeoutMs = 10_000,
                    readTimeoutMs = 26_000
                )
            } catch (err: Throwable) {
                throw geminiClient.classifyThrowable(err)
            }

            val modelContent = extractFirstCandidateContent(rawResponse)
                ?: throw AiException(
                    kind = AiErrorKind.EMPTY_RESPONSE,
                    userMessage = "O Gemini não retornou uma resposta válida."
                )

            val parts = modelContent["parts"]?.jsonArray ?: JsonArray(emptyList())
            val functionCalls = parts.mapNotNull { part ->
                part.jsonObject["functionCall"]?.jsonObject
            }

            if (functionCalls.isEmpty()) {
                val finalText = parts.mapNotNull { part ->
                    part.jsonObject["text"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                }.joinToString("\n").trim()

                if (finalText.isEmpty()) {
                    throw AiException(
                        kind = AiErrorKind.EMPTY_RESPONSE,
                        userMessage = "O Gemini retornou uma resposta vazia. Tente reformular."
                    )
                }

                return@withContext AiQueryAnswer(
                    answerText = finalText,
                    modelUsed = cleanModel,
                    executedTools = executedBadges.toList(),
                    maskedItemsCount = totalMaskedCount,
                    discreetModeWasActive = discretionConfig.discreetModeEnabled
                )
            }

            conversation.add(modelContent)
            val responseParts = buildJsonArray {
                for (call in functionCalls) {
                    val toolName = call["name"]?.jsonPrimitive?.content.orEmpty()
                    val toolArgs = call["args"]?.jsonObject ?: JsonObject(emptyMap())
                    val result = toolsExecutor.execute(
                        toolName = toolName,
                        args = toolArgs,
                        today = now.toLocalDate(),
                        discretionConfig = discretionConfig
                    )
                    executedBadges.add(result.badge)
                    totalMaskedCount += result.maskedCount

                    add(buildJsonObject {
                        put("functionResponse", buildJsonObject {
                            put("name", toolName)
                            put("response", result.responsePayload)
                        })
                    })
                }
            }

            conversation.add(buildJsonObject {
                put("role", "user")
                put("parts", responseParts)
            })
        }

        throw AiException(
            kind = AiErrorKind.EMPTY_RESPONSE,
            userMessage = "A conversa exigiu muitas etapas internas. Tente resumir o pedido."
        )
    }

    private fun buildAgentSystemInstruction(
        now: ZonedDateTime,
        discretionConfig: AiDiscretionConfig,
        personalMemoryText: String,
        rollingSummary: String
    ): String {
        val base = buildQuerySystemInstruction(now, discretionConfig, personalMemoryText)
        return buildString {
            appendLine(base)
            appendLine()
            appendLine("Papel como agente pessoal NOTYR IA:")
            appendLine("- Você conversa de forma natural, direta e colaborativa com o usuário dentro do aplicativo NOTYR.")
            appendLine("- Você pode ajudar a desenvolver roteiros de viagem completos (dia a dia, restaurantes, passeios, checklists de mala e orçamento estimado), planos de estudo, projetos e organização da rotina.")
            appendLine("- Sempre que o usuário perguntar sobre agenda, horários livres, finanças, tarefas, leads de CRM, treino de hoje, hábitos ou 'como está meu dia', use as ferramentas locais disponíveis.")
            appendLine("- Quando um plano (ex: viagem, evento ou conjunto de tarefas) estiver pronto na conversa, avise brevemente que o usuário pode dizer 'fechou, cria tudo no app' ou tocar em 'Transformar conversa em plano' para revisar e salvar tudo no NOTYR.")
            if (rollingSummary.isNotBlank()) {
                appendLine()
                appendLine("Resumo compactado do início desta conversa (use para manter continuidade em conversas longas):")
                appendLine("<resumo_conversa>")
                appendLine(rollingSummary.trim())
                appendLine("</resumo_conversa>")
            }
        }
    }

    internal fun buildQuerySystemInstruction(
        now: ZonedDateTime,
        discretionConfig: AiDiscretionConfig,
        personalMemoryText: String = ""
    ): String {
        val localDate = now.toLocalDate()
        val weekdayPtBr = localDate.dayOfWeek.getDisplayName(TextStyle.FULL, DateTimeUtils.LOCALE_PT_BR)
        val weekdayEnum = localDate.dayOfWeek.name
        val timeText = now.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))

        return buildString {
            appendLine("Você é o assistente de consultas privadas do aplicativo NOTYR (em português do Brasil).")
            appendLine("Contexto temporal do aparelho:")
            appendLine("- Data atual: $localDate ($weekdayPtBr / $weekdayEnum)")
            appendLine("- Hora atual: $timeText")
            appendLine("- Fuso horário: ${now.zone.id} (UTC${now.offset.id})")
            appendLine()
            appendLine("Regras de privacidade e precisão:")
            appendLine("- Você NÃO tem acesso direto ao banco. Sempre chame a(s) ferramenta(s) local(is) com o menor período necessário para responder.")
            appendLine("- Nunca invente valores, horários ou compromissos. Use apenas o que as ferramentas retornarem.")
            appendLine("- Para perguntas sobre 'horários livres' ou 'o que tenho livre', prefira consultarHorariosLivres.")
            appendLine("- Para gastos/receitas/orçamento, use consultarResumoFinanceiro.")
            appendLine("- Para prazos e tarefas, use consultarTarefasPorFiltro.")
            appendLine("- Se algum item vier mascarado como 'Compromisso privado', 'Evento privado', 'Tarefa privada' ou 'Despesa privada', respeite a privacidade e mantenha o rótulo discreto na resposta.")
            if (discretionConfig.discreetModeEnabled) {
                appendLine("- O Modo Discreto está ATIVO: foque em horários, contagens e totais de forma objetiva e discreta.")
            }
            val cleanMemory = personalMemoryText.trim()
            if (cleanMemory.isNotEmpty()) {
                appendLine()
                appendLine("Memória pessoal e preferências do usuário (use para entender apelidos, rotina e estilo de resposta; nunca contradiga os dados retornados pelas ferramentas):")
                appendLine("<memoria_pessoal>")
                appendLine(cleanMemory)
                appendLine("</memoria_pessoal>")
            }
            appendLine("- Responda de forma clara, direta, útil e bem organizada em português do Brasil.")
        }
    }

    internal fun buildToolDeclarations(includeCrmTool: Boolean = false): JsonArray = buildJsonArray {
        add(buildJsonObject {
            put("functionDeclarations", buildJsonArray {
                add(buildJsonObject {
                    put("name", NexusAiQueryTools.TOOL_AGENDA_PERIODO)
                    put(
                        "description",
                        "Consulta compromissos, eventos e itens de agenda em um intervalo curto de datas (máximo 62 dias)."
                    )
                    put("parameters", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("dataInicioIso", paramStr("Data inicial no formato YYYY-MM-DD."))
                            put("dataFimIso", paramStr("Data final no formato YYYY-MM-DD."))
                            put(
                                "tipoFiltro",
                                paramEnum(
                                    description = "Opcional: filtra por tipo de item na agenda.",
                                    values = listOf("ALL", "APPOINTMENT", "EVENT", "TASK", "FINANCE")
                                )
                            )
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("dataInicioIso"))
                            add(JsonPrimitive("dataFimIso"))
                        })
                    })
                })

                add(buildJsonObject {
                    put("name", NexusAiQueryTools.TOOL_HORARIOS_LIVRES)
                    put(
                        "description",
                        "Verifica compromissos/eventos de uma data específica e calcula exatamente as janelas de horários livres."
                    )
                    put("parameters", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("dataIso", paramStr("Data a consultar no formato YYYY-MM-DD."))
                            put("horaInicioDia", paramStr("Opcional: início da janela em HH:mm (padrão 08:00)."))
                            put("horaFimDia", paramStr("Opcional: fim da janela em HH:mm (padrão 22:00)."))
                        })
                        put("required", buildJsonArray { add(JsonPrimitive("dataIso")) })
                    })
                })

                add(buildJsonObject {
                    put("name", NexusAiQueryTools.TOOL_RESUMO_FINANCEIRO)
                    put(
                        "description",
                        "Calcula localmente o resumo financeiro (despesas, receitas, saldo do período e categorias) apenas para o intervalo pedido."
                    )
                    put("parameters", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("dataInicioIso", paramStr("Data inicial no formato YYYY-MM-DD."))
                            put("dataFimIso", paramStr("Data final no formato YYYY-MM-DD."))
                            put(
                                "tipo",
                                paramEnum(
                                    description = "Opcional: ALL, EXPENSE ou INCOME.",
                                    values = listOf("ALL", "EXPENSE", "INCOME")
                                )
                            )
                            put("categoriaNome", paramStr("Opcional: nome da categoria para filtrar."))
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("dataInicioIso"))
                            add(JsonPrimitive("dataFimIso"))
                        })
                    })
                })

                add(buildJsonObject {
                    put("name", NexusAiQueryTools.TOOL_TAREFAS_FILTRO)
                    put(
                        "description",
                        "Consulta tarefas locais filtradas por status, prazo, prioridade ou atraso."
                    )
                    put("parameters", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put(
                                "statusFiltro",
                                paramEnum(
                                    description = "Opcional: OPEN (padrão), COMPLETED ou ALL.",
                                    values = listOf("OPEN", "COMPLETED", "ALL")
                                )
                            )
                            put("dataInicioIso", paramStr("Opcional: prazo inicial YYYY-MM-DD."))
                            put("dataFimIso", paramStr("Opcional: prazo final YYYY-MM-DD."))
                            put(
                                "prioridade",
                                paramEnum(
                                    description = "Opcional: LOW, NORMAL, HIGH ou URGENT.",
                                    values = listOf("LOW", "NORMAL", "HIGH", "URGENT")
                                )
                            )
                            put("apenasAtrasadas", buildJsonObject {
                                put("type", "BOOLEAN")
                                put("description", "Opcional: true para retornar apenas tarefas atrasadas.")
                            })
                        })
                    })
                })

                if (includeCrmTool) {
                    add(buildJsonObject {
                        put("name", NexusAiQueryTools.TOOL_CRM_LEADS)
                        put(
                            "description",
                            "Consulta leads e follow-ups ativos do CRM do usuário."
                        )
                        put("parameters", buildJsonObject {
                            put("type", "OBJECT")
                            put("properties", buildJsonObject {
                                put("statusFiltro", paramStr("Opcional: Novo, Proposta, Aguardando ou ALL."))
                            })
                        })
                    })
                    add(buildJsonObject {
                        put("name", NexusAiQueryTools.TOOL_TREINO_HABITOS)
                        put(
                            "description",
                            "Consulta o treino programado de hoje (e treinos adiados pendentes), os hábitos pendentes/concluídos de hoje, streaks e nível de XP."
                        )
                        put("parameters", buildJsonObject {
                            put("type", "OBJECT")
                            put("properties", buildJsonObject {})
                        })
                    })
                }
            })
        })
    }

    private fun extractFirstCandidateContent(rawResponse: String): JsonObject? {
        val root = json.parseToJsonElement(rawResponse).jsonObject
        return root["candidates"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("content")
            ?.jsonObject
    }

    private fun paramStr(description: String): JsonObject = buildJsonObject {
        put("type", "STRING")
        put("description", description)
    }

    private fun paramEnum(description: String, values: List<String>): JsonObject = buildJsonObject {
        put("type", "STRING")
        put("description", description)
        put("enum", buildJsonArray { values.forEach { add(JsonPrimitive(it)) } })
    }

    companion object {
        private const val MAX_TOOL_TURNS = 4
    }
}
