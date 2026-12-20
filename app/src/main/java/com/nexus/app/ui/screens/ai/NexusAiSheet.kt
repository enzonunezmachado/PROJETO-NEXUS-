package com.nexus.app.ui.screens.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nexus.app.data.ai.AiAnalysisOutcome
import com.nexus.app.data.ai.AiConnectionTestResult
import com.nexus.app.data.ai.AiErrorKind
import com.nexus.app.data.ai.AiException
import com.nexus.app.data.ai.AiInlineImage
import com.nexus.app.data.ai.AiQueryAnswer
import com.nexus.app.data.ai.AiQueryOutcome
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.NexusAiTabMode
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.ai.appfunctions.NexusAiLaunchRequest
import com.nexus.app.data.ai.appfunctions.NexusShareTargetParser
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusAmbientHalftoneBackground
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.theme.LocalNexusPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun NexusAiSheet(
    aiService: NexusAiService,
    categories: List<CategoryEntity> = emptyList(),
    creditCards: List<CreditCardEntity> = emptyList(),
    existingTransactions: List<TransactionEntity> = emptyList(),
    launchRequest: NexusAiLaunchRequest? = null,
    onDismiss: () -> Unit,
    onCreateTaskManual: () -> Unit,
    onCreateAppointmentManual: () -> Unit,
    onCreateEventManual: () -> Unit,
    onConfirmPlan: (SmartInputPlan) -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onDismiss)

    var activeMode by remember(launchRequest) {
        mutableStateOf(launchRequest?.mode ?: NexusAiTabMode.SMART_INPUT)
    }

    var hasSavedKey by remember { mutableStateOf(aiService.hasApiKey()) }
    var maskedKey by remember { mutableStateOf(aiService.maskedApiKey()) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKeyPanel by remember { mutableStateOf(false) }

    var modelPrefs by remember { mutableStateOf(aiService.getModelPreferences()) }
    var discretionConfig by remember { mutableStateOf(aiService.getDiscretionConfig()) }
    var personalMemory by remember { mutableStateOf(aiService.getPersonalMemory()) }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var showInputGuideDialog by remember { mutableStateOf(false) }

    var isTestingConnection by remember { mutableStateOf(false) }
    var isRefreshingModels by remember { mutableStateOf(false) }
    var connectionTestResult by remember { mutableStateOf<AiConnectionTestResult?>(null) }

    var promptText by remember(launchRequest) {
        mutableStateOf(launchRequest?.initialPrompt.orEmpty())
    }
    var attachedImageUri by remember(launchRequest) {
        mutableStateOf(launchRequest?.sharedImageUri?.let { runCatching { Uri.parse(it) }.getOrNull() })
    }
    var isBusy by remember { mutableStateOf(false) }
    var previewPlan by remember { mutableStateOf<SmartInputPlan?>(null) }
    var queryAnswer by remember { mutableStateOf<AiQueryAnswer?>(null) }
    var apiError by remember { mutableStateOf<AiException?>(null) }
    var canFallbackOnError by remember { mutableStateOf(false) }
    var consumedAutoVoice by remember(launchRequest) { mutableStateOf(false) }

    val monochromeFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    val safePromptContext = remember(categories, creditCards) {
        NexusAiService.buildSafePromptContext(categories = categories, cards = creditCards)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedImageUri = uri
            activeMode = NexusAiTabMode.SMART_INPUT
            previewPlan = null
            queryAnswer = null
            apiError = null
        }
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
                    "Faça sua pergunta privada ao NOTYR..."
                }
            )
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onNotify("Reconhecimento de voz não disponível neste aparelho.")
        }
    }

    LaunchedEffect(launchRequest) {
        if (launchRequest?.autoStartVoice == true && !consumedAutoVoice) {
            consumedAutoVoice = true
            launchVoiceInput()
        }
    }

    fun runSmartInputAnalysis(forceOffline: Boolean) {
        if (isBusy) return
        isBusy = true
        apiError = null
        queryAnswer = null
        val currentImageUri = attachedImageUri
        scope.launch {
            val encodedImage = if (!forceOffline && currentImageUri != null) {
                encodeCompressedImageUri(context = context, uri = currentImageUri, maxSidePx = 1400)
            } else {
                null
            }
            if (!forceOffline && currentImageUri != null && encodedImage == null && promptText.isBlank()) {
                apiError = AiException(
                    kind = AiErrorKind.BAD_REQUEST,
                    userMessage = "Não foi possível ler a imagem anexada. Tente selecionar o print novamente."
                )
                canFallbackOnError = false
                isBusy = false
                return@launch
            }
            val outcome = aiService.analyzeSmartInput(
                prompt = promptText,
                forceOffline = forceOffline,
                contextOverride = safePromptContext,
                fetchCoverSuggestions = true,
                image = encodedImage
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

    val hasResult = (activeMode == NexusAiTabMode.SMART_INPUT && previewPlan != null) ||
        (activeMode == NexusAiTabMode.PRIVATE_QUERY && queryAnswer != null)
    var isInputFocused by remember { mutableStateOf(false) }
    val animatedInputMinHeight by animateDpAsState(
        targetValue = if (isInputFocused || promptText.isNotBlank()) 128.dp else 84.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 320f),
        label = "AiInputHeight"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background,
        contentColor = palette.textPrimary
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = onDismiss
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Voltar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = if (isBusy) "Processando..." else "NOTYR IA",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isBusy) palette.info else palette.textSecondary
                    )
                }

                // Cabeçalho + status dinâmico do modelo + Memória + API Key
                AiSheetHeaderBar(
                    hasSavedKey = hasSavedKey,
                    modelPrefs = modelPrefs,
                    personalMemory = personalMemory,
                    showApiKeyPanel = showApiKeyPanel,
                    onOpenMemory = { showMemoryDialog = true },
                    onToggleApiKeyPanel = { showApiKeyPanel = !showApiKeyPanel }
                )

                // Área central expansível: núcleo Halftone no centro ou conteúdo/resultado rolável
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = if (hasResult || showApiKeyPanel || apiError != null) {
                        Alignment.TopCenter
                    } else {
                        Alignment.Center
                    }
                ) {
                    if (hasResult || showApiKeyPanel || apiError != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AiHalftoneCoreOrb(
                                isBusy = isBusy,
                                isComposing = isInputFocused || promptText.isNotBlank(),
                                compact = true,
                                focused = isInputFocused,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )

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

                            if (activeMode == NexusAiTabMode.PRIVATE_QUERY) {
                                queryAnswer?.let { answer ->
                                    AiPrivateQueryAnswerCard(answer = answer)
                                }
                            }

                            if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                previewPlan?.let { plan ->
                                    AiPlanPreviewContainer(
                                        plan = plan,
                                        monochromeFilter = monochromeFilter,
                                        existingTransactions = existingTransactions,
                                        onUpdatePlan = { previewPlan = it },
                                        onConfirm = {
                                            onConfirmPlan(plan)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        AiHalftoneCoreOrb(
                            isBusy = isBusy,
                            isComposing = isInputFocused || promptText.isNotBlank(),
                            compact = false,
                            focused = isInputFocused
                        )
                    }
                }

                // Dock inferior fixado lá embaixo (sobe suavemente com o teclado)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AiSheetModeTabs(
                        activeMode = activeMode,
                        onSelectMode = { mode ->
                            if (activeMode != mode) {
                                activeMode = mode
                                apiError = null
                            }
                        }
                    )

                    AnimatedVisibility(visible = !isInputFocused) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (activeMode == NexusAiTabMode.PRIVATE_QUERY && !hasResult) {
                                AiDiscretionShieldCard(
                                    config = discretionConfig,
                                    categories = categories,
                                    onUpdateConfig = { updated ->
                                        discretionConfig = aiService.updateDiscretionConfig(updated)
                                    }
                                )
                            }

                            AiExampleChipsRow(
                                isSmartInputMode = activeMode == NexusAiTabMode.SMART_INPUT,
                                onSelectPrompt = { sample ->
                                    promptText = sample
                                    previewPlan = null
                                    queryAnswer = null
                                    apiError = null
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                        "Dica: 1 item por linha ou ';' · prefixos Tarefa:, Evento:, Gasto:"
                                    } else {
                                        "Consulta privada: apenas o recorte necessário sai do aparelho"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    AiGuideHelpDotButton(onClick = { showInputGuideDialog = true })
                                }
                            }
                        }
                    }

                    val showClosedLinkBanner = activeMode == NexusAiTabMode.SMART_INPUT &&
                        attachedImageUri == null &&
                        NexusShareTargetParser.isClosedSocialLink(promptText)

                    if (showClosedLinkBanner) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.warning.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.40f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = palette.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Links fechados (Instagram/TikTok) exigem login. Envie um print ou digite nome, data e cidade.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Enviar print",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.warning
                                    )
                                }
                            }
                        }
                    }

                    if (activeMode == NexusAiTabMode.SMART_INPUT && attachedImageUri != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.surfaceElevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = attachedImageUri,
                                    contentDescription = "Print anexado",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Print / imagem anexada",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Otimizada no aparelho (até 1400px) para leitura de PIX, cupons ou eventos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        attachedImageUri = null
                                        previewPlan = null
                                        apiError = null
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remover imagem",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = promptText,
                        onValueChange = {
                            promptText = it
                            if (previewPlan != null) previewPlan = null
                            if (queryAnswer != null) queryAnswer = null
                            if (apiError != null) apiError = null
                        },
                        minLines = 2,
                        maxLines = 6,
                        placeholder = {
                            Text(
                                if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                    "Digite, anexe um print ou fale: ex. Amanhã 14h dentista, ou comprovante PIX"
                                } else {
                                    "Pergunte em voz alta ou digite: ex. Quanto gastei essa semana? O que tenho livre sexta?"
                                }
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                    IconButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddPhotoAlternate,
                                            contentDescription = "Anexar print ou foto",
                                            tint = if (attachedImageUri != null) palette.accentNeon else palette.textSecondary
                                        )
                                    }
                                }
                                IconButton(onClick = ::launchVoiceInput) {
                                    Icon(
                                        imageVector = Icons.Outlined.Mic,
                                        contentDescription = "Entrada por voz",
                                        tint = palette.accentNeon
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = animatedInputMinHeight)
                            .onFocusChanged { isInputFocused = it.isFocused }
                    )

                    val canSubmit = if (activeMode == NexusAiTabMode.SMART_INPUT) {
                        (promptText.isNotBlank() || attachedImageUri != null) && !isBusy
                    } else {
                        promptText.isNotBlank() && !isBusy
                    }

                    Button(
                        onClick = {
                            if (activeMode == NexusAiTabMode.SMART_INPUT) {
                                runSmartInputAnalysis(forceOffline = false)
                            } else {
                                runPrivateQuery()
                            }
                        },
                        enabled = canSubmit,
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
                                text = when {
                                    attachedImageUri != null && hasSavedKey -> "Ler print com IA"
                                    hasSavedKey -> "Estruturar com IA"
                                    else -> "Estruturar no modo offline"
                                },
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
                }
            }
        }
    }

    if (showInputGuideDialog) {
        AiInputGuideDialog(
            onDismiss = { showInputGuideDialog = false },
            onInsertMultiItemExample = { example ->
                activeMode = NexusAiTabMode.SMART_INPUT
                promptText = example
                previewPlan = null
                queryAnswer = null
                apiError = null
            }
        )
    }

    if (showMemoryDialog) {
        AiPersonalMemoryDialog(
            initialMemory = personalMemory,
            onDismiss = { showMemoryDialog = false },
            onSave = { updated ->
                personalMemory = aiService.savePersonalMemory(updated)
                onNotify(
                    if (personalMemory.isActive) {
                        "Memória pessoal salva (${personalMemory.lineCount} linhas)."
                    } else {
                        "Preferências da memória pessoal atualizadas."
                    }
                )
            },
            onNotify = onNotify
        )
    }
}

