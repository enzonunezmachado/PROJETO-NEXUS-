package com.nexus.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

import kotlin.math.abs

enum class AmbientGlowIntensity(val label: String, val alphaMultiplier: Float) {
    SUBTLE("Sutil", 0.65f),
    BALANCED("Médio", 1.0f),
    VIVID("Forte", 1.40f),
    INTENSE("Intenso", 1.85f);

    companion object {
        fun closestTo(scale: Float): AmbientGlowIntensity =
            entries.minByOrNull { abs(it.alphaMultiplier - scale) } ?: BALANCED
    }
}

enum class DashboardToneMode(val label: String) {
    MONOCHROME("Monocromático"),
    SUBTLE_ACCENTS("Toques sutis")
}

enum class NexusThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro")
}

enum class MarketTickerSpeed(val label: String, val velocityDpPerSec: Float) {
    SLOW("Lenta", 24f),
    NORMAL("Normal", 36f),
    FAST("Rápida", 52f)
}

data class CoverFraming(
    val focusY: Float = 0f,
    val scale: Float = 1f,
    val glowBoost: Float = 1f
)

data class NexusVisualPrefsState(
    val ambientGlowEnabled: Boolean = true,
    val ambientGlowIntensity: AmbientGlowIntensity = AmbientGlowIntensity.BALANCED,
    val ambientGlowScale: Float = AmbientGlowIntensity.BALANCED.alphaMultiplier,
    val ambientGlowMonochromeForMonoCovers: Boolean = false,
    val dashboardToneMode: DashboardToneMode = DashboardToneMode.MONOCHROME,
    val coverFramings: Map<String, CoverFraming> = emptyMap(),
    val marketTickerEnabled: Boolean = true,
    val marketTickerMarqueeEnabled: Boolean = true,
    val marketTickerSpeed: MarketTickerSpeed = MarketTickerSpeed.NORMAL,
    val marketTickerUseFavorites: Boolean = true,
    val isGlassEffectEnabled: Boolean = false,
    val themeMode: NexusThemeMode = NexusThemeMode.SYSTEM
)

object NexusVisualPreferencesStore {
    private const val PREFS_NAME = "nexus_visual_prefs"
    private const val KEY_GLOW_ENABLED = "ambient_glow_enabled"
    private const val KEY_GLOW_INTENSITY = "ambient_glow_intensity"
    private const val KEY_GLOW_SCALE = "ambient_glow_scale"
    private const val KEY_GLOW_MONO_COVERS = "ambient_glow_mono_for_mono_covers"
    private const val KEY_DASHBOARD_TONE = "dashboard_tone_mode"
    private const val KEY_COVER_FRAMINGS = "cover_framings_json"
    private const val KEY_MARKET_TICKER_ENABLED = "market_ticker_enabled"
    private const val KEY_MARKET_TICKER_MARQUEE = "market_ticker_marquee_enabled"
    private const val KEY_MARKET_TICKER_SPEED = "market_ticker_speed"
    private const val KEY_MARKET_TICKER_USE_FAVORITES = "market_ticker_use_favorites"
    private const val KEY_GLASS_EFFECT_ENABLED = "is_glass_effect_enabled"
    private const val KEY_THEME_MODE = "theme_mode"

    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(NexusVisualPrefsState())
    val state: StateFlow<NexusVisualPrefsState> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp

