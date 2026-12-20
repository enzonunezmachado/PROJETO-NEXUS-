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
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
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
 * Parser puro para links e exportação CSV de planilhas do Google Sheets.
 */
object NotyrSheetsCsvParser {
    private val sheetIdRegex = Regex("""/spreadsheets/d/([a-zA-Z0-9_-]+)""")
    private val rawIdRegex = Regex("""^[a-zA-Z0-9_-]{20,}$""")
    private val gidRegex = Regex("""(?:[?&#]|^)gid=(\d+)""")

    fun extractSpreadsheetId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        sheetIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        if (rawIdRegex.matches(trimmed)) return trimmed
        return null
    }

    fun extractGid(rawInput: String): String? =
        gidRegex.find(rawInput.trim())?.groupValues?.getOrNull(1)

    fun buildCsvExportUrl(rawInput: String, gidOverride: String? = null): String? {
        val id = extractSpreadsheetId(rawInput) ?: return null
        val gid = gidOverride?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?: extractGid(rawInput)
        return if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$id/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$id/export?format=csv"
        }
    }

    fun buildSpreadsheetOpenUrl(rawInput: String, gidOverride: String? = null): String? {
        val id = extractSpreadsheetId(rawInput) ?: return null
        val gid = gidOverride?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?: extractGid(rawInput)
        return if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$id/edit"
        }
    }

    fun parseCsvRows(csvText: String): List<List<String>> {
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
                !inQuotes && c == ',' -> {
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

    fun mapCsvToLeads(
        csvText: String,
        sourceTab: String = "Google Sheets",
        nowEpochMillis: Long = System.currentTimeMillis()
    ): List<NotyrCrmLead> {
        val rows = parseCsvRows(csvText)
        if (rows.size < 2) return emptyList()

        val headers = rows.first().map(::normalizeHeader)
        fun colIndex(vararg keywords: String): Int =
            headers.indexOfFirst { h -> keywords.any { kw -> h == kw || h.contains(kw) } }

        val nameIdx = colIndex("nome", "cliente", "lead", "contato", "pessoa").let { if (it >= 0) it else 0 }
        val companyIdx = colIndex("empresa", "negocio", "marca", "loja", "clinica", "companhia")
        val phoneIdx = colIndex("whatsapp", "wpp", "telefone", "celular", "fone", "numero", "phone", "tel")
        val emailIdx = colIndex("email", "e mail")
        val statusIdx = colIndex("status", "etapa", "funil", "situacao", "estagio", "fase")
        val nextStepIdx = colIndex("proximo passo", "proxima acao", "follow", "acao", "retorno")
        val notesIdx = colIndex("observ", "nota", "detalhe", "coment", "resumo", "obs")

        val result = mutableListOf<NotyrCrmLead>()
        rows.drop(1).forEachIndexed { offset, cols ->
            val sheetRow = offset + 2
            val name = cols.getOrNull(nameIdx).orEmpty().trim()
            val phone = cols.getOrNull(phoneIdx).orEmpty().trim()
            val company = cols.getOrNull(companyIdx).orEmpty().trim()
            if (name.isEmpty() && phone.isEmpty() && company.isEmpty()) return@forEachIndexed

            val displayName = name.ifEmpty { company.ifEmpty { phone } }
            val stableKey = NotyrPhoneLinks.normalizeDigits(phone).ifEmpty {
                normalizeHeader(displayName).replace(" ", "_")
            }
            val leadId = "sheet_${normalizeHeader(sourceTab).replace(" ", "_")}_${stableKey}_$sheetRow"

            result.add(
                NotyrCrmLead(
                    id = leadId,
                    name = displayName,
                    company = company,
                    phone = phone,
                    email = cols.getOrNull(emailIdx).orEmpty().trim(),
                    status = cols.getOrNull(statusIdx).orEmpty().trim().ifEmpty { "Novo" },
                    nextStep = cols.getOrNull(nextStepIdx).orEmpty().trim(),
                    notes = cols.getOrNull(notesIdx).orEmpty().trim(),
                    sourceTab = sourceTab,
                    sheetRowNumber = sheetRow,
                    updatedAt = nowEpochMillis
                )
            )
        }
        return result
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

object NotyrCrmStore {
    private const val PREFS_NAME = "notyr_crm_store"
    private const val KEY_STATE_JSON = "crm_state_json"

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

    suspend fun syncFromGoogleSheetsCsv(
        spreadsheetUrl: String,
        gidOverride: String = "",
        tabLabelOverride: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = spreadsheetUrl.trim()
            val cleanGid = gidOverride.trim().ifEmpty { NotyrSheetsCsvParser.extractGid(cleanUrl).orEmpty() }
            val exportUrl = NotyrSheetsCsvParser.buildCsvExportUrl(cleanUrl, cleanGid)
                ?: throw IllegalArgumentException("Informe um link válido do Google Sheets.")

            val connection = (URL(exportUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "text/csv,text/plain,*/*")
            }

            try {
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()

                if (code !in 200..299) {
                    throw IllegalStateException("Não foi possível ler a planilha (HTTP $code). Verifique se o link está compartilhado para leitura.")
                }
                if (body.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true) ||
                    body.trimStart().startsWith("<html", ignoreCase = true)
                ) {
                    throw IllegalStateException("A planilha está privada. No Google Sheets, libere 'Qualquer pessoa com o link (Leitor)' para sincronizar no Android.")
                }

                val now = System.currentTimeMillis()
                val current = _state.value
                val savedLabel = current.savedTabs.firstOrNull { it.gid == cleanGid }?.label
                val tabLabel = tabLabelOverride?.trim()?.takeIf { it.isNotEmpty() }
                    ?: savedLabel
                    ?: if (cleanGid.isNotEmpty()) "Aba $cleanGid" else "Google Sheets"
                val imported = NotyrSheetsCsvParser.mapCsvToLeads(
                    csvText = body,
                    sourceTab = tabLabel,
                    nowEpochMillis = now
                )
                if (imported.isEmpty()) {
                    throw IllegalStateException("Nenhum lead encontrado. Confira se a primeira linha tem cabeçalhos (Nome, WhatsApp, Status...).")
                }

                val manualLeads = current.leads.filter { it.sheetRowNumber == null }
                val merged = imported + manualLeads
                persist(
                    current.copy(
                        leads = merged,
                        spreadsheetUrl = cleanUrl,
                        spreadsheetGid = cleanGid,
                        lastSyncedAt = now
                    )
                )
                imported.size
            } finally {
                connection.disconnect()
            }
        }
    }
}
