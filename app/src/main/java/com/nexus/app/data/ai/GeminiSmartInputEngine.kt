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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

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
            parseOfflineFallback(cleanPrompt, today, context).copy(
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
    fun parseOfflineFallback(
        prompt: String,
        today: LocalDate = LocalDate.now(),
        context: AiPromptContext = AiPromptContext()
    ): SmartInputPlan = NexusOfflineSmartParser.parse(
        prompt = prompt,
        today = today,
        context = context
    )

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
