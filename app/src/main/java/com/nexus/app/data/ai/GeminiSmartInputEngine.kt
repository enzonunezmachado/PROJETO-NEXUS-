package com.nexus.app.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Parser estruturado de respostas JSON do Gemini + parser local 100% offline.
 */
object GeminiSmartInputEngine {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val defaultClient = NexusGeminiClient()

    suspend fun analyzePrompt(
        prompt: String,
        apiKey: String,
        today: LocalDate = LocalDate.now(),
        fetchCoverSuggestions: Boolean = true,
        context: AiPromptContext = AiPromptContext()
    ): SmartInputPlan = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext SmartInputPlan(
                source = SmartPlanSource.OFFLINE_FALLBACK,
                notice = "Digite uma frase para estruturar."
            )
        }

        val basePlan = if (apiKey.isNotBlank()) {
            val now = ZonedDateTime.of(today, java.time.LocalTime.now(), ZoneId.systemDefault())
            defaultClient.generateStructuredPlan(
                prompt = cleanPrompt,
                apiKey = apiKey.trim(),
                context = context,
                now = now
            )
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
                categoryName = o.str("categoryName").trim(),
                notes = o.str("notes").trim(),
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
            val link = o.str("link").ifBlank { o.str("mapsUrl") }.trim()
            SmartAppointmentDraft(
                title = title,
                description = o.str("description").trim(),
                dateIso = dateIso,
                startTime = start,
                endTime = end,
                location = o.str("location").ifBlank { o.str("address") }.trim(),
                link = link,
                categoryName = o.str("categoryName").trim(),
                notes = o.str("notes").trim(),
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
                address = o.str("address").trim(),
                city = o.str("city").trim(),
                officialLink = o.str("officialLink").trim(),
                mapsUrl = o.str("mapsUrl").trim(),
                categoryName = o.str("categoryName").trim(),
                notes = o.str("notes").trim(),
                checklist = o.strList("checklist"),
                imageKeywords = o.str("imageKeywords").trim()
            )
        }

        val transactions = obj["transactions"].asArrayOrEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val desc = o.str("description").ifBlank { o.str("title") }.trim()
            val cents = o.longVal("amountCents").takeIf { it > 0L }
                ?: o.doubleVal("amount")?.let { kotlin.math.round(it * 100.0).toLong() }
                ?: 0L
            if (desc.isEmpty() || cents <= 0L) return@mapNotNull null
            val cardName = o.str("creditCardName").trim()
            val rawMethod = o.str("paymentMethod").trim()
            val resolvedMethod = when {
                rawMethod.isNotEmpty() -> rawMethod.uppercase()
                cardName.isNotEmpty() -> "CREDIT_CARD"
                else -> "PIX"
            }
            SmartTransactionDraft(
                description = desc,
                type = if (o.str("type").equals("INCOME", ignoreCase = true)) "INCOME" else "EXPENSE",
                amountCents = cents,
                dateIso = o.nullableStr("dateIso")?.takeIf { isValidIsoDate(it) } ?: today.toString(),
                categoryName = o.str("categoryName").trim(),
                paymentMethod = resolvedMethod,
                creditCardName = cardName,
                status = o.str("status").uppercase().ifBlank { "SETTLED" },
                notes = o.str("notes").trim()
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
     * Parser local 100% offline para uso sem chave configurada, sem internet ou por escolha explícita.
     */
    fun parseOfflineFallback(prompt: String, today: LocalDate = LocalDate.now()): SmartInputPlan {
        val clean = prompt.trim()
        if (clean.isEmpty()) return SmartInputPlan(source = SmartPlanSource.OFFLINE_FALLBACK)

        val tasks = mutableListOf<SmartTaskDraft>()
        val appointments = mutableListOf<SmartAppointmentDraft>()
        val events = mutableListOf<SmartEventDraft>()
        val transactions = mutableListOf<SmartTransactionDraft>()

        val clauses = splitClausesOutsideParens(clean)
        for (clause in clauses) {
            val trimmed = clause.trim().trimEnd('.')
            if (trimmed.length < 3) continue
            val norm = normalizeText(trimmed)
            val extractedUrl = extractUrl(trimmed)

            val moneyMatch = Regex("""(?:r\$\s*|rs\s*)(\d+(?:[.,]\d{1,2})?)|(\d+(?:[.,]\d{1,2})?)\s*reais""").find(norm)
            if (moneyMatch != null && (norm.contains("gastei") || norm.contains("paguei") || norm.contains("recebi") || norm.contains("comprei") || norm.contains("r$"))) {
                val rawVal = moneyMatch.groupValues[1].ifBlank { moneyMatch.groupValues[2] }
                val cents = parseAmountCents(rawVal)
                if (cents > 0L) {
                    val isIncome = norm.contains("recebi") || norm.contains("salario") || norm.contains("freela")
                    val paymentMethod = when {
                        norm.contains("credito") || norm.contains("cartao") -> "CREDIT_CARD"
                        norm.contains("debito") -> "DEBIT"
                        norm.contains("dinheiro") -> "CASH"
                        norm.contains("boleto") -> "BOLETO"
                        else -> "PIX"
                    }
                    transactions.add(
                        SmartTransactionDraft(
                            description = trimmed.replaceFirstChar { it.uppercase() },
                            type = if (isIncome) "INCOME" else "EXPENSE",
                            amountCents = cents,
                            dateIso = resolveDateFromClause(norm, today).toString(),
                            paymentMethod = paymentMethod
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
                    val isMaps = extractedUrl.contains("maps", ignoreCase = true) || extractedUrl.contains("goo.gl", ignoreCase = true)
                    events.add(
                        SmartEventDraft(
                            name = cleanedTitle.ifBlank { trimmed },
                            dateIso = resolvedDate.toString(),
                            startTime = timeStr ?: "12:00",
                            endTime = addOneHour(timeStr ?: "12:00"),
                            officialLink = if (!isMaps) extractedUrl else "",
                            mapsUrl = if (isMaps) extractedUrl else "",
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
                            link = extractedUrl,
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

    internal fun searchWikimediaCoverUrl(query: String): String? {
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

    private fun extractUrl(raw: String): String =
        Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(raw)?.value?.trimEnd('.', ',', ')').orEmpty()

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
        val withoutParens = clause
            .replace(Regex("""\([^)]*\)"""), "")
            .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "")
            .trim()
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

    private fun JsonElement?.asArrayOrEmpty(): JsonArray =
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

    private fun JsonObject.doubleVal(key: String): Double? =
        (this[key] as? JsonPrimitive)?.content?.toDoubleOrNull()

    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { el ->
            (el as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        }.orEmpty()
}
