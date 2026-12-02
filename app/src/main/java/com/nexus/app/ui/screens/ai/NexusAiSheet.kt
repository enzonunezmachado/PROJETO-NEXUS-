package com.nexus.app.ui.screens.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.data.ai.AiAnalysisOutcome
import com.nexus.app.data.ai.AiConnectionTestResult
import com.nexus.app.data.ai.AiException
import com.nexus.app.data.ai.AiQueryAnswer
import com.nexus.app.data.ai.AiQueryOutcome
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.NexusAiTabMode
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusAiSheet(
    aiService: NexusAiService,
    categories: List<CategoryEntity> = emptyList(),
    creditCards: List<CreditCardEntity> = emptyList(),
    onDismiss: () -> Unit,
    onCreateTaskManual: () -> Unit,
    onCreateAppointmentManual: () -> Unit,
    onCreateEventManual: () -> Unit,
    onConfirmPlan: (SmartInputPlan) -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var activeMode by remember { mutableStateOf(NexusAiTabMode.SMART_INPUT) }

    var hasSavedKey by remember { mutableStateOf(aiService.hasApiKey()) }
    var maskedKey by remember { mutableStateOf(aiService.maskedApiKey()) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKeyPanel by remember { mutableStateOf(false) }

    var modelPrefs by remember { mutableStateOf(aiService.getModelPreferences()) }
    var discretionConfig by remember { mutableStateOf(aiService.getDiscretionConfig()) }

    var isTestingConnection by remember { mutableStateOf(false) }
    var isRefreshingModels by remember { mutableStateOf(false) }
    var connectionTestResult by remember { mutableStateOf<AiConnectionTestResult?>(null) }

    var promptText by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var previewPlan by remember { mutableStateOf<SmartInputPlan?>(null) }
    var queryAnswer by remember { mutableStateOf<AiQueryAnswer?>(null) }
    var apiError by remember { mutableStateOf<AiException?>(null) }
    var canFallbackOnError by remember { mutableStateOf(false) }

    val monochromeFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    val safePromptContext = remember(categories, creditCards) {
        NexusAiService.buildSafePromptContext(categories = categories, cards = creditCards)
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                promptText = spoken
                previewPlan = null
                queryAnswer = null
                apiError = null
            }
        }
    }

    fun launchVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (activeMode == NexusAiTabMode.SMART_INPUT) {
                    "Fale sua tarefa, compromisso, evento ou gasto..."
                } else {
                    "Faça sua pergunta privada ao NEXUS..."
                }
            )
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onNotify("Reconhecimento de voz não disponível neste aparelho.")
        }
    }

    fun runSmartInputAnalysis(forceOffline: Boolean) {
        if (isBusy) return
        isBusy = true
        apiError = null
        queryAnswer = null
        scope.launch {
            val outcome = aiService.analyzeSmartInput(
                prompt = promptText,
                forceOffline = forceOffline,
                contextOverride = safePromptContext,
                fetchCoverSuggestions = true
            )
            modelPrefs = aiService.getModelPreferences()
            when (outcome) {
                is AiAnalysisOutcome.Success -> {
                    previewPlan = outcome.plan
                    apiError = null
                    canFallbackOnError = false
                }
                is AiAnalysisOutcome.Failure -> {
                    previewPlan = null
                    apiError = outcome.error
                    canFallbackOnError = outcome.canUseOfflineFallback
                }
            }
            isBusy = false
        }
    }

    fun runPrivateQuery() {
        if (isBusy) return
        isBusy = true
        apiError = null
        previewPlan = null
        scope.launch {
            val outcome = aiService.answerPrivateQuery(promptText)
            modelPrefs = aiService.getModelPreferences()
            when (outcome) {
                is AiQueryOutcome.Success -> {
                    queryAnswer = outcome.answer
                    apiError = null
                }
                is AiQueryOutcome.Failure -> {
                    queryAnswer = null
                    apiError = outcome.error
                    canFallbackOnError = false
                }
            }
            isBusy = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        containerColor = if (palette.isDark) Color(0xFF0E0E10) else palette.surface,
        contentColor = palette.textPrimary
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Cabeçalho + status dinâmico do modelo + API Key
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NexusGlassPill(
                        selected = true,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        NexusGeminiSparkleIcon(size = 18.dp, tint = palette.background)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NEXUS IA",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (hasSavedKey) {
                                val modeTag = if (modelPrefs.autoSelectFlash) "auto" else "manual"
                                "${modelPrefs.selectedModelId} ($modeTag)"
                            } else {
                                "Modo offline · Configure sua chave Gemini"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    NexusGlassPill(
                        selected = showApiKeyPanel || hasSavedKey,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        onClick = { showApiKeyPanel = !showApiKeyPanel }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = "Configurar chave e modelo Gemini",
                            tint = if (showApiKeyPanel || hasSavedKey) palette.background else palette.textPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (hasSavedKey) "Chave & Modelo" else "API Key",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (showApiKeyPanel || hasSavedKey) palette.background else palette.textPrimary
                        )
                    }
                }

                // Alternador de Modo: Criar (Entrada) | Consultar (Privado)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexusAiTabMode.entries.forEach { mode ->
                        val isSelected = activeMode == mode
                        NexusGlassPill(
                            selected = isSelected,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            onClick = {
                                if (activeMode != mode) {
                                    activeMode = mode
                                    apiError = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (mode == NexusAiTabMode.SMART_INPUT) "Criar (Entrada)" else "Consultar (Privado)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) palette.background else palette.textPrimary
                            )
                        }
                    }
                }

                if (showApiKeyPanel) {
                    AiApiKeyConfigCard(
                        hasSavedKey = hasSavedKey,
                        maskedKey = maskedKey,
                        apiKeyDraft = apiKeyDraft,
                        modelPrefs = modelPrefs,
                        isTestingConnection = isTestingConnection,
                        isRefreshingModels = isRefreshingModels,
                        connectionTestResult = connectionTestResult,
                        onDraftChange = {
                            apiKeyDraft = it
                            connectionTestResult = null
                        },
                        onSaveKey = {
                            val clean = apiKeyDraft.trim()
                            if (clean.isEmpty()) {
                                onNotify("Cole sua chave do Google AI Studio antes de salvar.")
                                return@AiApiKeyConfigCard
                            }
                            aiService.saveApiKey(clean)
                                .onSuccess {
                                    hasSavedKey = aiService.hasApiKey()
                                    maskedKey = aiService.maskedApiKey()
                                    apiKeyDraft = ""
                                    connectionTestResult = null
                                    apiError = null
                                    onNotify("Chave Gemini salva com criptografia no aparelho.")
                                }
                                .onFailure { err ->
                                    onNotify(err.message ?: "Chave inválida.")
                                }
                        },
                        onClearKey = {
                            aiService.clearApiKey()
                            hasSavedKey = false
                            maskedKey = null
                            apiKeyDraft = ""
                            connectionTestResult = null
                            onNotify("Chave Gemini removida. Modo offline ativo.")
                        },
                        onTestConnection = {
                            if (isTestingConnection) return@AiApiKeyConfigCard
                            isTestingConnection = true
                            connectionTestResult = null
                            scope.launch {
                                val res = aiService.testConnection(
                                    apiKeyOverride = apiKeyDraft.trim().takeIf { it.isNotEmpty() }
                                )
                                connectionTestResult = res
                                modelPrefs = aiService.getModelPreferences()
                                isTestingConnection = false
                            }
                        },
                        onToggleAutoModel = { auto ->
                            modelPrefs = aiService.setAutoModelSelection(auto)
                        },
                        onSelectModel = { modelId ->
                            modelPrefs = aiService.setSelectedModel(modelId, autoSelect = false)
                            onNotify("Modelo ativo definido para $modelId.")
                        },
                        onRefreshModels = {
                            if (isRefreshingModels) return@AiApiKeyConfigCard
                            isRefreshingModels = true
                            scope.launch {
                                aiService.refreshAvailableModels(
                                    apiKeyOverride = apiKeyDraft.trim().takeIf { it.isNotEmpty() }
                                ).onSuccess { updated ->
                                    modelPrefs = updated
                                    onNotify("${updated.cachedModels.size} modelo(s) Gemini encontrado(s).")
                                }.onFailure { err ->
                                    onNotify(err.message ?: "Não foi possível listar modelos.")
                                }
                                isRefreshingModels = false
                            }
                        }
                    )
                }

                // Escudo de Discrição visível no Modo Consulta Privada
                if (activeMode == NexusAiTabMode.PRIVATE_QUERY) {
                    AiDiscretionShieldCard(
                        config = discretionConfig,
                        categories = categories,
                        onUpdateConfig = { updated ->
                            discretionConfig = aiService.updateDiscretionConfig(updated)
                        }
                    )
                }

                // Chips de exemplo conforme o modo ativo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeMode == NexusAiTabMode.SMART_INPUT) {
                        AiExampleChip("Tarefa + Subtarefas") {
                            promptText = "Amanhã 18h finalizar relatório mensal (revisar planilhas, validar gráficos, enviar por e-mail) prioridade alta"
                            previewPlan = null
                            apiError = null
                        }
                        AiExampleChip("Evento + Local") {
                            promptText = "Sexta 20h jantar de aniversário no Outback Shopping Morumbi, levar presente"
                            previewPlan = null
                            apiError = null
                        }
                        AiExampleChip("Gasto + Cartão") {
                            promptText = "Gastei R$ 84,50 no mercado hoje no cartão de crédito, categoria Alimentação"
                            previewPlan = null
                            apiError = null
                        }
                        AiExampleChip("Rotina Semanal") {
                            promptText = "Toda quinta 07h corrida no parque (aquecimento 10min, 5km leve, alongamento)"
                            previewPlan = null
                            apiError = null
                        }
                    } else {
                        AiExampleChip("Gastos da semana") {
                            promptText = "Quanto gastei essa semana e em quais categorias?"
                            queryAnswer = null
                            apiError = null
                        }
                        AiExampleChip("Livres sexta") {
                            promptText = "O que tenho livre na próxima sexta?"
                            queryAnswer = null
                            apiError = null
                        }
                        AiExampleChip("Tarefas amanhã") {
                            promptText = "Quais tarefas vencem amanhã ou estão atrasadas?"
                            queryAnswer = null
                            apiError = null
                        }
                        AiExampleChip("Agenda de hoje") {
                            promptText = "O que tenho na minha agenda hoje?"
                            queryAnswer = null
                            apiError = null
                        }
                    }
                }

                // Campo de entrada com botão de Voz (RecognizerIntent pt-BR)
                OutlinedTextField(
                    value = promptText,
                    onValueChange = {
                        promptText = it
                        if (previewPlan != null) previewPlan = null
                        if (queryAnswer != null) queryAnswer = null
                        if (apiError != null) apiError = null
                    },
                    minLines = 3,
                    maxLines = 5,
                    placeholder = {
                        Text(
                            if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                "Digite ou toque no microfone: ex. Amanhã 14h dentista, ou gastei R$ 45,90 no mercado"
                            } else {
                                "Pergunte em voz alta ou digite: ex. Quanto gastei essa semana? O que tenho livre sexta?"
                            }
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = ::launchVoiceInput) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = "Entrada por voz",
                                tint = palette.accentNeon
                            )
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Ação principal conforme modo ativo
                Button(
                    onClick = {
                        if (activeMode == NexusAiTabMode.SMART_INPUT) {
                            runSmartInputAnalysis(forceOffline = false)
                        } else {
                            runPrivateQuery()
                        }
                    },
                    enabled = promptText.isNotBlank() && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentNeon,
                        contentColor = palette.onAccentNeon
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.onAccentNeon
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (activeMode == NexusAiTabMode.SMART_INPUT) "Estruturando..." else "Consultando recorte...",
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (activeMode == NexusAiTabMode.SMART_INPUT) {
                        NexusGeminiSparkleIcon(size = 16.dp, tint = palette.onAccentNeon)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasSavedKey) "Estruturar com IA" else "Estruturar no modo offline",
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = palette.onAccentNeon,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Consultar dados privados", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Erro explícito da API em pt-BR
                apiError?.let { error ->
                    AiApiErrorBanner(
                        error = error,
                        canUseOfflineFallback = activeMode == NexusAiTabMode.SMART_INPUT && canFallbackOnError,
                        onOpenApiKeyConfig = { showApiKeyPanel = true },
                        onRetryCloud = {
                            if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                runSmartInputAnalysis(forceOffline = false)
                            } else {
                                runPrivateQuery()
                            }
                        },
                        onUseOfflineExplicitly = if (activeMode == NexusAiTabMode.SMART_INPUT) {
                            { runSmartInputAnalysis(forceOffline = true) }
                        } else {
                            null
                        }
                    )
                }

                // Resultado do Modo Consulta Privada
                if (activeMode == NexusAiTabMode.PRIVATE_QUERY) {
                    queryAnswer?.let { answer ->
                        AiPrivateQueryAnswerCard(answer = answer)
                    }
                }

                // Prévia editável do Modo Entrada Inteligente
                if (activeMode == NexusAiTabMode.SMART_INPUT) {
                    previewPlan?.let { plan ->
                        AiPlanPreviewContainer(
                            plan = plan,
                            monochromeFilter = monochromeFilter,
                            onUpdatePlan = { previewPlan = it },
                            onConfirm = {
                                onConfirmPlan(plan)
                                onDismiss()
                            }
                        )
                    }
                }

                // Atalhos manuais discretos
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = { onDismiss(); onCreateTaskManual() }) {
                        Text("+ Tarefa manual", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    TextButton(onClick = { onDismiss(); onCreateAppointmentManual() }) {
                        Text("+ Compromisso", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    TextButton(onClick = { onDismiss(); onCreateEventManual() }) {
                        Text("+ Evento", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}
