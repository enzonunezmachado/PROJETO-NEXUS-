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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Mic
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nexus.app.data.ai.AiChatExecutedAction
import com.nexus.app.data.ai.AiChatMessage
import com.nexus.app.data.ai.AiChatRole
import com.nexus.app.data.ai.AiChatSession
import com.nexus.app.data.ai.AiChatSessionSummary
import com.nexus.app.data.ai.AiChatTaskChoice
import com.nexus.app.data.ai.AiConnectionTestResult
import com.nexus.app.data.ai.AiInlineImage
import com.nexus.app.data.ai.NexusAiChatStore
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.SerializableSmartPlan
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.ai.appfunctions.NexusAiLaunchRequest
import com.nexus.app.data.ai.appfunctions.NexusShareTargetParser
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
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
    // Mantemos os callbacks existentes na assinatura para 100% de compatibilidade com MainActivity/AppFunctions.
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chatStore = remember(context) { NexusAiChatStore(context) }
    BackHandler(onBack = onDismiss)

    var activeSession by remember { mutableStateOf(AiChatSession()) }
    var sessionSummaries by remember { mutableStateOf<List<AiChatSessionSummary>>(emptyList()) }
    var showChatsDialog by remember { mutableStateOf(false) }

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
    var consumedAutoVoice by remember(launchRequest) { mutableStateOf(false) }
    var isInputFocused by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val safePromptContext = remember(categories, creditCards) {
        NexusAiService.buildSafePromptContext(categories = categories, cards = creditCards)
    }

    LaunchedEffect(Unit) {
        val (loaded, list) = chatStore.loadOrCreateActiveSession()
        activeSession = loaded
        sessionSummaries = list
    }

    LaunchedEffect(activeSession.id, activeSession.messages.size, isBusy) {
        if (activeSession.messages.isNotEmpty()) {
            val targetIndex = activeSession.messages.size - 1 + if (isBusy) 1 else 0
            runCatching { listState.animateScrollToItem(targetIndex.coerceAtLeast(0)) }
        }
    }

    suspend fun persistSession(updated: AiChatSession) {
        val normalized = NexusAiChatStore.updateRollingSummaryIfNeeded(
            updated.copy(updatedAtMillis = System.currentTimeMillis())
        )
        activeSession = normalized
        sessionSummaries = chatStore.saveSession(normalized)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedImageUri = uri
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
            }
        }
    }

    fun launchVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale com a NOTYR IA...")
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

    fun sendUserMessage(overrideText: String? = null) {
        if (isBusy) return
        val cleanText = (overrideText ?: promptText).trim()
        val currentImageUri = if (overrideText == null) attachedImageUri else null
        if (cleanText.isEmpty() && currentImageUri == null) return

        isBusy = true
        showApiKeyPanel = false
        if (overrideText == null) {
            promptText = ""
            attachedImageUri = null
        }

        val sessionBeforeTurn = activeSession
        val userMsg = AiChatMessage(
            role = AiChatRole.USER,
            text = cleanText.ifBlank { "Analise esta imagem." },
            hasImageAttachment = currentImageUri != null
        )

        scope.launch {
            val withUser = sessionBeforeTurn.copy(messages = sessionBeforeTurn.messages + userMsg)
            persistSession(withUser)

            val encodedImage = if (currentImageUri != null) {
                encodeCompressedImageUri(context = context, uri = currentImageUri, maxSidePx = 1400)
            } else {
                null
            }

            val assistantMsg = if (currentImageUri != null && encodedImage == null && cleanText.isEmpty()) {
                AiChatMessage(
                    role = AiChatRole.ASSISTANT,
                    text = "Não foi possível ler a imagem anexada. Tente selecionar o print novamente."
                )
            } else {
                aiService.runAgentTurn(
                    userText = cleanText,
                    session = sessionBeforeTurn,
                    safePromptContext = safePromptContext,
                    image = encodedImage
                )
            }

            modelPrefs = aiService.getModelPreferences()
            personalMemory = aiService.getPersonalMemory()
            val withAssistant = activeSession.copy(messages = activeSession.messages + assistantMsg)
            persistSession(withAssistant)
            isBusy = false
        }
    }

    fun triggerMaterializeConversation() {
        if (isBusy || activeSession.messages.isEmpty()) return
        isBusy = true
        showApiKeyPanel = false
        val snapshot = activeSession
        scope.launch {
            val planMessage = aiService.materializeConversationPlan(
                session = snapshot,
                safePromptContext = safePromptContext
            )
            modelPrefs = aiService.getModelPreferences()
            persistSession(activeSession.copy(messages = activeSession.messages + planMessage))
            isBusy = false
        }
    }

    fun handleSelectDisambiguationChoice(choice: AiChatTaskChoice) {
        if (isBusy) return
        isBusy = true
        scope.launch {
            val reply = aiService.executeDirectTaskChoice(choice)
            persistSession(activeSession.copy(messages = activeSession.messages + reply))
            isBusy = false
        }
    }

    fun handleUndoAction(messageId: String, action: AiChatExecutedAction) {
        if (isBusy || action.undone) return
        isBusy = true
        scope.launch {
            aiService.undoAgentAction(action)
                .onSuccess { msg ->
                    val updatedMessages = activeSession.messages.map { item ->
                        if (item.id == messageId && item.executedAction != null) {
                            item.copy(executedAction = item.executedAction.copy(undone = true))
                        } else {
                            item
                        }
                    }
                    personalMemory = aiService.getPersonalMemory()
                    persistSession(activeSession.copy(messages = updatedMessages))
                    onNotify(msg)
                }
                .onFailure { err ->
                    onNotify(err.message ?: "Não foi possível desfazer a ação.")
                }
            isBusy = false
        }
    }

    fun handleUpdateMessagePlan(messageId: String, updatedPlan: SerializableSmartPlan) {
        scope.launch {
            val updatedMessages = activeSession.messages.map { item ->
                if (item.id == messageId && !item.planSaved) {
                    item.copy(plan = updatedPlan)
                } else {
                    item
                }
            }
            persistSession(activeSession.copy(messages = updatedMessages))
        }
    }

    fun handleConfirmMessagePlan(messageId: String, serializablePlan: SerializableSmartPlan) {
        if (isBusy) return
        val currentMsg = activeSession.messages.firstOrNull { it.id == messageId } ?: return
        if (currentMsg.planSaved) return

        val domainPlan = serializablePlan.toSmartInputPlan()
        if (domainPlan.totalSelectedCount <= 0) {
            onNotify("Marque ao menos 1 item para salvar.")
            return
        }

        isBusy = true
        scope.launch {
            // Salva diretamente via aiService (evita duplicidade e retorna o resumo exato para travar o card).
            val summary = aiService.applySmartInputPlan(domainPlan)
            val summaryText = summary.toUserMessage()
            val updatedMessages = activeSession.messages.map { item ->
                if (item.id == messageId) {
                    item.copy(
                        plan = serializablePlan,
                        planSaved = summary.totalSaved > 0,
                        planSavedSummary = summaryText
                    )
                } else {
                    item
                }
            }
            persistSession(activeSession.copy(messages = updatedMessages))
            onNotify(summaryText)
            isBusy = false
        }
    }

    val animatedInputMinHeight by animateDpAsState(
        targetValue = if (isInputFocused || promptText.isNotBlank()) 64.dp else 52.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 320f),
        label = "AiChatInputHeight"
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
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Barra superior: Voltar | Seletor de Conversas | + Novo chat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                        onClick = onDismiss
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Voltar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }

                    NexusGlassPill(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        onClick = { showChatsDialog = true }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Alternar conversa",
                            tint = palette.accentNeon,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activeSession.title.ifBlank { "Nova conversa" },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        onClick = {
                            if (!isBusy) {
                                scope.launch {
                                    val (fresh, list) = chatStore.createNewSession()
                                    activeSession = fresh
                                    sessionSummaries = list
                                    showApiKeyPanel = false
                                    onNotify("Novo chat iniciado.")
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Novo chat",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Cabeçalho de status do modelo + Memória Pessoal + API Key
                AiSheetHeaderBar(
                    hasSavedKey = hasSavedKey,
                    modelPrefs = modelPrefs,
                    personalMemory = personalMemory,
                    showApiKeyPanel = showApiKeyPanel,
                    onOpenMemory = { showMemoryDialog = true },
                    onToggleApiKeyPanel = { showApiKeyPanel = !showApiKeyPanel }
                )

                // Área central: Painel de Chave/Privacidade, Orb Halftone vazio ou Stream do Chat
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = if (activeSession.messages.isEmpty() && !showApiKeyPanel) {
                        Alignment.Center
                    } else {
                        Alignment.TopCenter
                    }
                ) {
                    if (showApiKeyPanel) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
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

                            AiDiscretionShieldCard(
                                config = discretionConfig,
                                categories = categories,
                                onUpdateConfig = { updated ->
                                    discretionConfig = aiService.updateDiscretionConfig(updated)
                                }
                            )
                        }
                    } else if (activeSession.messages.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            AiHalftoneCoreOrb(
                                isBusy = isBusy,
                                isComposing = isInputFocused || promptText.isNotBlank(),
                                compact = false,
                                focused = isInputFocused
                            )
                            Text(
                                text = "Agente NOTYR · Modo Híbrido",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Planeje viagens, consulte agenda/finanças/CRM, conclua tarefas ou mande prints no mesmo chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (activeSession.rollingSummary.isNotBlank()) {
                                item(key = "rolling_summary_hint") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.surfaceElevated.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = "Resumo automático ativo (${activeSession.summarizedMessageCount} mensagens anteriores compactadas para manter a conversa rápida).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }

                            items(activeSession.messages, key = { it.id }) { msg ->
                                AiChatMessageBubble(
                                    message = msg,
                                    isBusy = isBusy,
                                    onUndoAction = ::handleUndoAction,
                                    onSelectDisambiguationChoice = ::handleSelectDisambiguationChoice,
                                    onUpdateMessagePlan = ::handleUpdateMessagePlan,
                                    onConfirmMessagePlan = ::handleConfirmMessagePlan
                                )
                            }

                            if (isBusy) {
                                item(key = "agent_thinking_orb") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AiHalftoneCoreOrb(
                                            isBusy = true,
                                            isComposing = false,
                                            compact = true,
                                            focused = false
                                        )
                                        Text(
                                            text = "Pensando e verificando seu NOTYR...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Dock inferior fixo: Chips iniciais OU CTA "Transformar conversa em plano" + Composer unificado
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeSession.messages.isEmpty() && !isInputFocused) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiExampleChip("Planejar viagem") {
                                promptText = "Quero planejar uma viagem de 3 dias com restaurantes, passeios e checklist de malas"
                            }
                            AiExampleChip("Agenda & livres") {
                                promptText = "O que tenho hoje e quais horários livres tenho amanhã?"
                            }
                            AiExampleChip("Gastos do mês") {
                                promptText = "Quanto gastei essa semana e em quais categorias?"
                            }
                            AiExampleChip("Criar tarefa") {
                                promptText = "Cria tarefa revisar proposta comercial até sexta"
                            }
                            AiExampleChip("Guia rápido") {
                                showInputGuideDialog = true
                            }
                        }
                    } else if (activeSession.messages.size >= 2 && !isBusy && !showApiKeyPanel) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            NexusGlassPill(
                                selected = false,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                onClick = ::triggerMaterializeConversation
                            ) {
                                NexusGeminiSparkleIcon(size = 13.dp, tint = palette.accentNeon)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Transformar conversa em plano",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }

                    val showClosedLinkBanner = attachedImageUri == null &&
                        NexusShareTargetParser.isClosedSocialLink(promptText)
                    if (showClosedLinkBanner) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.warning.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.40f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = palette.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Links fechados (Instagram/TikTok) exigem login. Envie um print ou digite os detalhes.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Print",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.warning
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = attachedImageUri != null) {
                        attachedImageUri?.let { uri ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surfaceElevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Print anexado",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Print / imagem anexada",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "Otimizada no aparelho (até 1400px)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { attachedImageUri = null },
                                        modifier = Modifier.size(32.dp)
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
                    }

                    // Campo unificado de chat + anexar imagem + voz + enviar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            minLines = 1,
                            maxLines = 5,
                            placeholder = {
                                Text(
                                    text = "Converse, pergunte, mande um print ou peça uma ação...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { imagePickerLauncher.launch("image/*") },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddPhotoAlternate,
                                            contentDescription = "Anexar imagem ou print",
                                            tint = if (attachedImageUri != null) palette.accentNeon else palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = ::launchVoiceInput,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = "Falar por voz",
                                            tint = palette.accentNeon,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.highlight.copy(alpha = 0.65f),
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = animatedInputMinHeight)
                                .onFocusChanged { isInputFocused = it.isFocused }
                        )

                        val canSend = (promptText.isNotBlank() || attachedImageUri != null) && !isBusy
                        Surface(
                            onClick = { sendUserMessage() },
                            enabled = canSend,
                            shape = RoundedCornerShape(18.dp),
                            color = if (canSend) palette.accentNeon else palette.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (canSend) palette.accentNeon else palette.border
                            ),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.textSecondary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Send,
                                        contentDescription = "Enviar mensagem",
                                        tint = if (canSend) palette.onAccentNeon else palette.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChatsDialog) {
        AiChatSessionsSheetDialog(
            sessions = sessionSummaries,
            activeSessionId = activeSession.id,
            onDismiss = { showChatsDialog = false },
            onSelectSession = { sessionId ->
                scope.launch {
                    val loaded = chatStore.loadSession(sessionId)
                    if (loaded != null) {
                        activeSession = loaded
                        showApiKeyPanel = false
                    }
                }
            },
            onCreateNewSession = {
                scope.launch {
                    val (fresh, list) = chatStore.createNewSession()
                    activeSession = fresh
                    sessionSummaries = list
                    showApiKeyPanel = false
                }
            },
            onDeleteSession = { sessionId ->
                scope.launch {
                    val (next, list) = chatStore.deleteSession(sessionId)
                    activeSession = next
                    sessionSummaries = list
                    onNotify("Histórico do chat removido. Seus dados do NOTYR continuam intactos.")
                }
            }
        )
    }

    if (showInputGuideDialog) {
        AiInputGuideDialog(
            onDismiss = { showInputGuideDialog = false },
            onInsertMultiItemExample = { example ->
                promptText = example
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
            compact -> 56.dp
            focused -> 118.dp
            else -> 178.dp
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
            .size(orbSize + if (compact) 14.dp else 24.dp)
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
            spacingDp = if (compact) 6.8.dp else 10.dp,
            maxDotRadiusDp = if (compact) 2.3.dp else 3.8.dp,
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
