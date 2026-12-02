package com.nexus.app.data.ai

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal data class OfflineDateResolution(
    val date: LocalDate,
    val explicit: Boolean,
    val weekday: DayOfWeek?
)

internal object NexusOfflineSmartParserHelpers {

    fun splitIntoSmartClauses(input: String): List<String> {
        val primaryParts = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0

        for (i in input.indices) {
            val ch = input[i]
            val isDecimalComma = ch == ',' &&
                i > 0 && i < input.lastIndex &&
                input[i - 1].isDigit() && input[i + 1].isDigit()
            val isAddressComma = ch == ',' && isLikelyAddressNumberAfterComma(input, i)

            when {
                ch == '(' -> {
                    depth++
                    current.append(ch)
                }
                ch == ')' -> {
                    if (depth > 0) depth--
                    current.append(ch)
                }
                ch == '\n' || ch == ';' || (ch == ',' && !isDecimalComma && !isAddressComma) -> {
                    if (depth == 0) {
                        val part = current.toString().trim()
                        if (part.isNotEmpty()) primaryParts.add(part)
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) primaryParts.add(tail)

        val finalParts = mutableListOf<String>()
        for (part in primaryParts) {
            finalParts.addAll(splitOnIntentConjunction(part))
        }
        return finalParts
    }

    private fun isLikelyAddressNumberAfterComma(input: String, commaIndex: Int): Boolean {
        val after = input.substring(commaIndex + 1).trimStart()
        val startsWithNumberOrSn = Regex("""^(?:n[º°.]?\s*)?\d{1,5}\b|^s/n\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(after)
        if (!startsWithNumberOrSn) return false
        val before = normalizeText(input.substring(0, commaIndex).takeLast(45))
        return Regex("""\b(rua|r\.|av|av\.|avenida|alameda|travessa|praca|rodovia|estrada|bloco|lote|sala|apto)\b""")
            .containsMatchIn(before)
    }

    private fun splitOnIntentConjunction(clause: String): List<String> {
        if (clause.contains('(')) return listOf(clause)
        val regex = Regex(
            """\s+e\s+(?=(?:tarefa|compromisso|evento|gasto|despesa|receita|ganho)\s*:|(?:gastei|paguei|recebi|ganhei|comprei|tenho|marquei|agendei|preciso|lembrar)\b|r\$\s*\d)""",
            RegexOption.IGNORE_CASE
        )
        return clause.split(regex).map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun extractMoneyCents(norm: String, forceMoney: Boolean): Long? {
        val explicitCurrency = Regex(
            """(?:r\$\s*|rs\s*)(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)|(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:reais|real|conto|contos|pila|pilas)\b"""
        ).find(norm)
        if (explicitCurrency != null) {
            val raw = explicitCurrency.groupValues[1].ifBlank { explicitCurrency.groupValues[2] }
            return parseBrazilianAmountCents(raw).takeIf { it > 0L }
        }

        val afterMoneyVerb = if (forceMoney) {
            Regex("""(?:^|\s)(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)(?!\s*[:h/])""").find(norm)
        } else {
            Regex("""\b(?:gastei|paguei|recebi|ganhei|comprei|pix\s+de|transferi|boleto\s+de)\s+(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)(?!\s*[:h/])""").find(norm)
        }
        return afterMoneyVerb?.groupValues?.getOrNull(1)?.let(::parseBrazilianAmountCents)?.takeIf { it > 0L }
    }

    fun parseBrazilianAmountCents(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        val normalized = when {
            clean.contains(',') -> clean.replace(".", "").replace(",", ".")
            Regex("""^\d{1,3}(\.\d{3})+$""").matches(clean) -> clean.replace(".", "")
            else -> clean
        }
        val value = normalized.toDoubleOrNull() ?: return 0L
        return kotlin.math.round(value * 100.0).toLong().coerceAtLeast(0L)
    }

    fun extractTimeRange(norm: String): Pair<String, String?>? {
        // Ex.: "das 14h as 15h30", "das 14 as 16h", "14:00 - 15:30", "14h as 16h"
        // Nunca confunde datas como "dia 20/12 as 20h" ou "dia 15 as 19h" com intervalo de horário.
        val prefixedRangeRegex = Regex(
            """\b(?:das|de)\s+(\d{1,2})(?!/)(?:[:h](\d{2})|h)?(?:\s*-\s*|\s+(?:as|ate|a)\s+)(\d{1,2})(?:[:h](\d{2})|h)\b"""
        )
        val explicitStartRangeRegex = Regex(
            """\b(\d{1,2})(?:[:h](\d{2})|h)(?:\s*-\s*|\s+(?:as|ate|a)\s+)(\d{1,2})(?:[:h](\d{2})|h)\b"""
        )
        val rangeMatch = prefixedRangeRegex.find(norm) ?: explicitStartRangeRegex.find(norm)
        if (rangeMatch != null) {
            val h1 = rangeMatch.groupValues[1].toIntOrNull()
            val m1 = rangeMatch.groupValues[2].toIntOrNull() ?: 0
            val h2 = rangeMatch.groupValues[3].toIntOrNull()
            val m2 = rangeMatch.groupValues[4].toIntOrNull() ?: 0
            if (h1 != null && h2 != null && h1 in 0..23 && h2 in 0..23 && m1 in 0..59 && m2 in 0..59) {
                return "%02d:%02d".format(h1, m1) to "%02d:%02d".format(h2, m2)
            }
        }
        val singleMatch = Regex("""\b(\d{1,2})(?:[:h](\d{2})|h)\b""").find(norm) ?: return null
        val hour = singleMatch.groupValues[1].toIntOrNull() ?: return null
        val min = singleMatch.groupValues[2].toIntOrNull() ?: 0
        if (hour !in 0..23 || min !in 0..59) return null
        return "%02d:%02d".format(hour, min) to null
    }

    fun resolveDateFromClause(norm: String, today: LocalDate): OfflineDateResolution {
        Regex("""\b(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?\b""").find(norm)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            val rawYear = m.groupValues[3].toIntOrNull()
            if (day != null && month != null && month in 1..12 && day in 1..31) {
                val year = when {
                    rawYear == null -> today.year
                    rawYear < 100 -> 2000 + rawYear
                    else -> rawYear
                }
                val parsed = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                if (parsed != null) {
                    val adjusted = if (rawYear == null && parsed.isBefore(today.minusDays(7))) {
                        parsed.plusYears(1)
                    } else {
                        parsed
                    }
                    return OfflineDateResolution(adjusted, explicit = true, weekday = adjusted.dayOfWeek)
                }
            }
        }

        if (norm.contains("depois de amanha")) {
            val d = today.plusDays(2)
            return OfflineDateResolution(d, explicit = true, weekday = d.dayOfWeek)
        }
        if (norm.contains("amanha")) {
            val d = today.plusDays(1)
            return OfflineDateResolution(d, explicit = true, weekday = d.dayOfWeek)
        }
        if (norm.contains("ontem")) {
            val d = today.minusDays(1)
            return OfflineDateResolution(d, explicit = true, weekday = d.dayOfWeek)
        }
        if (norm.contains("hoje")) {
            return OfflineDateResolution(today, explicit = true, weekday = today.dayOfWeek)
        }

        Regex("""\bdia\s+(\d{1,2})\b""").find(norm)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            if (day != null && day in 1..31) {
                val candidate = runCatching {
                    today.withDayOfMonth(day.coerceAtMost(today.lengthOfMonth()))
                }.getOrNull()
                if (candidate != null) {
                    val resolved = if (candidate.isBefore(today)) {
                        val nextMonth = today.plusMonths(1)
                        nextMonth.withDayOfMonth(day.coerceAtMost(nextMonth.lengthOfMonth()))
                    } else {
                        candidate
                    }
                    return OfflineDateResolution(resolved, explicit = true, weekday = resolved.dayOfWeek)
                }
            }
        }

        val weekday = detectWeekday(norm)
        if (weekday != null) {
            val wantsNext = norm.contains("proxima") || norm.contains("proximo") || norm.contains("semana que vem")
            val resolved = if (wantsNext) {
                today.with(TemporalAdjusters.next(weekday))
            } else {
                today.with(TemporalAdjusters.nextOrSame(weekday))
            }
            return OfflineDateResolution(resolved, explicit = true, weekday = weekday)
        }

        return OfflineDateResolution(today, explicit = false, weekday = null)
    }

    fun extractLocationText(clause: String): String {
        val withoutUrl = clause.replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "").trim()
        val match = Regex(
            """\b(?:no|na|em)\s+([A-ZÀ-ÿ0-9](?:[^,;()]|,\s*(?:n[º°.]?\s*)?\d+)*?)(?=\s+(?:hoje|amanha|amanhã|ontem|as|às|das|dia|prioridade|urgente|levar|categoria|no\s+pix|no\s+cartao|no\s+cartão)\b|$)""",
            RegexOption.IGNORE_CASE
        ).find(withoutUrl) ?: return ""
        val candidate = match.groupValues[1].trim().trimEnd('.', ',', '-')
        val normCand = normalizeText(candidate)
        if (normCand in setOf("pix", "credito", "debito", "dinheiro", "cartao", "boleto", "banco", "app")) return ""
        return candidate
    }

    fun matchCreditCardName(norm: String, cardNames: List<String>): String? =
        cardNames.firstOrNull { card ->
            val normCard = normalizeText(card)
            normCard.length >= 2 && norm.contains(normCard)
        }

    fun matchCategoryName(norm: String, preferredScope: String, hints: List<AiCategoryHint>): String {
        if (hints.isEmpty()) return ""
        val scoped = hints.filter { it.scope.equals(preferredScope, ignoreCase = true) } +
            hints.filterNot { it.scope.equals(preferredScope, ignoreCase = true) }
        scoped.firstOrNull { hint ->
            val normHint = normalizeText(hint.name)
            normHint.length >= 3 && norm.contains(normHint)
        }?.let { return it.name }

        if (preferredScope == "FINANCE") {
            val semanticKeywords = mapOf(
                listOf("mercado", "supermercado", "padaria", "ifood", "restaurante", "almoco", "jantar", "lanche", "cafe") to listOf("alimentacao", "comida", "mercado"),
                listOf("uber", "99", "gasolina", "combustivel", "onibus", "metro", "estacionamento", "pedagio") to listOf("transporte", "mobilidade"),
                listOf("farmacia", "remedio", "medico", "dentista", "exame", "plano de saude") to listOf("saude"),
                listOf("aluguel", "condominio", "luz", "energia", "agua", "internet") to listOf("moradia", "casa", "contas"),
                listOf("cinema", "show", "streaming", "netflix", "spotify", "bar", "viagem") to listOf("lazer", "entretenimento")
            )
            for ((triggers, catTargets) in semanticKeywords) {
                if (triggers.any { norm.contains(it) }) {
                    scoped.firstOrNull { hint ->
                        val normHint = normalizeText(hint.name)
                        catTargets.any { normHint.contains(it) }
                    }?.let { return it.name }
                }
            }
        }
        return ""
    }

    fun cleanTransactionDescription(raw: String, matchedCard: String?): String {
        var text = raw
            .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:gastei|paguei|comprei|recebi|ganhei|transferi)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""(?:r\$\s*|rs\s*)(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:reais|real|conto|contos|pila|pilas)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:no|na|via|pelo|por|com)\s+(?:pix|cartao de credito|cartão de crédito|credito|crédito|debito|débito|dinheiro|boleto|cartao|cartão)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bcategoria\s+[^,;]+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:hoje|amanha|amanhã|ontem)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b\d{1,2}/\d{1,2}(?:/\d{2,4})?\b"""), "")
        if (!matchedCard.isNullOrBlank()) {
            text = text.replace(Regex("""\b(?:no|na|com|cartao|cartão)?\s*${Regex.escape(matchedCard)}\b""", RegexOption.IGNORE_CASE), "")
        }
        return text
            .replace(Regex("""^\s*(?:de|do|da|no|na|em|com|para|pra)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .trim('-', ':', ',', ' ')
            .replaceFirstChar { it.uppercase() }
    }

    fun cleanTaskTitle(raw: String): String = raw
        .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\b(?:prioridade\s+(?:urgente|alta|normal|baixa)|urgente|importante)\b""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\b(?:ate|até|para|pra)\s+(?:hoje|amanha|amanhã|depois de amanha|depois de amanhã|(?:proxima|próxima)?\s*(?:segunda|terca|terça|quarta|quinta|sexta|sabado|sábado|domingo)(?:-feira)?|dia\s+\d{1,2}|\d{1,2}/\d{1,2}(?:/\d{2,4})?)\b""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""^(?:hoje|amanha|amanhã|depois de amanha|depois de amanhã)\s*""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\b(?:as|às)\s*\d{1,2}(?:[:h]\d{2}|h)\b""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\b\d{1,2}[:h]\d{0,2}\b""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
        .trim('-', ':', ',', ' ')
        .replaceFirstChar { it.uppercase() }

    fun cleanEventOrApptTitle(raw: String, removeLocation: Boolean): String {
        var stripped = raw
            .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:toda|todo|todas|todos|na|no|proxima|próxima|proximo|próximo)?\s*(?:segunda|terca|terça|quarta|quinta|sexta|sabado|sábado|domingo)(?:-feira)?\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:hoje|amanha|amanhã|depois de amanha|depois de amanhã)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:das|de)\s+\d{1,2}(?!/)(?:[:h]\d{2}|h)?(?:\s*-\s*|\s+(?:as|às|ate|até|a)\s+)\d{1,2}(?:[:h]\d{2}|h)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b\d{1,2}(?:[:h]\d{2}|h)(?:\s*-\s*|\s+(?:as|às|ate|até|a)\s+)\d{1,2}(?:[:h]\d{2}|h)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:as|às)\s*\d{1,2}(?:[:h]\d{2}|h)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b\d{1,2}[:h]\d{0,2}\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:dia\s+\d{1,2}/\d{1,2}(?:/\d{2,4})?|dia\s+\d{1,2}|\d{1,2}/\d{1,2}(?:/\d{2,4})?)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:toda|todo)\s+(?:segunda|terca|terça|quarta|quinta|sexta|sabado|sábado|domingo)(?:-feira)?\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:hoje|amanha|amanhã|depois de amanha|depois de amanhã)\b""", RegexOption.IGNORE_CASE), "")
        if (removeLocation) {
            val loc = extractLocationText(raw)
            if (loc.isNotBlank()) {
                stripped = stripped.replace(Regex("""\b(?:no|na|em)\s+${Regex.escape(loc)}""", RegexOption.IGNORE_CASE), "")
            }
        }
        return stripped
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .trim('-', ':', ',', ' ')
            .replaceFirstChar { it.uppercase() }
    }

    fun buildChecklist(parenItems: List<String>, outsideNorm: String): List<String> = buildList {
        addAll(parenItems)
        Regex("""levar\s+([^,.()]+)""").find(outsideNorm)?.groupValues?.getOrNull(1)?.let { item ->
            add("Levar ${item.trim()}")
        }
    }.distinctBy { it.lowercase() }

    fun extractParenChecklist(clause: String): List<String> {
        val match = Regex("""\(([^)]+)\)""").find(clause) ?: return emptyList()
        return match.groupValues[1]
            .split(",", ";", " e ")
            .map { it.trim().replaceFirstChar { ch -> ch.uppercase() } }
            .filter { it.isNotEmpty() }
    }

    fun extractUrl(raw: String): String =
        Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(raw)?.value?.trimEnd('.', ',', ')').orEmpty()

    fun detectWeekday(norm: String): DayOfWeek? = when {
        norm.contains("segunda") -> DayOfWeek.MONDAY
        norm.contains("terca") -> DayOfWeek.TUESDAY
        norm.contains("quarta") -> DayOfWeek.WEDNESDAY
        norm.contains("quinta") -> DayOfWeek.THURSDAY
        norm.contains("sexta") -> DayOfWeek.FRIDAY
        norm.contains("sabado") -> DayOfWeek.SATURDAY
        norm.contains("domingo") -> DayOfWeek.SUNDAY
        else -> null
    }

    fun addHours(hhmm: String, hoursToAdd: Int): String {
        val parts = hhmm.split(":")
        val h = ((parts.getOrNull(0)?.toIntOrNull() ?: 9) + hoursToAdd).coerceAtMost(23)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }

    fun normalizeText(input: String): String {
        val nfd = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
    }
}
