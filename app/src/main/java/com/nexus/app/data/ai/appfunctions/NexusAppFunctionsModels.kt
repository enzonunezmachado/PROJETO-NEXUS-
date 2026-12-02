package com.nexus.app.data.ai.appfunctions

import android.net.Uri
import com.nexus.app.data.ai.NexusAiTabMode

/**
 * Requisição de abertura direta da central ✦ IA via atalho do Android, deep link (nexus://ai)
 * ou comando de voz do Assistente / Google Gemini.
 */
data class NexusAiLaunchRequest(
    val mode: NexusAiTabMode = NexusAiTabMode.SMART_INPUT,
    val initialPrompt: String = "",
    val autoStartVoice: Boolean = false
)

/**
 * Resultado padronizado das capacidades Hands-Free (AppFunctions / Assistente) do NEXUS.
 */
data class AppFunctionExecutionResult(
    val success: Boolean,
    val recordId: String? = null,
    val summary: String,
    val payloadJson: String? = null
)

object NexusAiDeepLink {
    const val SCHEME = "nexus"
    const val HOST = "ai"

    fun parse(uri: Uri?): NexusAiLaunchRequest? {
        if (uri == null || uri.scheme != SCHEME || uri.host != HOST) return null
        val pathSegment = uri.pathSegments.firstOrNull()?.lowercase().orEmpty()
        val modeParam = uri.getQueryParameter("mode")?.lowercase().orEmpty()
        val mode = when {
            modeParam == "query" || modeParam == "consultar" || pathSegment == "query" -> NexusAiTabMode.PRIVATE_QUERY
            else -> NexusAiTabMode.SMART_INPUT
        }
        val voiceParam = uri.getQueryParameter("voice")?.lowercase()
        val autoVoice = voiceParam == "true" || voiceParam == "1" || pathSegment == "voice"
        val prompt = uri.getQueryParameter("prompt")
            ?: uri.getQueryParameter("q")
            ?: uri.getQueryParameter("text")
            ?: ""
        return NexusAiLaunchRequest(
            mode = mode,
            initialPrompt = prompt.trim(),
            autoStartVoice = autoVoice
        )
    }
}