        val glowEnabled = sp.getBoolean(KEY_GLOW_ENABLED, true)
        val glowIntensity = runCatching {
            AmbientGlowIntensity.valueOf(
                sp.getString(KEY_GLOW_INTENSITY, AmbientGlowIntensity.BALANCED.name)
                    ?: AmbientGlowIntensity.BALANCED.name
            )
        }.getOrDefault(AmbientGlowIntensity.BALANCED)
        val glowScale = if (sp.contains(KEY_GLOW_SCALE)) {
            sp.getFloat(KEY_GLOW_SCALE, glowIntensity.alphaMultiplier).coerceIn(0.40f, 2.20f)
        } else {
            glowIntensity.alphaMultiplier
        }
        val monoCovers = sp.getBoolean(KEY_GLOW_MONO_COVERS, false)
        val toneMode = runCatching {
            DashboardToneMode.valueOf(
                sp.getString(KEY_DASHBOARD_TONE, DashboardToneMode.MONOCHROME.name)
                    ?: DashboardToneMode.MONOCHROME.name
            )
        }.getOrDefault(DashboardToneMode.MONOCHROME)
        val framings = decodeFramings(sp.getString(KEY_COVER_FRAMINGS, null))
        val tickerEnabled = sp.getBoolean(KEY_MARKET_TICKER_ENABLED, true)
        val tickerMarquee = sp.getBoolean(KEY_MARKET_TICKER_MARQUEE, true)
        val tickerSpeed = runCatching {
            MarketTickerSpeed.valueOf(
                sp.getString(KEY_MARKET_TICKER_SPEED, MarketTickerSpeed.NORMAL.name)
                    ?: MarketTickerSpeed.NORMAL.name
            )
        }.getOrDefault(MarketTickerSpeed.NORMAL)
        val tickerUseFavorites = sp.getBoolean(KEY_MARKET_TICKER_USE_FAVORITES, true)
        val glassEffectEnabled = sp.getBoolean(KEY_GLASS_EFFECT_ENABLED, false)
        val themeMode = runCatching {
            NexusThemeMode.valueOf(
                sp.getString(KEY_THEME_MODE, NexusThemeMode.SYSTEM.name)
                    ?: NexusThemeMode.SYSTEM.name
            )
        }.getOrDefault(NexusThemeMode.SYSTEM)

