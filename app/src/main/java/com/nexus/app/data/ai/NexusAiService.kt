package com.nexus.app.data.ai

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Camada de serviço/domínio unificada (Kotlin Coroutines) para todas as ações de IA do NEXUS.
 * Compartilhada entre a interface interna (✦ IA) e futuras integrações Hands-Free (AppFunctions).
 */
class NexusAiService(
    private val repository: NexusRepository,
    private val keyStore: AiApiKeyStore,
    private val geminiClient: NexusGeminiClient = NexusGeminiClient(),
    private val preferencesStore: AiPreferencesStore = InMemoryAiPreferencesStore()
) {
    private val queryTools = NexusAiQueryTools(repository)
    private val queryClient = NexusGeminiQueryClient(geminiClient)
    private val agentEngine by lazy {
        NexusAiAgentEngine(
            service = this,
            repository = repository,
            queryTools = queryTools,
            queryClient = queryClient
        )
    }

    val activeModelName: String
        get() = preferencesStore.loadModelPreferences().selectedModelId

    fun hasApiKey(): Boolean = keyStore.hasKey()

    fun maskedApiKey(): String? = keyStore.maskedPreview()

    fun saveApiKey(rawApiKey: String): Result<Unit> = runCatching {
        keyStore.saveKey(rawApiKey)
    }

    fun clearApiKey() {
        keyStore.clearKey()
    }

    fun getModelPreferences(): AiModelPreferences = preferencesStore.loadModelPreferences()

    fun setAutoModelSelection(enabled: Boolean): AiModelPreferences {
        val current = preferencesStore.loadModelPreferences()
        val updated = if (enabled && current.cachedModels.isNotEmpty()) {
            val best = NexusGeminiClient.pickBestFlashModel(current.cachedModels)?.id ?: current.selectedModelId
            current.copy(autoSelectFlash = true, selectedModelId = best)
        } else {
            current.copy(autoSelectFlash = enabled)
        }
        preferencesStore.saveModelPreferences(updated)
        return updated
    }

    fun setSelectedModel(modelId: String, autoSelect: Boolean = false): AiModelPreferences {
        val clean = modelId.trim().removePrefix("models/")
        val current = preferencesStore.loadModelPreferences()
        val updated = current.copy(
            autoSelectFlash = autoSelect,
            selectedModelId = clean.ifEmpty { current.selectedModelId }
        )
        preferencesStore.saveModelPreferences(updated)
        return updated
    }

    fun getDiscretionConfig(): AiDiscretionConfig = preferencesStore.loadDiscretionConfig()

    fun updateDiscretionConfig(config: AiDiscretionConfig): AiDiscretionConfig {
        preferencesStore.saveDiscretionConfig(config)
        return preferencesStore.loadDiscretionConfig()
    }

    fun getPersonalMemory(): AiPersonalMemory = preferencesStore.loadPersonalMemory()

    fun savePersonalMemory(memory: AiPersonalMemory): AiPersonalMemory {
        preferencesStore.savePersonalMemory(memory.copy(content = AiPersonalMemory.sanitize(memory.content)))
        return preferencesStore.loadPersonalMemory()
    }

    internal suspend fun executeLocalQueryTool(
        toolName: String,
        args: kotlinx.serialization.json.JsonObject,
        today: LocalDate = LocalDate.now()
    ): LocalToolExecutionResult = queryTools.execute(
        toolName = toolName,
        args = args,
        today = today,
        discretionConfig = preferencesStore.loadDiscretionConfig()
    )

    suspend fun refreshAvailableModels(apiKeyOverride: String? = null): Result<AiModelPreferences> = runCatching {
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: keyStore.getKey().orEmpty()
        val models = geminiClient.listAvailableModels(key)
        val current = preferencesStore.loadModelPreferences()
        val resolvedModel = when {
            current.autoSelectFlash && models.isNotEmpty() ->
                NexusGeminiClient.pickBestFlashModel(models)?.id ?: current.selectedModelId
            models.any { it.id == current.selectedModelId } ->
                current.selectedModelId
            models.isNotEmpty() ->
                NexusGeminiClient.pickBestFlashModel(models)?.id ?: models.first().id
            else ->
                current.selectedModelId
        }
        val updated = current.copy(
            selectedModelId = resolvedModel,
            cachedModels = models
        )
        preferencesStore.saveModelPreferences(updated)
        updated
    }

    suspend fun testConnection(apiKeyOverride: String? = null): AiConnectionTestResult {
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: keyStore.getKey().orEmpty()
        val modelPrefs = preferencesStore.loadModelPreferences()
        val result = geminiClient.testConnection(
            apiKey = key,
            preferredModelId = modelPrefs.selectedModelId,
            autoSelectFlash = modelPrefs.autoSelectFlash
        )
        if (result.success) {
            val updatedPrefs = modelPrefs.copy(
                selectedModelId = result.modelName,
                cachedModels = result.availableModels.ifEmpty { modelPrefs.cachedModels }
            )
            preferencesStore.saveModelPreferences(updatedPrefs)
        }
        return result
    }

    /**
     * Monta contexto seguro para o modelo contendo apenas nomes e escopos de categorias
     * e nomes de cartões de crédito — nunca saldos, limites, faturas ou dados sensíveis.
     */
    suspend fun buildSafePromptContext(): AiPromptContext {
        val categories = repository.observeCategories().first()
        val cards = repository.observeCardsWithStatements().first().map { it.card }
        return buildSafePromptContext(categories = categories, cards = cards)
    }

    suspend fun analyzeSmartInput(
        prompt: String,
        forceOffline: Boolean = false,
        contextOverride: AiPromptContext? = null,
        fetchCoverSuggestions: Boolean = true,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        image: AiInlineImage? = null
    ): AiAnalysisOutcome {
        val cleanPrompt = prompt.trim()
        val hasImage = image != null && image.base64Data.isNotBlank()
        if (cleanPrompt.isEmpty() && !hasImage) {
            return AiAnalysisOutcome.Failure(
                error = AiException(
                    kind = AiErrorKind.BAD_REQUEST,
                    userMessage = "Digite uma frase ou anexe um print para estruturar."
                ),
                canUseOfflineFallback = false
            )
        }

        val today = now.toLocalDate()
        val memoryText = preferencesStore.loadPersonalMemory().effectiveContentForPrompt()
        val baseContext = contextOverride ?: buildSafePromptContext()
        val enrichedContext = if (baseContext.personalMemoryText.isBlank() && memoryText.isNotBlank()) {
            baseContext.copy(personalMemoryText = memoryText)
        } else {
            baseContext
        }

        if (forceOffline) {
            if (cleanPrompt.isEmpty()) {
                return AiAnalysisOutcome.Failure(
                    error = AiException(
                        kind = AiErrorKind.BAD_REQUEST,
                        userMessage = "A leitura de prints requer conexão com o Gemini. Digite um resumo curto para usar o modo offline."
                    ),
                    canUseOfflineFallback = false
                )
            }
            val offlinePlan = enrichEventCoversIfNeeded(
                plan = GeminiSmartInputEngine.parseOfflineFallback(cleanPrompt, today, enrichedContext).copy(
                    notice = "Estruturado localmente no modo offline. Revise antes de salvar."
                ),
                fetchCoverSuggestions = fetchCoverSuggestions
            )
            return AiAnalysisOutcome.Success(offlinePlan)
        }

        val savedKey = keyStore.getKey().orEmpty()
        if (savedKey.isBlank()) {
            if (cleanPrompt.isEmpty() && hasImage) {
                return AiAnalysisOutcome.Failure(
                    error = AiException(
                        kind = AiErrorKind.INVALID_API_KEY,
                        userMessage = "Configure sua chave da API Gemini para ler prints e comprovantes automaticamente, ou digite um resumo."
                    ),
                    canUseOfflineFallback = false
                )
            }
            val offlinePlan = enrichEventCoversIfNeeded(
                plan = GeminiSmartInputEngine.parseOfflineFallback(cleanPrompt, today, enrichedContext).copy(
                    notice = "Modo offline ativo (nenhuma chave Gemini configurada). Configure sua chave para usar o Gemini."
                ),
                fetchCoverSuggestions = fetchCoverSuggestions
            )
            return AiAnalysisOutcome.Success(offlinePlan)
        }

        return try {
            val cloudPlan = executeWithAutoModelRecovery(savedKey) { resolvedModelId ->
                geminiClient.generateStructuredPlan(
                    prompt = cleanPrompt,
                    apiKey = savedKey,
                    modelId = resolvedModelId,
                    context = enrichedContext,
                    now = now,
                    image = image
                )
            }
            AiAnalysisOutcome.Success(
                enrichEventCoversIfNeeded(cloudPlan, fetchCoverSuggestions)
            )
        } catch (err: Throwable) {
            val mapped = geminiClient.classifyThrowable(err)
            if (mapped.kind == AiErrorKind.NO_INTERNET && cleanPrompt.isNotEmpty()) {
                val offlinePlan = GeminiSmartInputEngine.parseOfflineFallback(cleanPrompt, today, enrichedContext).copy(
                    notice = "Sem conexão com a internet. Estruturado localmente no modo offline."
                )
                AiAnalysisOutcome.Success(offlinePlan)
            } else {
                AiAnalysisOutcome.Failure(
                    error = mapped,
                    canUseOfflineFallback = cleanPrompt.isNotEmpty()
                )
            }
        }
    }

    /**
     * Consulta privada sob demanda com Function Calling local e Escudo de Discrição.
     */
    suspend fun answerPrivateQuery(
        question: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiQueryOutcome {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) {
            return AiQueryOutcome.Failure(
                AiException(
                    kind = AiErrorKind.BAD_REQUEST,
                    userMessage = "Digite ou fale uma pergunta para consultar seus dados."
                )
            )
        }

        val savedKey = keyStore.getKey().orEmpty()
        if (savedKey.isBlank()) {
            return AiQueryOutcome.Failure(
                AiException(
                    kind = AiErrorKind.INVALID_API_KEY,
                    userMessage = "Configure sua chave da API Gemini para usar o modo de Consulta Privada."
                )
            )
        }

        val discretionConfig = preferencesStore.loadDiscretionConfig()
        val memoryText = preferencesStore.loadPersonalMemory().effectiveContentForPrompt()
        return try {
            val answer = executeWithAutoModelRecovery(savedKey) { resolvedModelId ->
                queryClient.answerWithLocalTools(
                    question = cleanQuestion,
                    apiKey = savedKey,
                    modelId = resolvedModelId,
                    toolsExecutor = queryTools,
                    discretionConfig = discretionConfig,
                    personalMemoryText = memoryText,
                    now = now
                )
            }
            AiQueryOutcome.Success(answer)
        } catch (err: Throwable) {
            AiQueryOutcome.Failure(geminiClient.classifyThrowable(err))
        }
    }

    /**
     * Turno unificado do Agente Conversacional NOTYR IA em Modo Híbrido:
     * conversa livremente, consulta dados via Function Calling, executa ações diretas
     * com botão Desfazer (ou lista opções em caso de ambiguidade), salva memória incremental
     * e cai automaticamente no modo offline sem quebrar o fluxo.
     */
    suspend fun runAgentTurn(
        userText: String,
        session: AiChatSession,
        safePromptContext: AiPromptContext? = null,
        image: AiInlineImage? = null,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiChatMessage = agentEngine.runTurn(
        userText = userText,
        session = session,
        safePromptContext = safePromptContext,
        image = image,
        now = now
    )

    suspend fun materializeConversationPlan(
        session: AiChatSession,
        safePromptContext: AiPromptContext? = null,
        instructionOverride: String? = null,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiChatMessage = agentEngine.materializeConversationPlan(
        session = session,
        safePromptContext = safePromptContext,
        instructionOverride = instructionOverride,
        now = now
    )

    suspend fun executeDirectTaskChoice(
        choice: AiChatTaskChoice,
        today: LocalDate = DateTimeUtils.todayLocalDate()
    ): AiChatMessage = agentEngine.executeDirectTaskChoice(choice = choice, today = today)

    suspend fun undoAgentAction(action: AiChatExecutedAction): Result<String> =
        agentEngine.undoExecutedAction(action)

    internal fun getRawApiKeyOrEmpty(): String = keyStore.getKey().orEmpty()

    internal fun classifyError(err: Throwable): AiException = geminiClient.classifyThrowable(err)

    internal suspend fun <T> runWithAutoModelRecovery(
        apiKey: String,
        block: suspend (modelId: String) -> T
    ): T = executeWithAutoModelRecovery(apiKey, block)

    /**
     * Se o modelo configurado retornar 404 (descontinuado ou indisponível na conta) e o modo
     * Automático estiver ativo, consulta os modelos reais da conta e tenta novamente uma vez.
     */
    private suspend fun <T> executeWithAutoModelRecovery(
        apiKey: String,
        block: suspend (modelId: String) -> T
    ): T {
        val prefs = preferencesStore.loadModelPreferences()
        return try {
            block(prefs.selectedModelId)
        } catch (err: AiException) {
            if (err.kind == AiErrorKind.MODEL_UNAVAILABLE && prefs.autoSelectFlash) {
                val refreshed = refreshAvailableModels(apiKey).getOrNull()
                val nextModel = refreshed?.selectedModelId?.takeIf { it != prefs.selectedModelId }
                    ?: refreshed?.cachedModels?.firstOrNull { it.id != prefs.selectedModelId }?.id
                if (nextModel != null) {
                    setSelectedModel(nextModel, autoSelect = true)
                    block(nextModel)
                } else {
                    throw err
                }
            } else {
                throw err
            }
        }
    }

    suspend fun createTask(
        draft: SmartTaskDraft,
        categories: List<CategoryEntity>? = null
    ): Result<String> {
        val cleanTitle = draft.title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Título da tarefa é obrigatório."))
        }
        val availableCategories = categories ?: repository.observeCategories().first()
        val resolvedCategoryId = resolveCategoryId(
            categoryName = draft.categoryName,
            preferredScope = CategoryScope.TASK,
            categories = availableCategories
        )
        val date = draft.dueDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val time = draft.dueTime?.let { parseHhMm(it) }
        val dueAt = when {
            date != null && time != null -> DateTimeUtils.localDateTimeToEpoch(date, time)
            date != null -> DateTimeUtils.localDateToStartOfDayEpoch(date)
            else -> null
        }
        val priority = TaskPriority.fromStringOrDefault(draft.priority)
        val subtasks = draft.subtasks
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { Triple<String?, String, Boolean>(null, it, false) }
            .takeIf { it.isNotEmpty() }

        return repository.saveTask(
            title = cleanTitle,
            description = draft.description.trim(),
            categoryId = resolvedCategoryId,
            priority = priority,
            dueAt = dueAt,
            hasDueTime = time != null,
            notes = draft.notes.trim(),
            subtaskDrafts = subtasks
        )
    }

    suspend fun createAppointment(
        draft: SmartAppointmentDraft,
        categories: List<CategoryEntity>? = null
    ): Result<String> {
        val cleanTitle = draft.title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Título do compromisso é obrigatório."))
        }
        val availableCategories = categories ?: repository.observeCategories().first()
        val resolvedCategoryId = resolveCategoryId(
            categoryName = draft.categoryName,
            preferredScope = CategoryScope.APPOINTMENT,
            categories = availableCategories
        )
        val date = runCatching { LocalDate.parse(draft.dateIso) }.getOrElse { DateTimeUtils.todayLocalDate() }
        val startTime = parseHhMm(draft.startTime) ?: LocalTime.of(9, 0)
        val endTime = parseHhMm(draft.endTime) ?: startTime.plusHours(1)
        val startAt = DateTimeUtils.localDateTimeToEpoch(date, startTime)
        val endAt = DateTimeUtils.localDateTimeToEpoch(date, endTime)
            .coerceAtLeast(startAt + 30 * 60 * 1000L)

        val checklist = draft.checklist
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { Triple<String?, String, Boolean>(null, it, false) }
            .takeIf { it.isNotEmpty() }

        val recDay = draft.recurrenceWeeklyDay?.let {
            runCatching { DayOfWeek.valueOf(it.uppercase()) }.getOrNull()
        }
        val recurrenceDraft = recDay?.let { day ->
            TaskRecurrenceDraft(
                frequency = TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS,
                weekdaysMask = RecurrenceEngine.weekdayBit(day),
                startDateIso = date.toString(),
                templateSubtasks = draft.checklist.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            )
        }
        val combinedDescription = listOf(draft.description.trim(), draft.notes.trim())
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n\n")

        return repository.saveAppointment(
            title = cleanTitle,
            description = combinedDescription,
            categoryId = resolvedCategoryId,
            startAt = startAt,
            endAt = endAt,
            location = draft.location.trim(),
            link = draft.link.trim(),
            recurrenceDraft = recurrenceDraft,
            checklistDrafts = checklist
        )
    }

    suspend fun createEvent(
        draft: SmartEventDraft,
        categories: List<CategoryEntity>? = null
    ): Result<String> {
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nome do evento é obrigatório."))
        }
        val availableCategories = categories ?: repository.observeCategories().first()
        val resolvedCategoryId = resolveCategoryId(
            categoryName = draft.categoryName,
            preferredScope = CategoryScope.EVENT,
            categories = availableCategories
        )
        val date = runCatching { LocalDate.parse(draft.dateIso) }.getOrElse { DateTimeUtils.todayLocalDate() }
        val startTime = parseHhMm(draft.startTime) ?: LocalTime.of(12, 0)
        val endTime = parseHhMm(draft.endTime) ?: startTime.plusHours(2)
        val startAt = DateTimeUtils.localDateTimeToEpoch(date, startTime)
        val endAt = DateTimeUtils.localDateTimeToEpoch(date, endTime)
            .coerceAtLeast(startAt + 60 * 60 * 1000L)

        val checklist = draft.checklist
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { Triple<String?, String, Boolean>(null, it, false) }
            .takeIf { it.isNotEmpty() }

        val cleanOfficialLink = draft.officialLink.trim()
        val cleanMapsUrl = draft.mapsUrl.trim()
        val primaryLink = cleanOfficialLink.ifEmpty { cleanMapsUrl }
        val combinedNotes = buildString {
            if (draft.notes.isNotBlank()) append(draft.notes.trim())
            if (cleanOfficialLink.isNotEmpty() && cleanMapsUrl.isNotEmpty() && cleanMapsUrl != cleanOfficialLink) {
                if (isNotEmpty()) append("\n")
                append("Google Maps: $cleanMapsUrl")
            }
        }

        val result = repository.saveEvent(
            name = cleanName,
            description = draft.description.trim(),
            categoryId = resolvedCategoryId,
            startAt = startAt,
            endAt = endAt,
            officialLink = primaryLink,
            locationName = draft.locationName.trim(),
            address = draft.address.trim(),
            city = draft.city.trim(),
            notes = combinedNotes,
            checklistDrafts = checklist
        )

        result.onSuccess { savedId ->
            if (!draft.suggestedCoverUri.isNullOrBlank()) {
                repository.updateEventCover(
                    eventId = savedId,
                    coverUri = draft.suggestedCoverUri,
                    coverTintMonochrome = draft.useMonochromeCover
                )
            }
        }
        return result
    }

    suspend fun createTransaction(
        draft: SmartTransactionDraft,
        categories: List<CategoryEntity>? = null,
        cards: List<CreditCardEntity>? = null
    ): Result<String> {
        val cleanDesc = draft.description.trim()
        if (cleanDesc.isEmpty() || draft.amountCents <= 0L) {
            return Result.failure(IllegalArgumentException("Descrição e valor positivo são obrigatórios."))
        }
        val availableCategories = categories ?: repository.observeCategories().first()
        val availableCards = cards ?: repository.observeCardsWithStatements().first().map { it.card }

        val resolvedCategoryId = resolveCategoryId(
            categoryName = draft.categoryName,
            preferredScope = CategoryScope.FINANCE,
            categories = availableCategories
        )
        val resolvedCardId = resolveCreditCardId(
            cardName = draft.creditCardName,
            cards = availableCards
        )
        val paymentMethod = resolvePaymentMethod(
            raw = draft.paymentMethod,
            hasResolvedCreditCard = resolvedCardId != null
        )
        val txType = if (draft.type.equals("INCOME", ignoreCase = true)) {
            TransactionType.INCOME
        } else {
            TransactionType.EXPENSE
        }
        val date = runCatching { LocalDate.parse(draft.dateIso) }.getOrElse { DateTimeUtils.todayLocalDate() }
        val occurredAt = DateTimeUtils.localDateTimeToEpoch(date, LocalTime.of(12, 0))
        val status = resolveFinancialStatus(draft.status)
        val settledAt = if (status == FinancialStatus.SETTLED) occurredAt else null
        val dueAt = if (status != FinancialStatus.SETTLED) occurredAt else null

        return repository.saveTransaction(
            type = txType,
            description = cleanDesc,
            amountCents = draft.amountCents,
            categoryId = resolvedCategoryId,
            status = status,
            paymentMethod = paymentMethod,
            occurredAt = occurredAt,
            dueAt = dueAt,
            settledAt = settledAt,
            creditCardId = if (paymentMethod == PaymentMethod.CREDIT_CARD) resolvedCardId else null,
            notes = draft.notes.trim()
        )
    }

    suspend fun applySmartInputPlan(plan: SmartInputPlan): AiApplyPlanSummary {
        val categories = repository.observeCategories().first()
        val cards = repository.observeCardsWithStatements().first().map { it.card }

        var savedTasks = 0
        var savedAppointments = 0
        var savedEvents = 0
        var savedTransactions = 0
        var failedCount = 0

        plan.tasks.filter { it.selected && it.title.isNotBlank() }.forEach { taskDraft ->
            createTask(taskDraft, categories)
                .onSuccess { savedTasks++ }
                .onFailure { failedCount++ }
        }
        plan.appointments.filter { it.selected && it.title.isNotBlank() }.forEach { apptDraft ->
            createAppointment(apptDraft, categories)
                .onSuccess { savedAppointments++ }
                .onFailure { failedCount++ }
        }
        plan.events.filter { it.selected && it.name.isNotBlank() }.forEach { eventDraft ->
            createEvent(eventDraft, categories)
                .onSuccess { savedEvents++ }
                .onFailure { failedCount++ }
        }
        plan.transactions.filter { it.selected && it.description.isNotBlank() && it.amountCents > 0L }.forEach { txDraft ->
            createTransaction(txDraft, categories, cards)
                .onSuccess { savedTransactions++ }
                .onFailure { failedCount++ }
        }

        return AiApplyPlanSummary(
            savedTasks = savedTasks,
            savedAppointments = savedAppointments,
            savedEvents = savedEvents,
            savedTransactions = savedTransactions,
            failedCount = failedCount
        )
    }

    private suspend fun enrichEventCoversIfNeeded(
        plan: SmartInputPlan,
        fetchCoverSuggestions: Boolean
    ): SmartInputPlan {
        if (!fetchCoverSuggestions || plan.events.isEmpty()) return plan
        return withContext(Dispatchers.IO) {
            val enrichedEvents = plan.events.map { ev ->
                if (!ev.suggestedCoverUri.isNullOrBlank()) {
                    ev
                } else {
                    val query = ev.imageKeywords.ifBlank { ev.name }
                    val url = runCatching { GeminiSmartInputEngine.searchWikimediaCoverUrl(query) }.getOrNull()
                    ev.copy(suggestedCoverUri = url)
                }
            }
            plan.copy(events = enrichedEvents)
        }
    }

    companion object {
        fun buildSafePromptContext(categories: List<CategoryEntity>, cards: List<CreditCardEntity>): AiPromptContext =
            NexusAiDomainMatcher.buildSafePromptContext(categories, cards)

        fun resolveCategoryId(categoryName: String, preferredScope: CategoryScope, categories: List<CategoryEntity>): String? =
            NexusAiDomainMatcher.resolveCategoryId(categoryName, preferredScope, categories)

        fun resolveCreditCardId(cardName: String, cards: List<CreditCardEntity>): String? =
            NexusAiDomainMatcher.resolveCreditCardId(cardName, cards)

        fun resolvePaymentMethod(raw: String, hasResolvedCreditCard: Boolean): PaymentMethod =
            NexusAiDomainMatcher.resolvePaymentMethod(raw, hasResolvedCreditCard)

        fun resolveFinancialStatus(raw: String): FinancialStatus =
            NexusAiDomainMatcher.resolveFinancialStatus(raw)

        internal fun parseHhMm(raw: String): LocalTime? =
            NexusAiDomainMatcher.parseHhMm(raw)
    }
}
