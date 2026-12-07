package com.nexus.app.widgets

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AiDynamicWidgetPayload(
    val headline: String = "",
    val featuredEventId: String? = null,
    val taskIds: List<String> = emptyList(),
    val highlightChips: List<String> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
    val sourceLabel: String = "Local"
)

object AiDynamicWidgetStore {
    private const val PREFS_NAME = "nexus_ai_dynamic_widget_cache"
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context, appWidgetId: Int): AiDynamicWidgetPayload? {
        val raw = prefs(context).getString(key(appWidgetId), null) ?: return null
        return runCatching { json.decodeFromString<AiDynamicWidgetPayload>(raw) }.getOrNull()
    }

    fun save(context: Context, appWidgetId: Int, payload: AiDynamicWidgetPayload) {
        val encoded = runCatching { json.encodeToString(payload) }.getOrNull() ?: return
        prefs(context).edit().putString(key(appWidgetId), encoded).apply()
    }

    fun delete(context: Context, appWidgetIds: IntArray) {
        val editor = prefs(context).edit()
        appWidgetIds.forEach { id -> editor.remove(key(id)) }
        editor.apply()
    }

    private fun key(appWidgetId: Int): String = "ai_dyn_$appWidgetId"
}