        _state.value = NexusVisualPrefsState(
            ambientGlowEnabled = glowEnabled,
            ambientGlowIntensity = glowIntensity,
            ambientGlowScale = glowScale,
            ambientGlowMonochromeForMonoCovers = monoCovers,
            dashboardToneMode = toneMode,
            coverFramings = framings,
            marketTickerEnabled = tickerEnabled,
            marketTickerMarqueeEnabled = tickerMarquee,
            marketTickerSpeed = tickerSpeed,
            marketTickerUseFavorites = tickerUseFavorites,
            isGlassEffectEnabled = glassEffectEnabled,
            themeMode = themeMode
        )
    }

    fun setAmbientGlowEnabled(enabled: Boolean) {
        _state.update { it.copy(ambientGlowEnabled = enabled) }
        prefs?.edit()?.putBoolean(KEY_GLOW_ENABLED, enabled)?.apply()
    }

    fun setGlassEffectEnabled(enabled: Boolean) {
        _state.update { it.copy(isGlassEffectEnabled = enabled) }
        prefs?.edit()?.putBoolean(KEY_GLASS_EFFECT_ENABLED, enabled)?.apply()
    }

    fun setThemeMode(mode: NexusThemeMode) {
        _state.update { it.copy(themeMode = mode) }
        prefs?.edit()?.putString(KEY_THEME_MODE, mode.name)?.apply()
    }

    fun setAmbientGlowIntensity(intensity: AmbientGlowIntensity) {
        _state.update {
            it.copy(
                ambientGlowIntensity = intensity,
                ambientGlowScale = intensity.alphaMultiplier
            )
        }
        prefs?.edit()
            ?.putString(KEY_GLOW_INTENSITY, intensity.name)
            ?.putFloat(KEY_GLOW_SCALE, intensity.alphaMultiplier)
            ?.apply()
    }

    fun setAmbientGlowScale(scale: Float) {
        val clamped = scale.coerceIn(0.40f, 2.20f)
        val nearest = AmbientGlowIntensity.closestTo(clamped)
        _state.update {
            it.copy(
                ambientGlowScale = clamped,
                ambientGlowIntensity = nearest
            )
        }
        prefs?.edit()
            ?.putFloat(KEY_GLOW_SCALE, clamped)
            ?.putString(KEY_GLOW_INTENSITY, nearest.name)
            ?.apply()
    }

    fun setAmbientGlowMonochromeForMonoCovers(monochrome: Boolean) {
        _state.update { it.copy(ambientGlowMonochromeForMonoCovers = monochrome) }
        prefs?.edit()?.putBoolean(KEY_GLOW_MONO_COVERS, monochrome)?.apply()
    }

    fun setDashboardToneMode(mode: DashboardToneMode) {
        _state.update { it.copy(dashboardToneMode = mode) }
        prefs?.edit()?.putString(KEY_DASHBOARD_TONE, mode.name)?.apply()
    }

    fun setMarketTickerEnabled(enabled: Boolean) {
        _state.update { it.copy(marketTickerEnabled = enabled) }
        prefs?.edit()?.putBoolean(KEY_MARKET_TICKER_ENABLED, enabled)?.apply()
    }

    fun setMarketTickerMarqueeEnabled(enabled: Boolean) {
        _state.update { it.copy(marketTickerMarqueeEnabled = enabled) }
        prefs?.edit()?.putBoolean(KEY_MARKET_TICKER_MARQUEE, enabled)?.apply()
    }

    fun setMarketTickerSpeed(speed: MarketTickerSpeed) {
        _state.update { it.copy(marketTickerSpeed = speed) }
        prefs?.edit()?.putString(KEY_MARKET_TICKER_SPEED, speed.name)?.apply()
    }

    fun setMarketTickerUseFavorites(useFavorites: Boolean) {
        _state.update { it.copy(marketTickerUseFavorites = useFavorites) }
        prefs?.edit()?.putBoolean(KEY_MARKET_TICKER_USE_FAVORITES, useFavorites)?.apply()
    }

    fun setCoverFraming(
        eventId: String,
        focusY: Float,
        scale: Float,
        glowBoost: Float = _state.value.coverFramings[eventId]?.glowBoost ?: 1f
    ) {
        val clamped = CoverFraming(
            focusY = focusY.coerceIn(-1f, 1f),
            scale = scale.coerceIn(1f, 1.6f),
            glowBoost = glowBoost.coerceIn(0f, 2.2f)
        )
        _state.update { current ->
            val updated = current.coverFramings.toMutableMap().apply {
                put(eventId, clamped)
            }
            prefs?.edit()?.putString(KEY_COVER_FRAMINGS, encodeFramings(updated))?.apply()
            current.copy(coverFramings = updated)
        }
    }

    fun resetCoverFraming(eventId: String) {
        _state.update { current ->
            if (!current.coverFramings.containsKey(eventId)) return@update current
            val updated = current.coverFramings.toMutableMap().apply {
                remove(eventId)
            }
            prefs?.edit()?.putString(KEY_COVER_FRAMINGS, encodeFramings(updated))?.apply()
            current.copy(coverFramings = updated)
        }
    }

    private fun encodeFramings(map: Map<String, CoverFraming>): String {
        val root = JSONObject()
        map.forEach { (id, framing) ->
            root.put(
                id,
                JSONObject().apply {
                    put("focusY", framing.focusY.toDouble())
                    put("scale", framing.scale.toDouble())
                    put("glowBoost", framing.glowBoost.toDouble())
                }
            )
        }
        return root.toString()
    }

    private fun decodeFramings(raw: String?): Map<String, CoverFraming> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, CoverFraming>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                result[id] = CoverFraming(
                    focusY = obj.optDouble("focusY", 0.0).toFloat().coerceIn(-1f, 1f),
                    scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(1f, 1.6f),
                    glowBoost = obj.optDouble("glowBoost", 1.0).toFloat().coerceIn(0f, 2.2f)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }
}

fun isReducedMotionEnabled(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
