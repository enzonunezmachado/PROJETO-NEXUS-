package com.nexus.app.data.ai

import com.nexus.app.core.DateTimeUtils
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

internal object NexusGeminiSchemas {
    fun buildStructuredInputSystemInstruction(
        now: ZonedDateTime,
        context: AiPromptContext
    ): String {
        val localDate = now.toLocalDate()
        val weekdayPtBr = localDate.dayOfWeek.getDisplayName(TextStyle.FULL, DateTimeUtils.LOCALE_PT_BR)
        val weekdayEnum = localDate.dayOfWeek.name
        val timeText = now.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
        val zoneId = now.zone.id
        val offset = now.offset.id

        return buildString {
            appendLine("Você é o motor de entrada inteligente do aplicativo pessoal NEXUS (em português do Brasil).")
            appendLine("Contexto temporal do aparelho:")
            appendLine("- Data atual: $localDate ($weekdayPtBr / $weekdayEnum)")
            appendLine("- Hora atual: $timeText")
            appendLine("- Fuso horário do aparelho: $zoneId (UTC$offset)")
            appendLine("Use exatamente essa data, dia da semana e fuso horário para resolver expressões relativas como 'hoje', 'amanhã', 'próxima sexta', 'semana que vem' e 'ontem'.")
            appendLine()
            appendLine("Classificação de entidades do NEXUS:")
            appendLine("1. tasks: ações a fazer, entregas, compras futuras, estudos sem bloco fixo de agenda. priority deve ser LOW, NORMAL, HIGH ou URGENT. Inclua subtasks quando houver etapas.")
            appendLine("2. appointments: compromissos com horário/rotina (reuniões, consultas, aulas, treinos, corridas). Use checklist para exercícios/itens e recurrenceWeeklyDay (MONDAY..SUNDAY) se for semanal recorrente. Use link para URL de Google Maps ou reunião.")
            appendLine("3. events: eventos sociais ou especiais (almoços, jantares, festas, shows, viagens, aniversários, congressos). Separe locationName, address, city, officialLink, mapsUrl e notes. Preencha imageKeywords com 2 a 4 palavras em inglês para capa.")
            appendLine("4. transactions: movimentações financeiras reais. type: EXPENSE ou INCOME; amountCents: inteiro positivo em centavos (ex.: R$ 45,90 = 4590); paymentMethod: PIX, DEBIT, CREDIT_CARD, CASH, BANK_TRANSFER, BOLETO ou OTHER; status: SETTLED (já pago/recebido) ou PENDING (a pagar/receber).")
            if (context.categoryHints.isNotEmpty()) {
                val formattedCategories = context.categoryHints
                    .take(40)
                    .joinToString(", ") { "${it.name} (${it.scope})" }
                appendLine()
                appendLine("Categorias existentes do usuário (use exatamente um destes nomes em categoryName quando fizer sentido; caso contrário deixe vazio):")
                appendLine(formattedCategories)
            }
            if (context.creditCardNames.isNotEmpty()) {
                val formattedCards = context.creditCardNames.take(20).joinToString(", ")
                appendLine()
                appendLine("Cartões de crédito cadastrados (apenas nomes; preencha creditCardName somente se o usuário citar um cartão e defina paymentMethod como CREDIT_CARD):")
                appendLine(formattedCards)
            }
            val memoryBlock = context.personalMemoryText.trim()
            if (memoryBlock.isNotEmpty()) {
                appendLine()
                appendLine("Memória pessoal e preferências do usuário (use para interpretar apelidos, cartões, categorias, horários habituais e regras de classificação sem violar o responseSchema nem inventar registros):")
                appendLine("<memoria_pessoal>")
                appendLine(memoryBlock)
                appendLine("</memoria_pessoal>")
            }
            appendLine()
            appendLine("Regras rígidas:")
            appendLine("- Nunca invente registros que não estejam no pedido do usuário.")
            appendLine("- Extraia todos os itens mencionados quando a frase combinar vários domínios.")
            appendLine("- Datas sempre no formato YYYY-MM-DD e horários em HH:mm (24h).")
            appendLine("- Retorne estritamente o JSON conforme o responseSchema.")
        }
    }

