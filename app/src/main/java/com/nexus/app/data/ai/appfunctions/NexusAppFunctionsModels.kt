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
    val autoStartVoice: Boolean = false,
    val sharedImageUri: String? = null
)

/**
 * Resultado padronizado das capacidades Hands-Free (AppFunctions / Assistente) do NOTYR.
 */
data class AppFunctionExecutionResult(
    val success: Boolean,
    val recordId: String? = null,
    val summary: String,
    val payloadJson: String? = null
)

object NexusAiDeepLink {
    const val SCHEME = "nexus"
    const val ALT_SCHEME = "notyr"
    const val HOST = "ai"

    fun parse(uri: Uri?): NexusAiLaunchRequest? {
        if (uri == null || (uri.scheme != SCHEME && uri.scheme != ALT_SCHEME) || uri.host != HOST) return null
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

/**
 * Parser puro para compartilhamento nativo do Android (ACTION_SEND: texto, links e prints/imagens)
 * e detecção de links fechados de redes sociais que exigem fallback guiado por print.
 */
object NexusShareTargetParser {
    private const val ACTION_SEND = "android.intent.action.SEND"
    private val closedSocialHostsRegex = Regex(
        pattern = """https?://(?:www\.|m\.|vm\.|vt\.)?(instagram\.com|instagr\.am|tiktok\.com|facebook\.com|fb\.watch|threads\.net|linkedin\.com)(?:/|\b)""",
        option = RegexOption.IGNORE_CASE
    )

    fun parse(
        action: String?,
        mimeType: String?,
        sharedText: String?,
        sharedSubject: String? = null,
        sharedImageUri: String? = null
    ): NexusAiLaunchRequest? {
        if (action != ACTION_SEND) return null
        val cleanImage = sharedImageUri?.trim()?.takeIf { it.isNotEmpty() }
        val cleanText = sharedText?.trim().orEmpty()
        val cleanSubject = sharedSubject?.trim().orEmpty()
        val combinedText = when {
            cleanSubject.isNotEmpty() && cleanText.isNotEmpty() && !cleanText.contains(cleanSubject, ignoreCase = true) ->
                "$cleanSubject — $cleanText"
            cleanText.isNotEmpty() -> cleanText
            cleanSubject.isNotEmpty() -> cleanSubject
            else -> ""
        }

        val isImageMime = mimeType?.startsWith("image/", ignoreCase = true) == true
        val isTextMime = mimeType?.startsWith("text/", ignoreCase = true) == true
        if (cleanImage == null && combinedText.isEmpty()) return null
        if (!isImageMime && !isTextMime && cleanImage == null) return null

        return NexusAiLaunchRequest(
            mode = NexusAiTabMode.SMART_INPUT,
            initialPrompt = combinedText.take(2000),
            autoStartVoice = false,
            sharedImageUri = cleanImage
        )
    }

    fun isClosedSocialLink(text: String): Boolean =
        text.isNotBlank() && closedSocialHostsRegex.containsMatchIn(text)
}
