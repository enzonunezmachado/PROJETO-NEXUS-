package com.nexus.app.data.events

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToLong

@Serializable
data class NotyrEventBudgetDraft(
    val plannedBudgetCents: Long = 0L,
    val notes: String = ""
)

data class NotyrEventBudgetSummary(
    val plannedBudgetCents: Long,
    val estimatedSpentCents: Long,
    val paidSpentCents: Long,
    val pendingSpentCents: Long,
    val remainingCents: Long,
    val usageFraction: Float,
    val isOverBudget: Boolean,
    val isNearLimit: Boolean
)

/**
 * Converte entradas monetárias em formato brasileiro ou decimal ("1.500,50", "R$ 300", "89.90")
 * para centavos inteiros. Retorna null se inválido ou negativo.
 */
fun parseBrlInputToCents(raw: String): Long? {
    val cleaned = raw
        .replace("R$", "", ignoreCase = true)
        .replace("\\s+".toRegex(), "")
        .trim()
    if (cleaned.isEmpty()) return null

    val normalized = when {
        cleaned.contains(',') && cleaned.contains('.') -> {
            // Ex.: 1.250,50 -> 1250.50
            cleaned.replace(".", "").replace(',', '.')
        }
        cleaned.contains(',') -> {
            cleaned.replace(',', '.')
        }
        else -> cleaned
    }
    val value = normalized.toDoubleOrNull() ?: return null
    if (value < 0.0 || !value.isFinite()) return null
    return (value * 100.0).roundToLong()
}

/**
 * Avalia consumo e folga financeira de um evento frente ao teto/orçamento previsto.
 */
fun evaluateEventBudget(
    plannedBudgetCents: Long,
    estimatedSpentCents: Long,
    paidSpentCents: Long
): NotyrEventBudgetSummary {
    val safePlanned = plannedBudgetCents.coerceAtLeast(0L)
    val safeEstimated = estimatedSpentCents.coerceAtLeast(0L)
    val safePaid = paidSpentCents.coerceAtLeast(0L)
    val pending = (safeEstimated - safePaid).coerceAtLeast(0L)
    val remaining = if (safePlanned > 0L) safePlanned - safeEstimated else 0L
    val rawRatio = if (safePlanned > 0L) safeEstimated.toFloat() / safePlanned.toFloat() else 0f

    return NotyrEventBudgetSummary(
        plannedBudgetCents = safePlanned,
        estimatedSpentCents = safeEstimated,
        paidSpentCents = safePaid,
        pendingSpentCents = pending,
        remainingCents = remaining,
        usageFraction = rawRatio.coerceIn(0f, 1f),
        isOverBudget = safePlanned > 0L && safeEstimated > safePlanned,
        isNearLimit = safePlanned > 0L && rawRatio >= 0.85f && safeEstimated <= safePlanned
    )
}

object NotyrEventBudgetStore {
    private const val PREFS_NAME = "notyr_event_budgets"
    private const val KEY_MAP_JSON = "event_budgets_json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var prefs: SharedPreferences? = null
    private val _budgets = MutableStateFlow<Map<String, NotyrEventBudgetDraft>>(emptyMap())
    val budgets: StateFlow<Map<String, NotyrEventBudgetDraft>> = _budgets.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val raw = sp.getString(KEY_MAP_JSON, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching {
                json.decodeFromString<Map<String, NotyrEventBudgetDraft>>(raw)
            }.getOrNull()
            if (decoded != null) {
                _budgets.value = decoded
            }
        }
    }

    private fun persist(next: Map<String, NotyrEventBudgetDraft>) {
        _budgets.value = next
        val encoded = runCatching { json.encodeToString(next) }.getOrNull() ?: return
        prefs?.edit()?.putString(KEY_MAP_JSON, encoded)?.apply()
    }

    fun setBudget(eventId: String, plannedBudgetCents: Long, notes: String = "") {
        val cleanNotes = notes.trim()
        val safeCents = plannedBudgetCents.coerceAtLeast(0L)
        if (safeCents == 0L && cleanNotes.isEmpty()) {
            clearBudget(eventId)
            return
        }
        val next = _budgets.value.toMutableMap()
        next[eventId] = NotyrEventBudgetDraft(
            plannedBudgetCents = safeCents,
            notes = cleanNotes
        )
        persist(next)
    }

    fun clearBudget(eventId: String) {
        if (!_budgets.value.containsKey(eventId)) return
        val next = _budgets.value.toMutableMap()
        next.remove(eventId)
        persist(next)
    }

    fun replaceAllFromBackup(incoming: Map<String, NotyrEventBudgetDraft>) {
        persist(incoming)
    }

    fun mergeAllFromBackup(incoming: Map<String, NotyrEventBudgetDraft>) {
        if (incoming.isEmpty()) return
        val next = _budgets.value.toMutableMap()
        incoming.forEach { (eventId, draft) ->
            if (!next.containsKey(eventId)) {
                next[eventId] = draft
            }
        }
        persist(next)
    }
}
