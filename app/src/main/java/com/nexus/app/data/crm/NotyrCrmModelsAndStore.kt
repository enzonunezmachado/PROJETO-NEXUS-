package com.nexus.app.data.crm

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset
import java.text.Normalizer
import java.util.UUID

val NOTYR_CRM_STATUSES = listOf(
    "Novo",
    "Em contato",
    "Proposta",
    "Aguardando",
    "Fechado",
    "Perdido"
)

@Serializable
data class NotyrCrmLead(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val company: String = "",
    val phone: String = "",
    val email: String = "",
    val status: String = "Novo",
    val nextStep: String = "",
    val notes: String = "",
    val sourceTab: String = "",
    val sourceGid: String = "",
    val sheetRowNumber: Int? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class NotyrCrmSheetTab(
    val label: String,
    val gid: String
)

@Serializable
data class NotyrCrmState(
    val leads: List<NotyrCrmLead> = emptyList(),
    val spreadsheetUrl: String = "",
    val spreadsheetGid: String = "",
    val lastSyncedAt: Long? = null,
    val savedTabs: List<NotyrCrmSheetTab> = emptyList()
)

enum class NotyrSheetUrlKind(val label: String) {
    EDIT_OR_SHARE("Link de edição/compartilhamento"),
    PUBLISHED_WEB("Publicado na web (2PACX)"),
    DIRECT_ID("ID direto da planilha"),
    INVALID("Link inválido")
}

data class NotyrSheetUrlInfo(
    val kind: NotyrSheetUrlKind,
    val id: String?,
    val gid: String?,
    val exportUrl: String?,
    val openUrl: String?
)

enum class NotyrSheetsResponseKind(val label: String) {
    VALID_CSV("CSV válido"),
    GOOGLE_LOGIN_HTML("HTML de login do Google (planilha privada)"),
    GOOGLE_ERROR_HTML("HTML de erro do Google (link/GID inválido)"),
    EMPTY_BODY("Resposta vazia"),
    HTTP_ERROR("Erro HTTP"),
    NETWORK_ERROR("Erro de rede"),
    INVALID_URL("Link inválido")
}

data class NotyrSheetsColumnMapping(
    val fieldLabel: String,
    val headerName: String?,
    val columnIndex: Int,
    val note: String? = null
)

data class NotyrCsvParseResult(
    val leads: List<NotyrCrmLead>,
    val delimiter: Char,
    val totalRows: Int,
    val headerRowNumber: Int,
    val headers: List<String>,
    val sampleRows: List<List<String>>,
    val columnMappings: List<NotyrSheetsColumnMapping>,
    val skippedCount: Int,
    val skipReasons: List<String>
)

data class NotyrSheetsDiagnosticReport(
    val inputUrl: String,
    val urlKind: NotyrSheetUrlKind,
    val spreadsheetId: String?,
    val gid: String?,
    val exportUrl: String?,
    val redirectChain: List<String> = emptyList(),
    val finalUrl: String? = null,
    val finalHttpStatus: Int? = null,
    val contentType: String? = null,
    val charset: String? = null,
    val bodyBytes: Int = 0,
    val responseKind: NotyrSheetsResponseKind,
    val summaryMessage: String,
    val delimiterLabel: String? = null,
    val totalRows: Int = 0,
    val headerRowNumber: Int? = null,
    val detectedHeaders: List<String> = emptyList(),
    val sampleRows: List<List<String>> = emptyList(),
    val columnMappings: List<NotyrSheetsColumnMapping> = emptyList(),
    val importableCount: Int = 0,
    val skippedCount: Int = 0,
    val skipReasons: List<String> = emptyList()
) {
    val isSuccess: Boolean
        get() = responseKind == NotyrSheetsResponseKind.VALID_CSV && importableCount > 0

    fun formatCopyableText(): String = buildString {
        appendLine("NOTYR CRM — Diagnóstico Google Sheets")
        appendLine("Resultado: ${responseKind.label}")
        appendLine("Resumo: $summaryMessage")
        appendLine("Tipo de link: ${urlKind.label}")
        appendLine("ID: ${spreadsheetId ?: "não identificado"} | GID: ${gid?.ifBlank { "padrão" } ?: "padrão"}")
        if (!exportUrl.isNullOrBlank()) appendLine("URL exportada: $exportUrl")
        if (redirectChain.isNotEmpty()) appendLine("Saltos HTTP: ${redirectChain.joinToString(" -> ")}")
        if (finalHttpStatus != null) appendLine("Status final: HTTP $finalHttpStatus")
        if (!contentType.isNullOrBlank()) appendLine("Content-Type: $contentType (charset: ${charset ?: "UTF-8"})")
        if (bodyBytes > 0) appendLine("Tamanho: $bodyBytes bytes")
        if (delimiterLabel != null) {
            appendLine("Delimitador: $delimiterLabel | Linhas não vazias: $totalRows | Cabeçalho: linha ${headerRowNumber ?: 1}")
        }
        if (detectedHeaders.isNotEmpty()) {
            appendLine("Cabeçalhos: ${detectedHeaders.joinToString(" | ")}")
        }
        if (columnMappings.isNotEmpty()) {
            appendLine("Mapeamento:")
            columnMappings.forEach { m ->
                val target = if (m.headerName != null) {
                    "\"${m.headerName}\" (col ${m.columnIndex + 1})"
                } else {
                    m.note ?: "não encontrada"
                }
                appendLine("- ${m.fieldLabel} <- $target")
            }
        }
        if (totalRows > 0) {
            appendLine("Importáveis: $importableCount | Ignoradas: $skippedCount")
            if (skipReasons.isNotEmpty()) {
                appendLine("Motivos ignorados: ${skipReasons.joinToString("; ")}")
            }
        }
        if (sampleRows.isNotEmpty()) {
            appendLine("Amostra (${sampleRows.size} linha(s)):")
            sampleRows.forEachIndexed { idx, row ->
                appendLine("${idx + 1}: ${row.joinToString(" | ").take(180)}")
            }
        }
    }.trim()
}

data class NotyrCrmSyncOutcome(
    val importedCount: Int?,
    val report: NotyrSheetsDiagnosticReport,
    val errorMessage: String? = null
)

/**
 * Seleciona os leads ativos prioritários para o Radar CRM da tela inicial:
 * exclui Fechado/Perdido, prioriza quem tem próximo passo definido e ordena por atualização recente.
 */
fun resolveRadarCrmLeads(
    leads: List<NotyrCrmLead>,
    maxItems: Int = 3
): List<NotyrCrmLead> = leads
    .filter { lead ->
        !lead.status.equals("Fechado", ignoreCase = true) &&
            !lead.status.equals("Perdido", ignoreCase = true)
    }
    .sortedWith(
        compareBy<NotyrCrmLead> { if (it.nextStep.isNotBlank()) 0 else 1 }
            .thenByDescending { it.updatedAt }
    )
    .take(maxItems.coerceAtLeast(0))

/**
 * Busca leads do CRM sem sensibilidade a acentos por nome, empresa, telefone, status ou observações.
 */
fun searchCrmLeads(
    leads: List<NotyrCrmLead>,
    query: String
): List<NotyrCrmLead> {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) return emptyList()
    val normQuery = Normalizer.normalize(cleanQuery.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    val digitQuery = cleanQuery.filter { it.isDigit() }

    return leads.filter { lead ->
        val haystack = Normalizer.normalize(
            "${lead.name} ${lead.company} ${lead.phone} ${lead.email} ${lead.status} ${lead.nextStep} ${lead.notes}".lowercase(),
            Normalizer.Form.NFD
        ).replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val textMatch = haystack.contains(normQuery)
        val phoneMatch = digitQuery.length >= 3 && lead.phone.filter { it.isDigit() }.contains(digitQuery)
        textMatch || phoneMatch
    }
}

/**
 * Normalização de telefones brasileiros (com DDI +55 automático) para redirecionamento
 * direto ao WhatsApp (https://wa.me/...) e ao discador nativo do telefone (tel:+...).
 */
object NotyrPhoneLinks {

    fun normalizeDigits(raw: String): String {
        val digitsOnly = raw.filter { it.isDigit() }
        if (digitsOnly.length < 8) return ""
        val withoutLeadingZero = if (digitsOnly.startsWith("0") && digitsOnly.length in 11..12) {
            digitsOnly.drop(1)
        } else {
            digitsOnly
        }
        return when {
            withoutLeadingZero.startsWith("55") && withoutLeadingZero.length in 12..13 -> withoutLeadingZero
            withoutLeadingZero.length in 10..11 -> "55$withoutLeadingZero"
            else -> withoutLeadingZero
        }
    }

    fun buildWhatsAppUrl(rawPhone: String, prefilledMessage: String? = null): String? {
        val digits = normalizeDigits(rawPhone)
        if (digits.length < 10) return null
        val base = "https://wa.me/$digits"
        val cleanMsg = prefilledMessage?.trim().orEmpty()
        return if (cleanMsg.isNotEmpty()) {
            val encoded = URLEncoder.encode(cleanMsg, "UTF-8").replace("+", "%20")
            "$base?text=$encoded"
        } else {
            base
        }
    }

    fun buildDialUri(rawPhone: String): String? {
        val digits = normalizeDigits(rawPhone)
        if (digits.length < 8) return null
        return if (digits.length >= 12) "tel:+$digits" else "tel:$digits"
    }

    fun formatDisplayPhone(rawPhone: String): String {
        val digits = normalizeDigits(rawPhone)
        if (digits.isEmpty()) return rawPhone.trim()
        val local = if (digits.startsWith("55") && digits.length in 12..13) digits.drop(2) else digits
        return when (local.length) {
            11 -> "(${local.substring(0, 2)}) ${local.substring(2, 7)}-${local.substring(7)}"
            10 -> "(${local.substring(0, 2)}) ${local.substring(2, 6)}-${local.substring(6)}"
            else -> "+$digits"
        }
    }
}

/**
 * Parser puro para links (edit/share e publicado na web 2PACX) e exportação CSV do Google Sheets.
 */
object NotyrSheetsCsvParser {
    private val publishedIdRegex = Regex("""/spreadsheets/d/e/(2PACX-[a-zA-Z0-9_-]+)""")
    private val sheetIdRegex = Regex("""/spreadsheets/d/(?!e/)([a-zA-Z0-9_-]+)""")
    private val directPublishedIdRegex = Regex("""^(2PACX-[a-zA-Z0-9_-]{10,})$""")
    private val rawIdRegex = Regex("""^[a-zA-Z0-9_-]{20,}$""")
    private val gidRegex = Regex("""(?:[?&#]|^)gid=(\d+)""")

    private val nameKeywords = arrayOf("nome", "cliente", "lead", "contato", "pessoa", "responsavel", "decisor")
    private val companyKeywords = arrayOf("empresa", "negocio", "marca", "loja", "clinica", "estabelecimento", "razao social", "fantasia", "companhia")
    private val phoneKeywords = arrayOf("whatsapp", "wpp", "zap", "telefone", "celular", "cel", "fone", "numero", "phone", "tel")
    private val emailKeywords = arrayOf("email", "e mail")
    private val statusKeywords = arrayOf("status", "etapa", "funil", "situacao", "estagio", "fase", "temperatura")
    private val nextStepKeywords = arrayOf("proximo passo", "proxima acao", "follow", "retorno", "acao", "contato em")
    private val notesKeywords = arrayOf("observ", "nota", "detalhe", "coment", "resumo", "obs")
    private val extraNoteKeywords = arrayOf("nicho", "segmento", "instagram", "insta", "site", "url", "cidade", "bairro", "endereco")

    fun extractGid(rawInput: String): String? =
        gidRegex.find(rawInput.trim())?.groupValues?.getOrNull(1)

    fun parseSheetInput(rawInput: String, gidOverride: String? = null): NotyrSheetUrlInfo {
        val trimmed = rawInput.trim()
        val effectiveGid = gidOverride?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?: extractGid(trimmed)

        if (trimmed.isEmpty()) {
            return NotyrSheetUrlInfo(
                kind = NotyrSheetUrlKind.INVALID,
                id = null,
                gid = effectiveGid,
                exportUrl = null,
                openUrl = null
            )
        }

        publishedIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { pubId ->
            return buildPublishedInfo(pubId, effectiveGid)
        }

        directPublishedIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { pubId ->
            return buildPublishedInfo(pubId, effectiveGid)
        }

        sheetIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { sheetId ->
            return NotyrSheetUrlInfo(
                kind = NotyrSheetUrlKind.EDIT_OR_SHARE,
                id = sheetId,
                gid = effectiveGid,
                exportUrl = buildStandardExportUrl(sheetId, effectiveGid),
                openUrl = buildStandardOpenUrl(sheetId, effectiveGid)
            )
        }

        if (rawIdRegex.matches(trimmed)) {
            return NotyrSheetUrlInfo(
                kind = NotyrSheetUrlKind.DIRECT_ID,
                id = trimmed,
                gid = effectiveGid,
                exportUrl = buildStandardExportUrl(trimmed, effectiveGid),
                openUrl = buildStandardOpenUrl(trimmed, effectiveGid)
            )
        }

        return NotyrSheetUrlInfo(
            kind = NotyrSheetUrlKind.INVALID,
            id = null,
            gid = effectiveGid,
            exportUrl = null,
            openUrl = null
        )
    }

    private fun buildPublishedInfo(pubId: String, gid: String?): NotyrSheetUrlInfo {
        val exportUrl = if (gid != null) {
            "https://docs.google.com/spreadsheets/d/e/$pubId/pub?gid=$gid&single=true&output=csv"
        } else {
            "https://docs.google.com/spreadsheets/d/e/$pubId/pub?output=csv"
        }
        val openUrl = if (gid != null) {
            "https://docs.google.com/spreadsheets/d/e/$pubId/pubhtml?gid=$gid&single=true"
        } else {
            "https://docs.google.com/spreadsheets/d/e/$pubId/pubhtml"
        }
        return NotyrSheetUrlInfo(
            kind = NotyrSheetUrlKind.PUBLISHED_WEB,
            id = pubId,
            gid = gid,
            exportUrl = exportUrl,
            openUrl = openUrl
        )
    }

    private fun buildStandardExportUrl(id: String, gid: String?): String =
        if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$id/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$id/export?format=csv"
        }

    private fun buildStandardOpenUrl(id: String, gid: String?): String =
        if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$id/edit"
        }

    fun extractSpreadsheetId(rawInput: String): String? = parseSheetInput(rawInput).id

    fun buildCsvExportUrl(rawInput: String, gidOverride: String? = null): String? =
        parseSheetInput(rawInput, gidOverride).exportUrl

    fun buildSpreadsheetOpenUrl(rawInput: String, gidOverride: String? = null): String? =
        parseSheetInput(rawInput, gidOverride).openUrl

    fun detectCsvDelimiter(csvText: String): Char {
        val clean = csvText.removePrefix("\uFEFF")
        val sampleLines = clean.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(5)
            .toList()
        if (sampleLines.isEmpty()) return ','

        val candidates = listOf(',', ';', '\t')
        val counts = mutableMapOf<Char, Int>()
        candidates.forEach { counts[it] = 0 }

        sampleLines.forEach { line ->
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                when {
                    inQuotes && c == '"' -> {
                        if (i + 1 < line.length && line[i + 1] == '"') {
                            i++
                        } else {
                            inQuotes = false
                        }
                    }
                    !inQuotes && c == '"' -> inQuotes = true
                    !inQuotes && c in counts -> counts[c] = (counts[c] ?: 0) + 1
                }
                i++
            }
        }

        val best = candidates.maxByOrNull { counts[it] ?: 0 } ?: ','
        return if ((counts[best] ?: 0) > 0) best else ','
    }

    fun delimiterLabel(delimiter: Char): String = when (delimiter) {
        ';' -> "Ponto e vírgula (;)"
        '\t' -> "Tabulação (TAB)"
        else -> "Vírgula (,)"
    }

    fun parseCsvRows(csvText: String, delimiter: Char = detectCsvDelimiter(csvText)): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val clean = csvText.removePrefix("\uFEFF")

        while (i < clean.length) {
            val c = clean[i]
            when {
                inQuotes && c == '"' -> {
                    if (i + 1 < clean.length && clean[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                }
                !inQuotes && c == '"' -> inQuotes = true
                !inQuotes && c == delimiter -> {
                    currentRow.add(field.toString().trim())
                    field.setLength(0)
                }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < clean.length && clean[i + 1] == '\n') i++
                    currentRow.add(field.toString().trim())
                    field.setLength(0)
                    if (currentRow.any { it.isNotEmpty() }) {
                        rows.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                else -> field.append(c)
            }
            i++
        }
        currentRow.add(field.toString().trim())
        if (currentRow.any { it.isNotEmpty() }) {
            rows.add(currentRow.toList())
        }
        return rows
    }

    fun detectHeaderRowIndex(rows: List<List<String>>): Int {
        if (rows.isEmpty()) return 0
        val allFieldKeywords = listOf(
            nameKeywords,
            companyKeywords,
            phoneKeywords,
            emailKeywords,
            statusKeywords,
            nextStepKeywords,
            notesKeywords,
            extraNoteKeywords
        )
        val hasMultiColRow = rows.any { row -> row.count { it.isNotBlank() } >= 2 }

        var bestIndex = -1
        var bestScore = 0
        val maxScan = minOf(rows.size, 10)

        for (rowIdx in 0 until maxScan) {
            val row = rows[rowIdx]
            val nonBlankCount = row.count { it.isNotBlank() }
            if (hasMultiColRow && nonBlankCount < 2) continue

            val normalizedCells = row.map(::normalizeHeader)
            var score = 0
            val matchedGroups = mutableSetOf<Int>()

            normalizedCells.forEach { cell ->
                if (cell.isEmpty() || cell.length > 42) return@forEach
                for ((groupIdx, keywords) in allFieldKeywords.withIndex()) {
                    if (groupIdx in matchedGroups) continue
                    if (keywords.any { kw -> cell == kw || (kw.length >= 4 && cell.contains(kw)) || matchesWordToken(cell, kw) }) {
                        matchedGroups.add(groupIdx)
                        score += if (groupIdx <= 2) 3 else 2
                        break
                    }
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestIndex = rowIdx
            }
        }

        if (bestIndex >= 0 && bestScore > 0) return bestIndex
        return rows.indexOfFirst { row -> row.count { it.isNotBlank() } >= 2 }.takeIf { it >= 0 } ?: 0
    }

    fun parseCsvDetailed(
        csvText: String,
        sourceTab: String = "Google Sheets",
        sourceGid: String = "",
        nowEpochMillis: Long = System.currentTimeMillis()
    ): NotyrCsvParseResult {
        val delimiter = detectCsvDelimiter(csvText)
        val rows = parseCsvRows(csvText, delimiter)
        val sampleRows = rows.take(3)

        if (rows.isEmpty()) {
            return NotyrCsvParseResult(
                leads = emptyList(),
                delimiter = delimiter,
                totalRows = 0,
                headerRowNumber = 0,
                headers = emptyList(),
                sampleRows = emptyList(),
                columnMappings = emptyList(),
                skippedCount = 0,
                skipReasons = listOf("Nenhuma linha encontrada no arquivo CSV.")
            )
        }

        val headerIdx = detectHeaderRowIndex(rows)
        val rawHeaders = rows[headerIdx]
        val normalizedHeaders = rawHeaders.map(::normalizeHeader)
        val claimedIndices = mutableSetOf<Int>()

        fun claimCol(vararg keywords: String): Int {
            for (idx in normalizedHeaders.indices) {
                if (idx in claimedIndices) continue
                val h = normalizedHeaders[idx]
                if (h.isNotEmpty() && keywords.any { kw -> h == kw }) {
                    claimedIndices.add(idx)
                    return idx
                }
            }
            for (idx in normalizedHeaders.indices) {
                if (idx in claimedIndices) continue
                val h = normalizedHeaders[idx]
                if (h.isNotEmpty() && keywords.any { kw -> (kw.length >= 4 && h.contains(kw)) || matchesWordToken(h, kw) }) {
                    claimedIndices.add(idx)
                    return idx
                }
            }
            return -1
        }

        val nameIdx = claimCol(*nameKeywords).let { found ->
            if (found >= 0) found else -1
        }
        val phoneIdx = claimCol(*phoneKeywords)
        val companyIdx = claimCol(*companyKeywords)
        val emailIdx = claimCol(*emailKeywords)
        val statusIdx = claimCol(*statusKeywords)
        val nextStepIdx = claimCol(*nextStepKeywords)
        val notesIdx = claimCol(*notesKeywords)

        val resolvedNameIdx = if (nameIdx >= 0) {
            nameIdx
        } else {
            val firstFree = rawHeaders.indices.firstOrNull { it !in claimedIndices } ?: 0
            if (firstFree >= 0) claimedIndices.add(firstFree)
            firstFree
        }

        val extraNoteColumns = rawHeaders.indices.mapNotNull { idx ->
            if (idx in claimedIndices) return@mapNotNull null
            val norm = normalizedHeaders[idx]
            if (norm.isNotEmpty() && extraNoteKeywords.any { kw -> norm == kw || norm.contains(kw) }) {
                idx to rawHeaders[idx].trim()
            } else {
                null
            }
        }

        val columnMappings = buildList {
            fun addMapping(label: String, idx: Int, fallbackNote: String? = null) {
                add(
                    NotyrSheetsColumnMapping(
                        fieldLabel = label,
                        headerName = if (idx >= 0) rawHeaders.getOrNull(idx)?.ifBlank { "Coluna ${idx + 1}" } else null,
                        columnIndex = idx,
                        note = fallbackNote
                    )
                )
            }
            addMapping("Nome", resolvedNameIdx, if (nameIdx < 0) "fallback coluna ${resolvedNameIdx + 1}" else null)
            addMapping("Empresa", companyIdx)
            addMapping("Telefone/WhatsApp", phoneIdx)
            addMapping("E-mail", emailIdx)
            addMapping("Status", statusIdx, "padrão \"Novo\"")
            addMapping("Próximo passo", nextStepIdx)
            val notesFallback = if (extraNoteColumns.isNotEmpty()) {
                "complementada por ${extraNoteColumns.joinToString(", ") { it.second }}"
            } else {
                null
            }
            addMapping("Observações", notesIdx, notesFallback)
        }

        if (rows.size <= headerIdx + 1) {
            return NotyrCsvParseResult(
                leads = emptyList(),
                delimiter = delimiter,
                totalRows = rows.size,
                headerRowNumber = headerIdx + 1,
                headers = rawHeaders,
                sampleRows = sampleRows,
                columnMappings = columnMappings,
                skippedCount = 0,
                skipReasons = listOf("A planilha tem cabeçalho, mas nenhuma linha de dados abaixo dele.")
            )
        }

        val cleanGid = sourceGid.trim().filter(Char::isDigit)
        val tabKey = normalizeHeader(sourceTab).replace(" ", "_").ifEmpty { "sheet" }
        val gidKey = cleanGid.ifEmpty { "default" }
        val usedIds = mutableSetOf<String>()
        val result = mutableListOf<NotyrCrmLead>()
        var skippedCount = 0
        var missingIdentityCount = 0

        rows.drop(headerIdx + 1).forEachIndexed { offset, cols ->
            val sheetRow = headerIdx + offset + 2
            val name = cols.getOrNull(resolvedNameIdx).orEmpty().trim()
            val phone = if (phoneIdx >= 0) cols.getOrNull(phoneIdx).orEmpty().trim() else ""
            val company = if (companyIdx >= 0) cols.getOrNull(companyIdx).orEmpty().trim() else ""
            if (name.isEmpty() && phone.isEmpty() && company.isEmpty()) {
                skippedCount++
                missingIdentityCount++
                return@forEachIndexed
            }

            val baseNotes = if (notesIdx >= 0) cols.getOrNull(notesIdx).orEmpty().trim() else ""
            val extraParts = extraNoteColumns.mapNotNull { (colIdx, label) ->
                val value = cols.getOrNull(colIdx).orEmpty().trim()
                if (value.isNotEmpty()) "$label: $value" else null
            }
            val mergedNotes = buildList {
                if (baseNotes.isNotEmpty()) add(baseNotes)
                addAll(extraParts)
            }.joinToString(" · ")

            val displayName = name.ifEmpty { company.ifEmpty { phone } }
            val stableKey = NotyrPhoneLinks.normalizeDigits(phone).ifEmpty {
                normalizeHeader(displayName).replace(" ", "_")
            }
            val baseLeadId = "sheet_${tabKey}_${gidKey}_${stableKey}_$sheetRow"
            var leadId = baseLeadId
            var suffix = 2
            while (!usedIds.add(leadId)) {
                leadId = "${baseLeadId}_$suffix"
                suffix++
            }

            result.add(
                NotyrCrmLead(
                    id = leadId,
                    name = displayName,
                    company = company,
                    phone = phone,
                    email = if (emailIdx >= 0) cols.getOrNull(emailIdx).orEmpty().trim() else "",
                    status = if (statusIdx >= 0) cols.getOrNull(statusIdx).orEmpty().trim().ifEmpty { "Novo" } else "Novo",
                    nextStep = if (nextStepIdx >= 0) cols.getOrNull(nextStepIdx).orEmpty().trim() else "",
                    notes = mergedNotes,
                    sourceTab = sourceTab,
                    sourceGid = cleanGid,
                    sheetRowNumber = sheetRow,
                    updatedAt = nowEpochMillis
                )
            )
        }

        val skipReasons = buildList {
            if (missingIdentityCount > 0) {
                add("$missingIdentityCount linha(s) sem nome, telefone ou empresa")
            }
        }

        return NotyrCsvParseResult(
            leads = result,
            delimiter = delimiter,
            totalRows = rows.size,
            headerRowNumber = headerIdx + 1,
            headers = rawHeaders,
            sampleRows = sampleRows,
            columnMappings = columnMappings,
            skippedCount = skippedCount,
            skipReasons = skipReasons
        )
    }

    fun mapCsvToLeads(
        csvText: String,
        sourceTab: String = "Google Sheets",
        nowEpochMillis: Long = System.currentTimeMillis(),
        sourceGid: String = ""
    ): List<NotyrCrmLead> = parseCsvDetailed(
        csvText = csvText,
        sourceTab = sourceTab,
        sourceGid = sourceGid,
        nowEpochMillis = nowEpochMillis
    ).leads

    /**
     * Faz merge seguro de uma aba sincronizada:
     * - Preserva todos os leads manuais e todos os leads sincronizados de OUTRAS abas.
     * - Preserva `updatedAt` (e `id`) de leads existentes quando os dados de negócio não mudaram,
     *   casando por chave estável (telefone normalizado -> nome+empresa -> número da linha).
     */
    fun mergeImportedLeadsPreservingTimestamps(
        existingLeads: List<NotyrCrmLead>,
        importedLeads: List<NotyrCrmLead>,
        tabLabel: String,
        sourceGid: String,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): List<NotyrCrmLead> {
        val cleanGid = sourceGid.trim().filter(Char::isDigit)

        fun belongsToTargetTab(lead: NotyrCrmLead): Boolean {
            if (lead.sheetRowNumber == null) return false
            return if (cleanGid.isNotEmpty() && lead.sourceGid.isNotEmpty()) {
                lead.sourceGid == cleanGid
            } else if (cleanGid.isNotEmpty() && lead.sourceGid.isEmpty()) {
                lead.sourceTab.equals(tabLabel, ignoreCase = true)
            } else {
                lead.sourceGid.isEmpty() && lead.sourceTab.equals(tabLabel, ignoreCase = true)
            }
        }

        val existingFromSameTab = existingLeads.filter(::belongsToTargetTab)
        val preservedOthers = existingLeads.filterNot(::belongsToTargetTab)
        val consumedExistingIds = mutableSetOf<String>()

        fun phoneKey(lead: NotyrCrmLead): String = NotyrPhoneLinks.normalizeDigits(lead.phone)
        fun nameCompanyKey(lead: NotyrCrmLead): String {
            val n = normalizeHeader(lead.name)
            val c = normalizeHeader(lead.company)
            return if (n.isNotEmpty() || c.isNotEmpty()) "$n|$c" else ""
        }

        val byPhone = existingFromSameTab.groupBy(::phoneKey)
        val byNameCompany = existingFromSameTab.groupBy(::nameCompanyKey)
        val byRow = existingFromSameTab.groupBy { it.sheetRowNumber }

        fun findMatch(incoming: NotyrCrmLead): NotyrCrmLead? {
            val pKey = phoneKey(incoming)
            if (pKey.length >= 8) {
                byPhone[pKey]?.firstOrNull { it.id !in consumedExistingIds }?.let { return it }
            }
            val ncKey = nameCompanyKey(incoming)
            if (ncKey.isNotEmpty()) {
                byNameCompany[ncKey]?.firstOrNull { it.id !in consumedExistingIds }?.let { return it }
            }
            incoming.sheetRowNumber?.let { row ->
                byRow[row]?.firstOrNull { it.id !in consumedExistingIds }?.let { return it }
            }
            return null
        }

        fun hasBusinessChanges(existing: NotyrCrmLead, incoming: NotyrCrmLead): Boolean =
            existing.name != incoming.name ||
                existing.company != incoming.company ||
                existing.phone != incoming.phone ||
                existing.email != incoming.email ||
                existing.status != incoming.status ||
                existing.nextStep != incoming.nextStep ||
                existing.notes != incoming.notes

        val usedFinalIds = preservedOthers.map { it.id }.toMutableSet()
        val mergedTabLeads = importedLeads.map { incoming ->
            val match = findMatch(incoming)
            val candidateId = if (match != null) {
                consumedExistingIds.add(match.id)
                match.id
            } else {
                incoming.id
            }
            var finalId = candidateId
            var suffix = 2
            while (!usedFinalIds.add(finalId)) {
                finalId = "${candidateId}_$suffix"
                suffix++
            }
            val resolvedUpdatedAt = if (match != null && !hasBusinessChanges(match, incoming)) {
                match.updatedAt
            } else {
                nowEpochMillis
            }
            incoming.copy(
                id = finalId,
                sourceTab = tabLabel,
                sourceGid = cleanGid,
                updatedAt = resolvedUpdatedAt
            )
        }

        return mergedTabLeads + preservedOthers
    }

    fun classifyResponse(
        httpStatus: Int,
        contentType: String?,
        body: String
    ): Pair<NotyrSheetsResponseKind, String> {
        if (httpStatus !in 200..299) {
            return NotyrSheetsResponseKind.HTTP_ERROR to
                "Não foi possível ler a planilha (HTTP $httpStatus). Verifique o link e o compartilhamento."
        }
        val trimmed = body.trimStart()
        if (trimmed.isEmpty()) {
            return NotyrSheetsResponseKind.EMPTY_BODY to
                "O Google retornou uma resposta vazia para essa aba."
        }
        val looksHtml = trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            (contentType?.contains("text/html", ignoreCase = true) == true)
        if (looksHtml) {
            val lower = trimmed.lowercase()
            val isLogin = listOf(
                "accounts.google.com",
                "servicelogin",
                "sign in",
                "fazer login",
                "google-signin",
                "passwd"
            ).any { lower.contains(it) }
            return if (isLogin) {
                NotyrSheetsResponseKind.GOOGLE_LOGIN_HTML to
                    "O Google retornou a tela de login. Libere 'Qualquer pessoa com o link (Leitor)' ou publique a aba na web."
            } else {
                NotyrSheetsResponseKind.GOOGLE_ERROR_HTML to
                    "O Google retornou uma página HTML em vez de CSV. Confira se o link, o ID ou o GID da aba existem."
            }
        }
        return NotyrSheetsResponseKind.VALID_CSV to "CSV recebido com sucesso."
    }

    private fun matchesWordToken(haystack: String, keyword: String): Boolean {
        if (keyword.isEmpty() || keyword.contains(" ")) return false
        return haystack.split(" ").any { it == keyword }
    }

    private fun normalizeHeader(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

private data class SheetHttpFetchResult(
    val finalUrl: String,
    val redirectChain: List<String>,
    val statusCode: Int,
    val contentType: String?,
    val charsetName: String,
    val bodyBytes: Int,
    val bodyText: String
)

object NotyrCrmStore {
    private const val PREFS_NAME = "notyr_crm_store"
    private const val KEY_STATE_JSON = "crm_state_json"
    private const val MAX_REDIRECTS = 5
    private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 NOTYR/1.0"
    private val charsetRegex = Regex("""charset=([^;\s"]+)""", RegexOption.IGNORE_CASE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(NotyrCrmState())
    val state: StateFlow<NotyrCrmState> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val raw = sp.getString(KEY_STATE_JSON, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<NotyrCrmState>(raw) }.getOrNull()
            if (decoded != null) {
                _state.value = decoded
            }
        }
    }

    private fun persist(newState: NotyrCrmState) {
        _state.value = newState
        val encoded = runCatching { json.encodeToString(newState) }.getOrNull() ?: return
        prefs?.edit()?.putString(KEY_STATE_JSON, encoded)?.apply()
    }

    fun upsertLead(lead: NotyrCrmLead) {
        val updatedLead = lead.copy(updatedAt = System.currentTimeMillis())
        val current = _state.value
        val exists = current.leads.any { it.id == updatedLead.id }
        val nextLeads = if (exists) {
            current.leads.map { if (it.id == updatedLead.id) updatedLead else it }
        } else {
            listOf(updatedLead) + current.leads
        }
        persist(current.copy(leads = nextLeads))
    }

    fun updateLeadStatus(leadId: String, newStatus: String) {
        val current = _state.value
        val nextLeads = current.leads.map { lead ->
            if (lead.id == leadId) lead.copy(status = newStatus, updatedAt = System.currentTimeMillis()) else lead
        }
        persist(current.copy(leads = nextLeads))
    }

    fun deleteLead(leadId: String) {
        val current = _state.value
        persist(current.copy(leads = current.leads.filterNot { it.id == leadId }))
    }

    fun saveSheetConfig(spreadsheetUrl: String, gid: String) {
        val current = _state.value
        persist(
            current.copy(
                spreadsheetUrl = spreadsheetUrl.trim(),
                spreadsheetGid = gid.trim()
            )
        )
    }

    fun saveSheetTab(label: String, gid: String) {
        val cleanLabel = label.trim()
        val cleanGid = gid.trim().filter(Char::isDigit)
        if (cleanLabel.isEmpty() || cleanGid.isEmpty()) return
        val current = _state.value
        val withoutSame = current.savedTabs.filterNot { it.gid == cleanGid }
        persist(current.copy(savedTabs = withoutSame + NotyrCrmSheetTab(label = cleanLabel, gid = cleanGid)))
    }

    fun removeSheetTab(gid: String) {
        val current = _state.value
        persist(current.copy(savedTabs = current.savedTabs.filterNot { it.gid == gid }))
    }

    fun replaceStateFromBackup(incoming: NotyrCrmState) {
        persist(incoming)
    }

    fun mergeStateFromBackup(incoming: NotyrCrmState) {
        val current = _state.value
        val existingIds = current.leads.map { it.id }.toSet()
        val newLeads = incoming.leads.filterNot { it.id in existingIds }
        val existingGids = current.savedTabs.map { it.gid }.toSet()
        val newTabs = incoming.savedTabs.filterNot { it.gid in existingGids }
        persist(
            current.copy(
                leads = current.leads + newLeads,
                spreadsheetUrl = current.spreadsheetUrl.ifBlank { incoming.spreadsheetUrl },
                spreadsheetGid = current.spreadsheetGid.ifBlank { incoming.spreadsheetGid },
                lastSyncedAt = current.lastSyncedAt ?: incoming.lastSyncedAt,
                savedTabs = current.savedTabs + newTabs
            )
        )
    }

    private fun extractCharsetName(contentType: String?): String {
        val raw = contentType?.let { charsetRegex.find(it)?.groupValues?.getOrNull(1) }?.trim()
        if (raw.isNullOrEmpty()) return "UTF-8"
        return runCatching { Charset.forName(raw).name() }.getOrDefault("UTF-8")
    }

    private fun fetchSheetCsvWithRedirects(startUrl: String): SheetHttpFetchResult {
        var currentUrl = startUrl
        val redirectChain = mutableListOf<String>()

        for (hop in 0..MAX_REDIRECTS) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
                setRequestProperty("Accept", "text/csv,text/plain,*/*;q=0.8")
            }

            try {
                val code = connection.responseCode
                val location = connection.getHeaderField("Location")?.trim()
                val isRedirect = code in setOf(301, 302, 303, 307, 308)

                if (isRedirect && !location.isNullOrEmpty()) {
                    if (hop >= MAX_REDIRECTS) {
                        redirectChain.add("$code (limite de redirecionamentos)")
                        return SheetHttpFetchResult(
                            finalUrl = currentUrl,
                            redirectChain = redirectChain,
                            statusCode = code,
                            contentType = connection.contentType,
                            charsetName = "UTF-8",
                            bodyBytes = 0,
                            bodyText = ""
                        )
                    }
                    val resolvedNext = URL(URL(currentUrl), location).toString()
                    val nextHost = runCatching { URL(resolvedNext).host }.getOrDefault(resolvedNext.take(40))
                    redirectChain.add("$code -> $nextHost")
                    currentUrl = resolvedNext
                    continue
                }

                redirectChain.add("$code")
                val contentType = connection.contentType
                val charsetName = extractCharsetName(contentType)
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val rawBytes = stream?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                } ?: ByteArray(0)

                val bodyText = runCatching {
                    String(rawBytes, Charset.forName(charsetName))
                }.getOrElse {
                    String(rawBytes, Charsets.UTF_8)
                }

                return SheetHttpFetchResult(
                    finalUrl = currentUrl,
                    redirectChain = redirectChain,
                    statusCode = code,
                    contentType = contentType,
                    charsetName = charsetName,
                    bodyBytes = rawBytes.size,
                    bodyText = bodyText
                )
            } finally {
                connection.disconnect()
            }
        }

        throw IllegalStateException("Número máximo de redirecionamentos excedido.")
    }

    private fun runFetchAndParse(
        spreadsheetUrl: String,
        gidOverride: String,
        tabLabelOverride: String?
    ): Pair<NotyrSheetsDiagnosticReport, NotyrCsvParseResult?> {
        val cleanUrl = spreadsheetUrl.trim()
        val urlInfo = NotyrSheetsCsvParser.parseSheetInput(cleanUrl, gidOverride)
        val effectiveGid = urlInfo.gid.orEmpty()
        val exportUrl = urlInfo.exportUrl

        if (exportUrl == null) {
            return NotyrSheetsDiagnosticReport(
                inputUrl = cleanUrl,
                urlKind = urlInfo.kind,
                spreadsheetId = urlInfo.id,
                gid = urlInfo.gid,
                exportUrl = null,
                responseKind = NotyrSheetsResponseKind.INVALID_URL,
                summaryMessage = "Informe um link válido do Google Sheets (edição/compartilhamento, publicado 2PACX ou ID)."
            ) to null
        }

        val current = _state.value
        val savedLabel = current.savedTabs.firstOrNull { it.gid == effectiveGid }?.label
        val tabLabel = tabLabelOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: savedLabel
            ?: if (effectiveGid.isNotEmpty()) "Aba $effectiveGid" else "Google Sheets"

        val fetch = try {
            fetchSheetCsvWithRedirects(exportUrl)
        } catch (err: Exception) {
            return NotyrSheetsDiagnosticReport(
                inputUrl = cleanUrl,
                urlKind = urlInfo.kind,
                spreadsheetId = urlInfo.id,
                gid = urlInfo.gid,
                exportUrl = exportUrl,
                responseKind = NotyrSheetsResponseKind.NETWORK_ERROR,
                summaryMessage = err.message ?: "Falha de conexão ao acessar o Google Sheets."
            ) to null
        }

        val (responseKind, baseMsg) = NotyrSheetsCsvParser.classifyResponse(
            httpStatus = fetch.statusCode,
            contentType = fetch.contentType,
            body = fetch.bodyText
        )

        if (responseKind != NotyrSheetsResponseKind.VALID_CSV) {
            return NotyrSheetsDiagnosticReport(
                inputUrl = cleanUrl,
                urlKind = urlInfo.kind,
                spreadsheetId = urlInfo.id,
                gid = urlInfo.gid,
                exportUrl = exportUrl,
                redirectChain = fetch.redirectChain,
                finalUrl = fetch.finalUrl,
                finalHttpStatus = fetch.statusCode,
                contentType = fetch.contentType,
                charset = fetch.charsetName,
                bodyBytes = fetch.bodyBytes,
                responseKind = responseKind,
                summaryMessage = baseMsg
            ) to null
        }

        val now = System.currentTimeMillis()
        val parsed = NotyrSheetsCsvParser.parseCsvDetailed(
            csvText = fetch.bodyText,
            sourceTab = tabLabel,
            sourceGid = effectiveGid,
            nowEpochMillis = now
        )
        val summary = if (parsed.leads.isNotEmpty()) {
            "${parsed.leads.size} lead(s) pronto(s) para importar (cabeçalho na linha ${parsed.headerRowNumber})."
        } else {
            "CSV lido, mas nenhum lead válido encontrado. Confira o mapeamento e as linhas abaixo."
        }

        return NotyrSheetsDiagnosticReport(
            inputUrl = cleanUrl,
            urlKind = urlInfo.kind,
            spreadsheetId = urlInfo.id,
            gid = urlInfo.gid,
            exportUrl = exportUrl,
            redirectChain = fetch.redirectChain,
            finalUrl = fetch.finalUrl,
            finalHttpStatus = fetch.statusCode,
            contentType = fetch.contentType,
            charset = fetch.charsetName,
            bodyBytes = fetch.bodyBytes,
            responseKind = responseKind,
            summaryMessage = summary,
            delimiterLabel = NotyrSheetsCsvParser.delimiterLabel(parsed.delimiter),
            totalRows = parsed.totalRows,
            headerRowNumber = parsed.headerRowNumber,
            detectedHeaders = parsed.headers,
            sampleRows = parsed.sampleRows,
            columnMappings = parsed.columnMappings,
            importableCount = parsed.leads.size,
            skippedCount = parsed.skippedCount,
            skipReasons = parsed.skipReasons
        ) to parsed
    }

    suspend fun diagnoseGoogleSheetsCsv(
        spreadsheetUrl: String,
        gidOverride: String = "",
        tabLabelOverride: String? = null
    ): NotyrSheetsDiagnosticReport = withContext(Dispatchers.IO) {
        runFetchAndParse(spreadsheetUrl, gidOverride, tabLabelOverride).first
    }

    suspend fun syncWithDiagnostics(
        spreadsheetUrl: String,
        gidOverride: String = "",
        tabLabelOverride: String? = null
    ): NotyrCrmSyncOutcome = withContext(Dispatchers.IO) {
        val cleanUrl = spreadsheetUrl.trim()
        val (report, parsed) = runFetchAndParse(cleanUrl, gidOverride, tabLabelOverride)

        if (parsed == null || report.responseKind != NotyrSheetsResponseKind.VALID_CSV) {
            return@withContext NotyrCrmSyncOutcome(
                importedCount = null,
                report = report,
                errorMessage = report.summaryMessage
            )
        }

        if (parsed.leads.isEmpty()) {
            return@withContext NotyrCrmSyncOutcome(
                importedCount = null,
                report = report,
                errorMessage = "Nenhum lead encontrado. Confira se os cabeçalhos (Nome, WhatsApp, Status...) estão presentes."
            )
        }

        val now = System.currentTimeMillis()
        val effectiveGid = report.gid.orEmpty()
        val current = _state.value
        val savedLabel = current.savedTabs.firstOrNull { it.gid == effectiveGid }?.label
        val tabLabel = tabLabelOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: savedLabel
            ?: if (effectiveGid.isNotEmpty()) "Aba $effectiveGid" else "Google Sheets"

        val merged = NotyrSheetsCsvParser.mergeImportedLeadsPreservingTimestamps(
            existingLeads = current.leads,
            importedLeads = parsed.leads,
            tabLabel = tabLabel,
            sourceGid = effectiveGid,
            nowEpochMillis = now
        )
        persist(
            current.copy(
                leads = merged,
                spreadsheetUrl = cleanUrl,
                spreadsheetGid = effectiveGid,
                lastSyncedAt = now
            )
        )
        NotyrCrmSyncOutcome(
            importedCount = parsed.leads.size,
            report = report
        )
    }

    suspend fun syncFromGoogleSheetsCsv(
        spreadsheetUrl: String,
        gidOverride: String = "",
        tabLabelOverride: String? = null
    ): Result<Int> {
        val outcome = syncWithDiagnostics(spreadsheetUrl, gidOverride, tabLabelOverride)
        return if (outcome.importedCount != null) {
            Result.success(outcome.importedCount)
        } else {
            Result.failure(IllegalStateException(outcome.errorMessage ?: outcome.report.summaryMessage))
        }
    }
}