@Composable
private fun AiHalftoneCoreOrb(
    isBusy: Boolean,
    isComposing: Boolean,
    compact: Boolean,
    focused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val orbSize by animateDpAsState(
        targetValue = when {
            compact -> 96.dp
            focused -> 122.dp
            else -> 184.dp
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
        label = "AiOrbSize"
    )
    val transition = rememberInfiniteTransition(label = "AiOrbTransition")
    val ringRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isBusy) 2200 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "AiOrbRingRotation"
    )
    val pulseFactor by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isBusy) 720 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AiOrbPulse"
    )
    val activeScale by animateFloatAsState(
        targetValue = when {
            isBusy -> pulseFactor
            isComposing -> 1.02f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "AiOrbScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            isBusy -> 0.34f
            isComposing -> 0.18f
            else -> 0.10f
        },
        animationSpec = tween(durationMillis = 360),
        label = "AiOrbGlowAlpha"
    )
    val ringColor = if (isBusy) palette.info else palette.highlight

    Box(
        modifier = modifier
            .size(orbSize + 24.dp)
            .graphicsLayer {
                scaleX = activeScale
                scaleY = activeScale
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = glowAlpha),
                        Color.Transparent
                    )
                ),
                radius = size.minDimension / 2f
            )
            if (isBusy || isComposing) {
                val stroke = Stroke(width = if (isBusy) 2.2.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = ringColor.copy(alpha = if (isBusy) 0.78f else 0.30f),
                    startAngle = ringRotation,
                    sweepAngle = if (isBusy) 110f else 75f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor.copy(alpha = if (isBusy) 0.45f else 0.18f),
                    startAngle = ringRotation + 180f,
                    sweepAngle = if (isBusy) 90f else 55f,
                    useCenter = false,
                    style = stroke
                )
            }
        }

        NexusHalftoneSphere(
            modifier = Modifier.size(orbSize),
            spacingDp = if (compact) 8.5.dp else 10.dp,
            maxDotRadiusDp = if (compact) 3.1.dp else 3.8.dp,
            minDotRadiusDp = 0.55.dp,
            animateBreathing = true,
            cycleDurationMs = if (isBusy) 1350 else if (isComposing) 3000 else 5200,
            waveAmplitude = if (isBusy) 0.16f else if (isComposing) 0.11f else 0.085f
        )
    }
}

private suspend fun encodeCompressedImageUri(
    context: Context,
    uri: Uri,
    maxSidePx: Int = 1400
): AiInlineImage? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return@runCatching null

        var sampleSize = 1
        while ((origW / sampleSize) > maxSidePx * 2 || (origH / sampleSize) > maxSidePx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        val maxDim = maxOf(decoded.width, decoded.height)
        val finalBitmap = if (maxDim > maxSidePx) {
            val scale = maxSidePx.toFloat() / maxDim.toFloat()
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        finalBitmap.recycle()

        val bytes = out.toByteArray()
        if (bytes.isEmpty()) return@runCatching null
        AiInlineImage(
            mimeType = "image/jpeg",
            base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP)
        )
    }.getOrNull()
}
