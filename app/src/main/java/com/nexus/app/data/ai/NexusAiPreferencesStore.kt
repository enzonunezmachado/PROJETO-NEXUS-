package com.nexus.app.data.ai

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.Normalizer

interface AiPreferencesStore {
    fun loadModelPreferences(): AiModelPreferences
    fun saveModelPreferences(prefs: AiModelPreferences)
    fun loadDiscretionConfig(): AiDiscretionConfig
    fun saveDiscretionConfig(config: AiDiscretionConfig)
}

class InMemoryAiPreferencesStore(
    private var modelPrefs: AiModelPreferences = AiModelPreferences(),
    private var discretionConfig: AiDiscretionConfig = AiDiscretionConfig()
) : AiPreferencesStore {
    override fun loadModelPreferences(): AiModelPreferences = modelPrefs
    override fun saveModelPreferences(prefs: AiModelPreferences) {
        modelPrefs = prefs
    }
    override fun loadDiscretionConfig(): AiDiscretionConfig = discretionConfig
    override fun saveDiscretionConfig(config: AiDiscretionConfig) {
        discretionConfig = config
    }
}

class SharedPrefsAiPreferencesStore(context: Context) : AiPreferencesStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun loadModelPreferences(): AiModelPreferences {
        val autoSelect = prefs.getBoolean(KEY_AUTO_MODEL, true)
        val selectedModel = prefs.getString(KEY_SELECTED_MODEL, NexusGeminiClient.DEFAULT_MODEL)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: NexusGeminiClient.DEFAULT_MODEL
        val rawCached = prefs.getString(KEY_CACHED_MODELS_JSON, null)
        val cached = rawCached?.let {
            runCatching { json.decodeFromString<List<AiAvailableModel>>(it) }.getOrNull()
        }.orEmpty()
        return AiModelPreferences(
            autoSelectFlash = autoSelect,
            selectedModelId = selectedModel,
            cachedModels = cached
        )
    }

    override fun saveModelPreferences(prefs: AiModelPreferences) {
        val cleanModel = prefs.selectedModelId.trim().removePrefix("models/")
            .ifEmpty { NexusGeminiClient.DEFAULT_MODEL }
        val encodedModels = runCatching { json.encodeToString(prefs.cachedModels) }.getOrDefault("[]")
        this.prefs.edit()
            .putBoolean(KEY_AUTO_MODEL, prefs.autoSelectFlash)
            .putString(KEY_SELECTED_MODEL, cleanModel)
            .putString(KEY_CACHED_MODELS_JSON, encodedModels)
            .apply()
    }

    override fun loadDiscretionConfig(): AiDiscretionConfig {
        val discreetMode = prefs.getBoolean(KEY_DISCREET_MODE, false)
        val rawKeywords = prefs.getString(KEY_SENSITIVE_KEYWORDS, null)
        val keywords = if (rawKeywords == null) {
            AiDiscretionConfig.DEFAULT_SENSITIVE_KEYWORDS
        } else {
            rawKeywords.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
        }
        val rawCategories = prefs.getString(KEY_SENSITIVE_CATEGORIES, "").orEmpty()
        val categories = rawCategories.split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

        return AiDiscretionConfig(
            discreetModeEnabled = discreetMode,
            sensitiveKeywords = keywords,
            sensitiveCategoryNames = categories
        )
    }

    override fun saveDiscretionConfig(config: AiDiscretionConfig) {
        val cleanKeywords = config.sensitiveKeywords
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .joinToString(",")
        val cleanCategories = config.sensitiveCategoryNames
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .joinToString("|")
        prefs.edit()
            .putBoolean(KEY_DISCREET_MODE, config.discreetModeEnabled)
            .putString(KEY_SENSITIVE_KEYWORDS, cleanKeywords)
            .putString(KEY_SENSITIVE_CATEGORIES, cleanCategories)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "nexus_ai_config_prefs"
        private const val KEY_AUTO_MODEL = "auto_select_flash"
        private const val KEY_SELECTED_MODEL = "selected_model_id"
        private const val KEY_CACHED_MODELS_JSON = "cached_models_json"
        private const val KEY_DISCREET_MODE = "discreet_mode_enabled"
        private const val KEY_SENSITIVE_KEYWORDS = "sensitive_keywords_csv"
        private const val KEY_SENSITIVE_CATEGORIES = "sensitive_categories_pipe"
    }
}

/**
 * Escudo de Discrição: mascara títulos, descrições e detalhes sensíveis localmente
 * ANTES de qualquer envio ao modelo Gemini.
 */
object AiPrivacyMasker {
    fun shouldMask(
        primaryText: String,
        secondaryText: String = "",
        categoryName: String? = null,
        config: AiDiscretionConfig
    ): Boolean {
        if (config.discreetModeEnabled) return true

        val normCat = normalize(categoryName.orEmpty())
        if (normCat.isNotEmpty() && config.sensitiveCategoryNames.any { normalize(it) == normCat }) {
            return true
        }

        val haystack = normalize("$primaryText $secondaryText")
        if (haystack.isEmpty()) return false
        return config.sensitiveKeywords.any { kw ->
            val cleanKw = normalize(kw)
            cleanKw.isNotEmpty() && haystack.contains(cleanKw)
        }
    }

    fun maskTitle(
        originalTitle: String,
        secondaryText: String = "",
        categoryName: String? = null,
        fallbackLabel: String,
        config: AiDiscretionConfig
    ): Pair<String, Boolean> {
        return if (shouldMask(originalTitle, secondaryText, categoryName, config)) {
            fallbackLabel to true
        } else {
            originalTitle to false
        }
    }

    private fun normalize(raw: String): String {
        val nfd = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
    }
}
