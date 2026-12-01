package com.nexus.app.data.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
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
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID

enum class SmartPlanSource(val label: String) {
    GEMINI_FLASH("Gemini 2.5 Flash"),
    OFFLINE_FALLBACK("Parser Local Offline")
}

@Serializable
data class SmartTaskDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val dueDateIso: String? = null,
    val dueTime: String? = null,
    val priority: String = "NORMAL",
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
    val city: String = "",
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
    val selected: Boolean = true
)

data class SmartInputPlan(
    val tasks: List<SmartTaskDraft> = emptyList(),
    val appointments: List<SmartAppointmentDraft> = emptyList(),
    val events: List<SmartEventDraft> = emptyList(),
    val transactions: List<SmartTransactionDraft> = emptyList(),
    val source: SmartPlanSource = SmartPlanSource.OFFLINE_FALLBACK,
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

object GeminiApiKeyStore {
    private const val PREFS_NAME = "nexus_ai_prefs"
    private const val KEY_GEMINI_API = "gemini_api_key"

    fun load(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_GEMINI_API, "").orEmpty().trim()
    }

    fun save(context: Context, apiKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }
}

object GeminiSmartInputEngine {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private const val GEMINI_ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

    suspend fun analyzePrompt(
        prompt: String,
        apiKey: String,
        today: LocalDate = LocalDate.now(),
        fetchCoverSuggestions: Boolean = true
    ): SmartInputPlan = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext SmartInputPlan(
                source = SmartPlanSource.OFFLINE_FALLBACK,
                notice = "Digite uma frase para estruturar."
            )
        }

        val basePlan = if (apiKey.isNotBlank()) {
            runCatching { callGeminiFlash(cleanPrompt, apiKey.trim(), today) }
                .getOrElse { err ->
                    val fallback = parseOfflineFallback(cleanPrompt, today)
                    fallback.copy(
                        notice = "Gemini indisponível (${err.message ?: "rede/chave"}). Estruturado localmente no modo offline."
                    )
                }
        } else {
            parseOfflineFallback(cleanPrompt, today).copy(
                notice = "Modo offline ativo (sem chave Gemini configurada). Você pode revisar tudo antes de salvar."
            )
        }

        if (!fetchCoverSuggestions || basePlan.events.isEmpty()) {
            return@withContext basePlan
        }

        val enrichedEvents = basePlan.events.map { ev ->
            if (!ev.suggestedCoverUri.isNullOrBlank()) {
                ev
            } else {
                val query = ev.imageKeywords.ifBlank { ev.name }
                val url = runCatching { searchWikimediaCoverUrl(query) }.getOrNull()
                ev.copy(suggestedCoverUri = url)
            }
        }
        basePlan.copy(events = enrichedEvents)
    }

    private fun callGeminiFlash(
        prompt: String,
        apiKey: String,
        today: LocalDate
    ): SmartInputPlan {
        val systemInstruction = buildString {
            appendLine("Você é o motor estruturador do NEXUS (assistente pessoal em português).")
            appendLine("Data de referência de hoje: $today (${today.dayOfWeek.name}).")
            appendLine("Converta o texto do usuário em um objeto JSON válido com exatamente as chaves:")
            appendLine("{\"tasks\":[],\"appointments\":[],\"events\":[],\"transactions\":[]}")
            appendLine("Regras:")
            appendLine("- tasks: {title, description, dueDateIso (YYYY-MM-DD ou null), dueTime (HH:mm ou null), priority (LOW|NORMAL|HIGH|URGENT), subtasks: [strings]}")
            appendLine("- appointments: {title, description, dateIso (YYYY-MM-DD), startTime (HH:mm), endTime (HH:mm), location, checklist: [strings], recurrenceWeeklyDay (MONDAY..SUNDAY ou null)}")
            appendLine("- events: {name, description, dateIso (YYYY-MM-DD), startTime (HH:mm), endTime (HH:mm), locationName, city, checklist: [strings], imageKeywords (2-4 palavras em inglês para foto de capa)}")
            appendLine("- transactions: {description, type (EXPENSE|INCOME), amountCents (inteiro em centavos), dateIso (YYYY-MM-DD)}")
            appendLine("- Para treinos ou rotinas com exercícios/itens, use appointments com checklist detalhado.")
            appendLine("- Para almoços, viagens, shows ou encontros sociais, use events com imageKeywords em inglês.")
            appendLine("- Retorne APENAS JSON puro, sem texto adicional.")
        }

        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", "$systemInstruction\n\nEntrada do usuário:\n$prompt")
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
            })
        }.toString()

        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val conn = (URL("$GEMINI_ENDPOINT?key=$encodedKey").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 9_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }

            val root = json.parseToJsonElement(rawResponse).jsonObject
            val candidateText = root["candidates"]
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("parts")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.content
                ?: throw IllegalStateException("Resposta vazia do Gemini")

            val parsed = parseGeminiJsonPlan(candidateText, today)
            if (parsed.isEmpty) {
                throw IllegalStateException("Nenhum item reconhecido")
            }
            return parsed.copy(source = SmartPlanSource.GEMINI_FLASH)
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseGeminiJsonPlan(rawJson: String, today: LocalDate): SmartInputPlan {
        val cleaned = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val obj = json.parseToJsonElement(cleaned).jsonObject

        val tasks = obj["tasks"].asArrayOrEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val title = o.str("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            SmartTaskDraft(
                title = title,
                description = o.str("description").trim(),
                dueDateIso = o.nullableStr("dueDateIso")?.takeIf { isValidIsoDate(it) },
                dueTime = o.nullableStr("dueTime")?.takeIf { isValidTime(it) },
                priority = o.str("priority").uppercase().ifBlank { "NORMAL" },
                subtasks = o.strList("subtasks")
            )
        }

        val appointments = obj["appointments"].asArrayOrEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val title = o.str("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            val dateIso = o.nullableStr("dateIso")?.takeIf { isValidIsoDate(it) } ?: today.toString()
            val start = o.nullableStr("startTime")?.takeIf { isValidTime(it) } ?: "09:00"
            val end = o.nullableStr("endTime")?.takeIf { isValidTime(it) } ?: addOneHour(start)
            SmartAppointmentDraft(
                title = title,
                description = o.str("description").trim(),
                dateIso = dateIso,
                startTime = start,
                endTime = end,
                location = o.str("location").trim(),
                checklist = o.strList("checklist"),
                recurrenceWeeklyDay = o.nullableStr("recurrenceWeeklyDay")
                    ?.uppercase()
                    ?.takeIf { runCatching { DayOfWeek.valueOf(it) }.isSuccess }
            )
        }

        val events = obj["events"].asArrayOrEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val name = o.str("name").ifBlank { o.str("title") }.trim()
            if (name.isEmpty()) return@mapNotNull null
            val dateIso = o.nullableStr("dateIso")?.takeIf { isValidIsoDate(it) } ?: today.toString()
            val start = o.nullableStr("startTime")?.takeIf { isValidTime(it) } ?: "12:00"
            val end = o.nullableStr("endTime")?.takeIf { isValidTime(it) } ?: addOneHour(start)
            SmartEventDraft(
                name = name,
                description = o.str("description").trim(),
                dateIso = dateIso,
                startTime = start,
                endTime = end,
                locationName = o.str("locationName").trim(),
                city = o.str("city").trim(),
                checklist = o.strList("checklist"),
                imageKeywords = o.str("imageKeywords").trim()
            )
        }

        val transactions = obj["transactions"].asArrayOrEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val desc = o.str("description").ifBlank { o.str("title") }.trim()
            val cents = o.longVal("amountCents")
            if (desc.isEmpty() || cents <= 0L) return@mapNotNull null
            SmartTransactionDraft(
                description = desc,
                type = if (o.str("type").equals("INCOME", ignoreCase = true)) "INCOME" else "EXPENSE",
                amountCents = cents,
                dateIso = o.nullableStr("dateIso")?.takeIf { isValidIsoDate(it) } ?: today.toString()
            )
        }

        return SmartInputPlan(
            tasks = tasks,
            appointments = appointments,
            events = events,
            transactions = transactions,
            source = SmartPlanSource.GEMINI_FLASH
        )
    }

    /**
     * Parser local 100% offline para garantir utilidade mesmo sem chave API ou internet.
     */
    fun parseOfflineFallback(prompt: String, today: LocalDate = LocalDate.now()): SmartInputPlan {
        val clean = prompt.trim()
        if (clean.isEmpty()) return SmartInputPlan(source = SmartPlanSource.OFFLINE_FALLBACK)

        val tasks = mutableListOf<SmartTaskDraft>()
        val appointments = mutableListOf<SmartAppointmentDraft>()
        val events = mutableListOf<SmartEventDraft>()
        val transactions = mutableListOf<SmartTransactionDraft>()

        // Divide por quebras de linha, ponto e vírgula ou vírgula fora de parênteses
        val clauses = splitClausesOutsideParens(clean)
        for (clause in clauses) {
            val trimmed = clause.trim().trimEnd('.')
            if (trimmed.length < 3) continue
            val norm = normalizeText(trimmed)

            // 1. Detectar transação financeira (R$ 120,50 ou 50 reais)
            val moneyMatch = Regex("""(?:r\$\s*|rs\s*)(\d+(?:[.,]\d{1,2})?)|(\d+(?:[.,]\d{1,2})?)\s*reais""").find(norm)
            if (moneyMatch != null && (norm.contains("gastei") || norm.contains("paguei") || norm.contains("recebi") || norm.contains("comprei") || norm.contains("r$"))) {
                val rawVal = moneyMatch.groupValues[1].ifBlank { moneyMatch.groupValues[2] }
                val cents = parseAmountCents(rawVal)
                if (cents > 0L) {
                    val isIncome = norm.contains("recebi") || norm.contains("salario") || norm.contains("freela")
                    transactions.add(
                        SmartTransactionDraft(
                            description = trimmed.replaceFirstChar { it.uppercase() },
                            type = if (isIncome) "INCOME" else "EXPENSE",
                            amountCents = cents,
                            dateIso = resolveDateFromClause(norm, today).toString()
                        )
                    )
                    continue
                }
            }

            val dayMatch = detectWeekday(norm)
            val resolvedDate = resolveDateFromClause(norm, today)
            val timeStr = extractTime(norm)
            val parenItems = extractParenChecklist(trimmed)
            val isRecurring = norm.contains("recorrente") || norm.contains("toda ") || norm.contains("todo ")
            val cleanedTitle = cleanTitlePrefix(trimmed)

            val isSocialEvent = norm.contains("almoco") || norm.contains("jantar") ||
                norm.contains("festa") || norm.contains("show") || norm.contains("viagem") ||
                norm.contains("casa da vo") || norm.contains("aniversario") || norm.contains("evento")

            val isWorkoutOrAppt = norm.contains("treino") || norm.contains("academia") ||
                norm.contains("corrida") || norm.contains("corridinha") || norm.contains("reuniao") ||
                norm.contains("consulta") || norm.contains("prova") || norm.contains("aula") ||
                dayMatch != null || timeStr != null

            when {
                isSocialEvent -> {
                    val outsideParensNorm = normalizeText(trimmed.replace(Regex("""\([^)]*\)"""), ""))
                    val checklist = buildList {
                        addAll(parenItems)
                        Regex("""levar\s+([^,.()]+)""").find(outsideParensNorm)?.groupValues?.getOrNull(1)?.let { item ->
                            add("Levar ${item.trim()}")
                        }
                    }.distinctBy { it.lowercase() }
                    val keywords = when {
                        norm.contains("vo") || norm.contains("almoco") -> "cozy family lunch coffee table"
                        norm.contains("viagem") || norm.contains("praia") -> "minimalist ocean horizon"
                        norm.contains("show") || norm.contains("festa") -> "concert stage lights"
                        else -> "minimalist architecture lifestyle"
                    }
                    events.add(
                        SmartEventDraft(
                            name = cleanedTitle.ifBlank { trimmed },
                            dateIso = resolvedDate.toString(),
                            startTime = timeStr ?: "12:00",
                            endTime = addOneHour(timeStr ?: "12:00"),
                            checklist = checklist,
                            imageKeywords = keywords
                        )
                    )
                }
                isWorkoutOrAppt -> {
                    val start = timeStr ?: if (norm.contains("corrida") || norm.contains("corridinha")) "07:00" else "18:00"
                    val outsideParensNorm = normalizeText(trimmed.replace(Regex("""\([^)]*\)"""), ""))
                    val checklist = buildList {
                        addAll(parenItems)
                        Regex("""levar\s+([^,.()]+)""").find(outsideParensNorm)?.groupValues?.getOrNull(1)?.let { item ->
                            add("Levar ${item.trim()}")
                        }
                    }.distinctBy { it.lowercase() }
                    appointments.add(
                        SmartAppointmentDraft(
                            title = cleanedTitle.ifBlank { trimmed },
                            dateIso = resolvedDate.toString(),
                            startTime = start,
                            endTime = addOneHour(start),
                            checklist = checklist,
                            recurrenceWeeklyDay = if (isRecurring) (dayMatch ?: resolvedDate.dayOfWeek).name else null
                        )
                    )
                }
                else -> {
                    tasks.add(
                        SmartTaskDraft(
                            title = cleanedTitle.ifBlank { trimmed },
                            dueDateIso = if (norm.contains("hoje") || norm.contains("amanha") || dayMatch != null) {
                                resolvedDate.toString()
                            } else {
                                null
                            },
                            dueTime = timeStr,
                            priority = if (norm.contains("urgente") || norm.contains("prova")) "HIGH" else "NORMAL",
                            subtasks = parenItems
                        )
                    )
                }
            }
        }

        return SmartInputPlan(
            tasks = tasks,
            appointments = appointments,
            events = events,
            transactions = transactions,
            source = SmartPlanSource.OFFLINE_FALLBACK
        )
    }

    private fun searchWikimediaCoverUrl(query: String): String? {
        val clean = query.trim()
        if (clean.isEmpty()) return null
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val endpoint =
            "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6" +
                "&gsrsearch=$encoded&gsrlimit=6&prop=imageinfo&iiprop=url|mime&iiurlwidth=960&format=json"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 6_000
            setRequestProperty("User-Agent", "NEXUS-Android/2.0 (Personal Assistant)")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(text).jsonObject
            val pages = root["query"]?.jsonObject?.get("pages")?.jsonObject ?: return null
            pages.values.firstNotNullOfOrNull { el ->
                val info = el.jsonObject["imageinfo"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@firstNotNullOfOrNull null
                val mime = info["mime"]?.jsonPrimitive?.content.orEmpty()
                if (!mime.startsWith("image/") || mime.contains("svg")) return@firstNotNullOfOrNull null
                info["thumburl"]?.jsonPrimitive?.content ?: info["url"]?.jsonPrimitive?.content
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun splitClausesOutsideParens(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        for (i in input.indices) {
            val ch = input[i]
            val isDecimalComma = ch == ',' &&
                i > 0 && i < input.lastIndex &&
                input[i - 1].isDigit() && input[i + 1].isDigit()
            when {
                ch == '(' -> {
                    depth++
                    current.append(ch)
                }
                ch == ')' -> {
                    if (depth > 0) depth--
                    current.append(ch)
                }
                (ch == ',' && !isDecimalComma) || ch == ';' || ch == '\n' -> {
                    if (depth == 0) {
                        val part = current.toString().trim()
                        if (part.isNotEmpty()) result.add(part)
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) result.add(tail)
        return result
    }

    private fun extractParenChecklist(clause: String): List<String> {
        val match = Regex("""\(([^)]+)\)""").find(clause) ?: return emptyList()
        return match.groupValues[1]
            .split(",", ";", " e ")
            .map { it.trim().replaceFirstChar { ch -> ch.uppercase() } }
            .filter { it.isNotEmpty() }
    }

    private fun cleanTitlePrefix(clause: String): String {
        val withoutParens = clause.replace(Regex("""\([^)]*\)"""), "").trim()
        val stripped = withoutParens
            .replace(Regex("""^(?:toda|todo|na|no)?\s*(?:segunda|terca|terça|quarta|quinta|sexta|sabado|sábado|domingo)(?:-feira)?\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:hoje|amanha|amanhã)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b\d{1,2}[:h]\d{0,2}\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .trimStart('-', ':', ' ')
        return stripped.replaceFirstChar { it.uppercase() }
    }

    private fun extractTime(norm: String): String? {
        val match = Regex("""\b(\d{1,2})(?:[:h](\d{2})|h)\b""").find(norm) ?: return null
        val hour = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val min = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        return "%02d:%02d".format(hour, min)
    }

    private fun detectWeekday(norm: String): DayOfWeek? = when {
        norm.contains("segunda") -> DayOfWeek.MONDAY
        norm.contains("terca") -> DayOfWeek.TUESDAY
        norm.contains("quarta") -> DayOfWeek.WEDNESDAY
        norm.contains("quinta") -> DayOfWeek.THURSDAY
        norm.contains("sexta") -> DayOfWeek.FRIDAY
        norm.contains("sabado") -> DayOfWeek.SATURDAY
        norm.contains("domingo") -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun resolveDateFromClause(norm: String, today: LocalDate): LocalDate {
        if (norm.contains("amanha")) return today.plusDays(1)
        if (norm.contains("hoje")) return today
        val day = detectWeekday(norm)
        return if (day != null) {
            today.with(TemporalAdjusters.nextOrSame(day))
        } else {
            today
        }
    }

    private fun parseAmountCents(raw: String): Long {
        val normalized = raw.replace(",", ".")
        val value = normalized.toDoubleOrNull() ?: return 0L
        return kotlin.math.round(value * 100.0).toLong().coerceAtLeast(0L)
    }

    private fun normalizeText(input: String): String {
        val nfd = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
    }

    private fun isValidIsoDate(raw: String): Boolean =
        runCatching { LocalDate.parse(raw) }.isSuccess

    private fun isValidTime(raw: String): Boolean =
        Regex("""^\d{2}:\d{2}$""").matches(raw)

    private fun addOneHour(hhmm: String): String {
        val parts = hhmm.split(":")
        val h = ((parts.getOrNull(0)?.toIntOrNull() ?: 9) + 1).coerceAtMost(23)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }

    private fun kotlinx.serialization.json.JsonElement?.asArrayOrEmpty(): JsonArray =
        (this as? JsonArray) ?: JsonArray(emptyList())

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { !it.isString || it.content != "null" }?.content.orEmpty()

    private fun JsonObject.nullableStr(key: String): String? {
        val p = this[key] as? JsonPrimitive ?: return null
        val c = p.content.trim()
        return if (c.isEmpty() || c.equals("null", ignoreCase = true)) null else c
    }

    private fun JsonObject.longVal(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L

    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { el ->
            (el as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        }.orEmpty()
}