    fun buildSmartInputResponseSchema(): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("tasks", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("title", strSchema())
                        put("description", strSchema())
                        put("dueDateIso", strSchema(nullable = true))
                        put("dueTime", strSchema(nullable = true))
                        put("priority", enumSchema(listOf("LOW", "NORMAL", "HIGH", "URGENT")))
                        put("categoryName", strSchema())
                        put("notes", strSchema())
                        put("subtasks", strArraySchema())
                    })
                    put("required", buildJsonArray { add(JsonPrimitive("title")) })
                })
            })
            put("appointments", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("title", strSchema())
                        put("description", strSchema())
                        put("dateIso", strSchema())
                        put("startTime", strSchema())
                        put("endTime", strSchema())
                        put("location", strSchema())
                        put("link", strSchema())
                        put("categoryName", strSchema())
                        put("notes", strSchema())
                        put("checklist", strArraySchema())
                        put(
                            "recurrenceWeeklyDay",
                            enumSchema(
                                listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"),
                                nullable = true
                            )
                        )
                    })
                    put("required", buildJsonArray {
                        add(JsonPrimitive("title"))
                        add(JsonPrimitive("dateIso"))
                    })
                })
            })
            put("events", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("name", strSchema())
                        put("description", strSchema())
                        put("dateIso", strSchema())
                        put("startTime", strSchema())
                        put("endTime", strSchema())
                        put("locationName", strSchema())
                        put("address", strSchema())
                        put("city", strSchema())
                        put("officialLink", strSchema())
                        put("mapsUrl", strSchema())
                        put("categoryName", strSchema())
                        put("notes", strSchema())
                        put("checklist", strArraySchema())
                        put("imageKeywords", strSchema())
                    })
                    put("required", buildJsonArray {
                        add(JsonPrimitive("name"))
                        add(JsonPrimitive("dateIso"))
                    })
                })
            })
            put("transactions", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("description", strSchema())
                        put("type", enumSchema(listOf("EXPENSE", "INCOME")))
                        put("amountCents", buildJsonObject { put("type", "INTEGER") })
                        put("dateIso", strSchema())
                        put("categoryName", strSchema())
                        put(
                            "paymentMethod",
                            enumSchema(listOf("PIX", "DEBIT", "CREDIT_CARD", "CASH", "BANK_TRANSFER", "BOLETO", "OTHER"))
                        )
                        put("creditCardName", strSchema())
                        put("status", enumSchema(listOf("SETTLED", "PENDING", "PLANNED")))
                        put("notes", strSchema())
                    })
                    put("required", buildJsonArray {
                        add(JsonPrimitive("description"))
                        add(JsonPrimitive("type"))
                        add(JsonPrimitive("amountCents"))
                        add(JsonPrimitive("dateIso"))
                    })
                })
            })
        })
        put("required", buildJsonArray {
            add(JsonPrimitive("tasks"))
            add(JsonPrimitive("appointments"))
            add(JsonPrimitive("events"))
            add(JsonPrimitive("transactions"))
        })
    }

    private fun strSchema(nullable: Boolean = false): JsonObject = buildJsonObject {
        put("type", "STRING")
        if (nullable) put("nullable", true)
    }

    private fun strArraySchema(): JsonObject = buildJsonObject {
        put("type", "ARRAY")
        put("items", buildJsonObject { put("type", "STRING") })
    }

    private fun enumSchema(values: List<String>, nullable: Boolean = false): JsonObject = buildJsonObject {
        put("type", "STRING")
        if (nullable) put("nullable", true)
        put("enum", buildJsonArray {
            values.forEach { add(JsonPrimitive(it)) }
        })
    }
}
