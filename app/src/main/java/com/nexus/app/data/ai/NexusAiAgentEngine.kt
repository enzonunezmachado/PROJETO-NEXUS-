package com.nexus.app.data.ai

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.data.wellness.NotyrWellnessDomain
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.DateRange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import java.text.Normalizer
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Motor agêntico unificado em Modo Híbrido do NOTYR IA.
 *
 * Regras de segurança garantidas:
 * 1. Lançamentos futuros ou em planos em lote recebem status PLANNED ("Previsto")
 *    e vêm desmarcados por padrão no card de revisão para não poluir o saldo do mês atual.
 * 2. Ações diretas em tarefas (concluir / adiar) só executam de imediato quando há
 *    EXATAMENTE 1 correspondência clara; havendo ambiguidade, lista opções clicáveis no chat.
 * 3. Toda ação direta (concluir, adiar, criar tarefa simples, atualizar memória) retorna
 *    metadados completos para o botão persistente "Desfazer" dentro do próprio card da bolha.
 * 4. Memória pessoal ("lembra que eu...") é sempre atualizada de forma incremental (append),
 *    sem sobrescrever o conteúdo anterior, com opção real de desfazer.
 * 5. Sem internet ou sem chave Gemini, cai automaticamente no modo offline com selo discreto.
 */
internal class NexusAiAgentEngine(
    private val service: NexusAiService,
    private val repository: NexusRepository,
    private val queryTools: NexusAiQueryTools,
    private val queryClient: NexusGeminiQueryClient
) {
    suspend fun runTurn(
        userText: String,
        session: AiChatSession,
        safePromptContext: AiPromptContext? = null,
        image: AiInlineImage? = null,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiChatMessage {
        val cleanText = userText.trim()
        val hasImage = image != null && image.base64Data.isNotBlank()
        if (cleanText.isEmpty() && !hasImage) {
            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Digite uma mensagem, fale por voz ou anexe um print para eu ajudar."
            )
        }

        val today = now.toLocalDate()
        val normalized = normalize(cleanText)

        // 1. Memória Pessoal Incremental ("lembra que eu...")
        if (!hasImage) {
            extractMemoryFact(cleanText, normalized)?.let { fact ->
                return handleIncrementalMemoryAppend(fact)
            }
        }

        // 2. Ação Direta do Modo Híbrido: Concluir ou Adiar Tarefa (somente se 1 match claro)
        if (!hasImage && !looksLikeMultiItemText(cleanText)) {
            detectDirectTaskCommand(cleanText, normalized)?.let { (kind, query) ->
                return handleDirectTaskCommand(kind = kind, rawQuery = query, today = today)
            }
        }

        // 3. Materializar a conversa atual (ex: roteiro de viagem) em plano estruturado
        if (!hasImage && session.messages.isNotEmpty() && isMaterializeConversationIntent(normalized)) {
            return materializeConversationPlan(
                session = session,
                safePromptContext = safePromptContext,
                instructionOverride = cleanText,
                now = now
            )
        }

        // 4. Entrada de criação direta ou leitura de print/comprovante -> SmartInputPlan
        val isExplicitCreate = hasImage || isDirectCreationIntent(cleanText, normalized)
        if (isExplicitCreate) {
            return handleCreationOrImageTurn(
                cleanText = cleanText,
                safePromptContext = safePromptContext,
                image = image,
                now = now
            )
        }

        // 5. Chat Agêntico Conversacional (brainstorming, planejamento, consultas com tools)
        return handleConversationalTurn(
            cleanText = cleanText,
            session = session,
            safePromptContext = safePromptContext,
            image = image,
            now = now
        )
    }

    suspend fun materializeConversationPlan(
        session: AiChatSession,
        safePromptContext: AiPromptContext? = null,
        instructionOverride: String? = null,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): AiChatMessage {
        val today = now.toLocalDate()
        val recentTranscript = session.messages
            .takeLast(14)
            .filter { it.text.isNotBlank() }
            .joinToString("\n") { msg ->
                val who = if (msg.role == AiChatRole.USER) "Enzo" else "Assistente"
                "$who: ${msg.text.trim().take(900)}"
            }

        if (recentTranscript.isBlank() && session.rollingSummary.isBlank()) {
            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Converse comigo primeiro sobre o roteiro ou plano que deseja montar e depois toque em \"Transformar conversa em plano\"."
            )
        }

        val synthesisPrompt = buildString {
            appendLine("Converta o planejamento abaixo em itens concretos para salvar no NOTYR (eventos com local e checklist, compromissos com horário, tarefas com subtarefas e estimativas financeiras com status PLANNED).")
            appendLine("Regras importantes:")
            appendLine("- Desmembre cada dia, restaurante, passeio ou reserva em eventos ou compromissos com data e horário coerentes.")
            appendLine("- Crie tarefas práticas de preparação (ex.: reservas, malas, documentos) com subtarefas.")
            appendLine("- Qualquer custo estimado ou gasto futuro deve vir com status \"PLANNED\" (Previsto).")
            if (!instructionOverride.isNullOrBlank()) {
                appendLine("- Instrução adicional do usuário: $instructionOverride")
            }
            if (session.rollingSummary.isNotBlank()) {
                appendLine()
                appendLine("Resumo anterior da conversa:")
                appendLine(session.rollingSummary.trim())
            }
            appendLine()
            appendLine("Trecho recente da conversa:")
            appendLine(recentTranscript)
        }

        val outcome = service.analyzeSmartInput(
            prompt = synthesisPrompt,
            forceOffline = false,
            contextOverride = safePromptContext,
            fetchCoverSuggestions = true,
            now = now
        )

        return when (outcome) {
            is AiAnalysisOutcome.Success -> {
                val safePlan = applyPlannedFinanceSafety(
                    plan = outcome.plan,
                    today = today,
                    forcePlannedBatch = true
                )
                if (safePlan.isEmpty) {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Ainda não encontrei itens concretos (datas, tarefas ou locais) nessa conversa. Me diga as datas ou o que quer agendar que eu monto o plano na hora.",
                        isOfflineFallback = safePlan.source == SmartPlanSource.OFFLINE_FALLBACK,
                        modelUsed = safePlan.modelUsed
                    )
                } else {
                    val isOffline = safePlan.source == SmartPlanSource.OFFLINE_FALLBACK
                    val plannedCount = safePlan.transactions.count { !it.selected }
                    val extraNote = if (plannedCount > 0) {
                        " Os $plannedCount lançamento(s) previsto(s) vieram desmarcados por padrão para proteger seu saldo atual."
                    } else {
                        ""
                    }
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Montei o plano completo da conversa abaixo. Revise, marque/desmarque o que quiser e confirme em 1 toque.$extraNote",
                        isOfflineFallback = isOffline,
                        modelUsed = safePlan.modelUsed,
                        plan = SerializableSmartPlan.from(safePlan)
                    )
                }
            }
            is AiAnalysisOutcome.Failure -> {
                val offlinePlan = applyPlannedFinanceSafety(
                    plan = GeminiSmartInputEngine.parseOfflineFallback(
                        prompt = recentTranscript.take(1500),
                        today = today,
                        context = safePromptContext ?: service.buildSafePromptContext()
                    ),
                    today = today,
                    forcePlannedBatch = true
                )
                if (!offlinePlan.isEmpty) {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Sem conexão com o Gemini agora, mas estruturei um plano inicial no modo offline. Revise antes de salvar.",
                        isOfflineFallback = true,
                        plan = SerializableSmartPlan.from(offlinePlan)
                    )
                } else {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Não consegui gerar o plano online agora (${outcome.error.userMessage}). Tente novamente quando a conexão voltar ou me envie os itens em linhas curtas para estruturar offline.",
                        isOfflineFallback = true
                    )
                }
            }
        }
    }

    suspend fun executeDirectTaskChoice(
        choice: AiChatTaskChoice,
        today: LocalDate = DateTimeUtils.todayLocalDate()
    ): AiChatMessage {
        val allTasks = repository.observeTasksWithDetails().first()
        val match = allTasks.firstOrNull { it.task.id == choice.taskId }
            ?: return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Não encontrei mais a tarefa \"${choice.title}\". Ela pode ter sido removida."
            )
        return executeDirectTaskMutation(choice.actionKind, match, today)
    }

    suspend fun undoExecutedAction(action: AiChatExecutedAction): Result<String> {
        if (action.undone) {
            return Result.success("Ação já estava desfeita.")
        }
        return when (action.actionKind) {
            AiChatActionKind.COMPLETE_TASK -> {
                val taskId = action.taskId ?: return Result.failure(IllegalStateException("ID da tarefa ausente."))
                val previousStatus = action.previousStatusName
                    ?.let { runCatching { TaskStatus.valueOf(it) }.getOrNull() }
                    ?: TaskStatus.NOT_STARTED
                repository.updateTaskStatus(taskId, previousStatus)
                    .map { "Tarefa \"${action.taskTitle.orEmpty()}\" restaurada para ${previousStatus.label}." }
            }
            AiChatActionKind.POSTPONE_TASK_TOMORROW -> {
                val taskId = action.taskId ?: return Result.failure(IllegalStateException("ID da tarefa ausente."))
                val details = repository.observeTasksWithDetails().first().firstOrNull { it.task.id == taskId }
                    ?: return Result.failure(IllegalStateException("Tarefa não encontrada para restaurar data."))
                val task = details.task
                repository.saveTask(
                    id = task.id,
                    title = task.title,
                    description = task.description,
                    projectId = task.projectId,
                    categoryId = task.categoryId,
                    eventId = task.eventId,
                    goalId = task.goalId,
                    priority = task.priority,
                    status = task.status,
                    dueAt = action.previousDueAt,
                    hasDueTime = action.previousHasDueTime,
                    notes = task.notes,
                    subtaskDrafts = null,
                    reminderMinutesBefore = task.reminderMinutesBefore
                ).map { "Data original da tarefa \"${task.title}\" restaurada." }
            }
            AiChatActionKind.CREATE_TASK -> {
                val taskId = action.taskId ?: return Result.failure(IllegalStateException("ID da tarefa ausente."))
                repository.deleteTask(taskId)
                    .map { "Tarefa \"${action.taskTitle.orEmpty()}\" removida." }
            }
            AiChatActionKind.MEMORY_APPEND -> {
                val current = service.getPersonalMemory()
                val restoredContent = action.previousMemoryContent ?: current.content
                service.savePersonalMemory(current.copy(content = restoredContent))
                Result.success("Alteração na memória pessoal desfeita.")
            }
        }
    }

    private suspend fun handleCreationOrImageTurn(
        cleanText: String,
        safePromptContext: AiPromptContext?,
        image: AiInlineImage?,
        now: ZonedDateTime
    ): AiChatMessage {
        val today = now.toLocalDate()
        val hasImage = image != null && image.base64Data.isNotBlank()
        val outcome = service.analyzeSmartInput(
            prompt = cleanText,
            forceOffline = false,
            contextOverride = safePromptContext,
            fetchCoverSuggestions = true,
            now = now,
            image = image
        )

        return when (outcome) {
            is AiAnalysisOutcome.Success -> {
                val rawPlan = outcome.plan
                val isOffline = rawPlan.source == SmartPlanSource.OFFLINE_FALLBACK

                // Modo Híbrido: tarefa simples única (sem imagem, sem subtarefas, sem finanças/eventos)
                // executa direto no Room com cartão persistente + botão Desfazer.
                val isSingleSimpleTask = !hasImage &&
                    rawPlan.tasks.size == 1 &&
                    rawPlan.appointments.isEmpty() &&
                    rawPlan.events.isEmpty() &&
                    rawPlan.transactions.isEmpty() &&
                    rawPlan.tasks.first().subtasks.isEmpty()

                if (isSingleSimpleTask) {
                    val draft = rawPlan.tasks.first()
                    val created = service.createTask(draft)
                    val savedId = created.getOrNull()
                    if (savedId != null) {
                        val dueLabel = buildString {
                            draft.dueDateIso?.let { iso ->
                                runCatching { LocalDate.parse(iso) }.getOrNull()?.let { date ->
                                    append(DateTimeUtils.formatDayMonth(date))
                                }
                            }
                            draft.dueTime?.takeIf { it.isNotBlank() }?.let { t ->
                                if (isNotEmpty()) append(" às ")
                                append(t)
                            }
                        }.ifBlank { "Sem prazo definido" }
                        return AiChatMessage(
                            role = AiChatRole.ASSISTANT,
                            text = "Pronto, criei a tarefa direto no seu NOTYR. Se quiser ajustar ou remover, é só tocar em Desfazer.",
                            isOfflineFallback = isOffline,
                            modelUsed = rawPlan.modelUsed,
                            executedAction = AiChatExecutedAction(
                                actionKind = AiChatActionKind.CREATE_TASK,
                                summaryLabel = "Tarefa criada",
                                detailLabel = "${draft.title} · $dueLabel",
                                taskId = savedId,
                                taskTitle = draft.title
                            )
                        )
                    }
                }

                val safePlan = applyPlannedFinanceSafety(
                    plan = rawPlan,
                    today = today,
                    forcePlannedBatch = false
                )
                if (safePlan.isEmpty) {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = if (hasImage) {
                            "Analisei a imagem, mas não encontrei um gasto, evento ou tarefa claro para cadastrar. Me diga em uma frase o que quer salvar dela."
                        } else {
                            "Não consegui extrair um item estruturado disso. Pode me passar mais um detalhe (ex.: data, horário ou valor)?"
                        },
                        isOfflineFallback = isOffline,
                        modelUsed = safePlan.modelUsed
                    )
                } else {
                    val summaryLabel = buildPlanIntroMessage(safePlan, hasImage)
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = summaryLabel,
                        isOfflineFallback = isOffline,
                        modelUsed = safePlan.modelUsed,
                        plan = SerializableSmartPlan.from(safePlan)
                    )
                }
            }
            is AiAnalysisOutcome.Failure -> {
                if (cleanText.isNotEmpty()) {
                    val offlinePlan = applyPlannedFinanceSafety(
                        plan = GeminiSmartInputEngine.parseOfflineFallback(
                            prompt = cleanText,
                            today = today,
                            context = safePromptContext ?: service.buildSafePromptContext()
                        ),
                        today = today,
                        forcePlannedBatch = false
                    )
                    if (!offlinePlan.isEmpty) {
                        return AiChatMessage(
                            role = AiChatRole.ASSISTANT,
                            text = "Estruturei no modo offline (${outcome.error.userMessage}). Revise e confirme abaixo.",
                            isOfflineFallback = true,
                            plan = SerializableSmartPlan.from(offlinePlan)
                        )
                    }
                }
                AiChatMessage(
                    role = AiChatRole.ASSISTANT,
                    text = outcome.error.userMessage,
                    isOfflineFallback = true
                )
            }
        }
    }

    private suspend fun handleConversationalTurn(
        cleanText: String,
        session: AiChatSession,
        safePromptContext: AiPromptContext?,
        image: AiInlineImage?,
        now: ZonedDateTime
    ): AiChatMessage {
        val savedKey = service.getRawApiKeyOrEmpty()
        if (savedKey.isBlank()) {
            return buildOfflineChatFallback(
                cleanText = cleanText,
                safePromptContext = safePromptContext,
                today = now.toLocalDate(),
                reasonHint = "Sem chave Gemini configurada"
            )
        }

        val discretionConfig = service.getDiscretionConfig()
        val memoryText = service.getPersonalMemory().effectiveContentForPrompt()
        val recentHistory = NexusAiChatStore.buildRecentHistoryForModel(session)

        return try {
            val answer = service.runWithAutoModelRecovery(savedKey) { resolvedModelId ->
                queryClient.answerAgentConversation(
                    userMessage = cleanText,
                    recentHistory = recentHistory,
                    rollingSummary = session.rollingSummary,
                    apiKey = savedKey,
                    modelId = resolvedModelId,
                    toolsExecutor = queryTools,
                    discretionConfig = discretionConfig,
                    personalMemoryText = memoryText,
                    image = image,
                    now = now
                )
            }
            AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = answer.answerText,
                isOfflineFallback = false,
                modelUsed = answer.modelUsed,
                toolBadges = answer.executedTools.map {
                    AiChatToolBadge(toolName = it.toolName, summaryLabel = it.summaryLabel)
                }
            )
        } catch (err: Throwable) {
            val mapped = service.classifyError(err)
            val shouldFallbackOffline = mapped.kind == AiErrorKind.NO_INTERNET ||
                mapped.kind == AiErrorKind.TIMEOUT ||
                mapped.kind == AiErrorKind.SERVER_ERROR ||
                mapped.kind == AiErrorKind.QUOTA_EXCEEDED
            if (shouldFallbackOffline) {
                buildOfflineChatFallback(
                    cleanText = cleanText,
                    safePromptContext = safePromptContext,
                    today = now.toLocalDate(),
                    reasonHint = mapped.userMessage
                )
            } else {
                AiChatMessage(
                    role = AiChatRole.ASSISTANT,
                    text = mapped.userMessage,
                    isOfflineFallback = false
                )
            }
        }
    }

    private suspend fun handleIncrementalMemoryAppend(fact: String): AiChatMessage {
        val cleanFact = fact.trim().trimEnd('.', ';').trim()
        if (cleanFact.length < 3) {
            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Me diga o que você quer que eu lembre (ex.: \"Lembra que eu prefiro treinar às 7h\")."
            )
        }
        val current = service.getPersonalMemory()
        val previousContent = current.content
        val normalizedFact = normalize(cleanFact)
        val existingLines = previousContent.lines().map { it.trim() }
        val alreadyExists = existingLines.any { normalize(it.removePrefix("-").trim()) == normalizedFact }

        if (alreadyExists) {
            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Isso já estava salvo na sua Memória Pessoal: \"$cleanFact\"."
            )
        }

        val updatedContent = buildString {
            if (previousContent.isNotBlank()) {
                append(previousContent.trimEnd())
                append("\n")
            }
            append("- ")
            append(cleanFact)
        }
        service.savePersonalMemory(current.copy(enabled = true, content = updatedContent))
        return AiChatMessage(
            role = AiChatRole.ASSISTANT,
            text = "Anotei na sua Memória Pessoal de forma incremental, sem mexer no resto das suas preferências.",
            executedAction = AiChatExecutedAction(
                actionKind = AiChatActionKind.MEMORY_APPEND,
                summaryLabel = "Memória pessoal atualizada",
                detailLabel = "+ $cleanFact",
                previousMemoryContent = previousContent,
                addedMemoryLine = cleanFact
            )
        )
    }

    private suspend fun handleDirectTaskCommand(
        kind: AiChatActionKind,
        rawQuery: String,
        today: LocalDate
    ): AiChatMessage {
        val cleanQuery = rawQuery.trim()
        val openTasks = repository.observeTasksWithDetails().first()
            .filter { !it.task.status.isTerminal }

        if (openTasks.isEmpty()) {
            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Você não tem tarefas abertas no momento."
            )
        }

        val matches = findMatchingOpenTasks(cleanQuery, openTasks)
        return when {
            matches.isEmpty() -> {
                AiChatMessage(
                    role = AiChatRole.ASSISTANT,
                    text = "Não encontrei nenhuma tarefa aberta parecida com \"$cleanQuery\". Confira o nome ou me diga qual tarefa deseja atualizar."
                )
            }
            matches.size == 1 -> {
                executeDirectTaskMutation(kind, matches.first(), today)
            }
            else -> {
                val verb = if (kind == AiChatActionKind.COMPLETE_TASK) "concluir" else "adiar para amanhã"
                val choices = matches.take(5).map { details ->
                    val dueText = details.task.dueAt?.let { due ->
                        val date = DateTimeUtils.toLocalDate(due)
                        val base = DateTimeUtils.formatDayMonth(date)
                        if (details.task.hasDueTime) "$base · ${DateTimeUtils.formatTime(due)}" else base
                    } ?: "Sem prazo"
                    AiChatTaskChoice(
                        taskId = details.task.id,
                        title = details.task.title,
                        subtitle = "$dueText · ${details.task.priority.label}",
                        actionKind = kind
                    )
                }
                AiChatMessage(
                    role = AiChatRole.ASSISTANT,
                    text = "Encontrei ${matches.size} tarefas parecidas. Toque em qual você quer $verb:",
                    disambiguationChoices = choices
                )
            }
        }
    }

    private suspend fun executeDirectTaskMutation(
        kind: AiChatActionKind,
        details: TaskWithDetails,
        today: LocalDate
    ): AiChatMessage {
        val task = details.task
        return when (kind) {
            AiChatActionKind.COMPLETE_TASK -> {
                val res = repository.updateTaskStatus(task.id, TaskStatus.COMPLETED)
                if (res.isSuccess) {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Feito! Marquei a tarefa como concluída no NOTYR.",
                        executedAction = AiChatExecutedAction(
                            actionKind = AiChatActionKind.COMPLETE_TASK,
                            summaryLabel = "Tarefa concluída",
                            detailLabel = task.title,
                            taskId = task.id,
                            taskTitle = task.title,
                            previousStatusName = task.status.name
                        )
                    )
                } else {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Não consegui concluir \"${task.title}\" agora."
                    )
                }
            }
            AiChatActionKind.POSTPONE_TASK_TOMORROW -> {
                val res = repository.postponeTaskToTomorrow(task.id)
                if (res.isSuccess) {
                    val tomorrowLabel = DateTimeUtils.formatDayMonth(today.plusDays(1))
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Adiada! Joguei a tarefa para amanhã ($tomorrowLabel).",
                        executedAction = AiChatExecutedAction(
                            actionKind = AiChatActionKind.POSTPONE_TASK_TOMORROW,
                            summaryLabel = "Tarefa adiada para amanhã",
                            detailLabel = "${task.title} · novo prazo $tomorrowLabel",
                            taskId = task.id,
                            taskTitle = task.title,
                            previousDueAt = task.dueAt,
                            previousHasDueTime = task.hasDueTime
                        )
                    )
                } else {
                    AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = "Não consegui adiar \"${task.title}\" agora."
                    )
                }
            }
            else -> AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Ação não suportada diretamente."
            )
        }
    }

    /**
     * Fallback offline completo:
     * - Se parecer consulta sobre agenda, tarefas, finanças ou CRM -> lê Room/CRM localmente e responde.
     * - Se parecer item para criar -> roda GeminiSmartInputEngine.parseOfflineFallback e devolve card revisável.
     */
    private suspend fun buildOfflineChatFallback(
        cleanText: String,
        safePromptContext: AiPromptContext?,
        today: LocalDate,
        reasonHint: String
    ): AiChatMessage {
        val norm = normalize(cleanText)
        val badges = mutableListOf<AiChatToolBadge>()

        val asksFinance = norm.containsAny("gast", "financ", "saldo", "despes", "receit", "pagar", "fatura", "dinheiro")
        val asksAgenda = norm.containsAny("agenda", "hoje", "amanha", "evento", "compromisso", "horario", "livre", "semana", "meu dia")
        val asksTasks = norm.containsAny("tarefa", "pendente", "atrasad", "fazer", "checklist", "meu dia")
        val asksCrm = norm.containsAny("crm", "lead", "cliente", "follow", "prospect")
        val asksWellness = norm.containsAny("treino", "academia", "exercicio", "habito", "streak", "meu dia")

        if (asksFinance || asksAgenda || asksTasks || asksCrm || asksWellness) {
            val sections = mutableListOf<String>()

            if (asksTasks) {
                val nowEpoch = DateTimeUtils.nowEpochMillis()
                val open = repository.observeTasksWithDetails().first().filter { !it.task.status.isTerminal }
                val overdue = open.count { AgendaEngine.isTaskOverdue(it.task, nowEpoch, today) }
                val dueToday = open.filter { details ->
                    val d = details.task.dueAt?.let { DateTimeUtils.toLocalDate(it) }
                    d == today
                }
                badges.add(AiChatToolBadge(NexusAiQueryTools.TOOL_TAREFAS_FILTRO, "Tarefas locais · ${open.size}"))
                sections.add(buildString {
                    appendLine("Tarefas abertas: ${open.size} ($overdue atrasada(s), ${dueToday.size} para hoje)")
                    open.sortedBy { it.task.dueAt ?: Long.MAX_VALUE }.take(5).forEach { d ->
                        val dueStr = d.task.dueAt?.let { DateTimeUtils.formatDayMonth(DateTimeUtils.toLocalDate(it)) } ?: "sem prazo"
                        appendLine("• ${d.task.title} ($dueStr)")
                    }
                }.trim())
            }

            if (asksAgenda) {
                val range = DateRange(today, today.plusDays(1))
                val items = repository.observeAgendaOccurrences(
                    filtersFlow = flowOf(AgendaFilters(showPaid = false)),
                    windowFlow = flowOf(range)
                ).first()
                    .filter { it.occurrenceDate in range }
                    .sortedBy { it.sortEpochMillis }
                badges.add(AiChatToolBadge(NexusAiQueryTools.TOOL_AGENDA_PERIODO, "Agenda local · ${items.size} item(ns)"))
                sections.add(buildString {
                    appendLine("Agenda (hoje e amanhã): ${items.size} item(ns)")
                    items.take(6).forEach { occ ->
                        val day = DateTimeUtils.formatDayMonth(occ.occurrenceDate)
                        val time = if (occ.isAllDay) "dia todo" else DateTimeUtils.formatTime(occ.sortEpochMillis)
                        appendLine("• [$day $time] ${occ.title}")
                    }
                }.trim())
            }

            if (asksFinance) {
                val startMonth = today.withDayOfMonth(1)
                val allTx = repository.observeTransactionsWithDetails().first()
                    .filter { it.transaction.status != FinancialStatus.CANCELLED }
                val monthTx = allTx.filter {
                    val d = DateTimeUtils.toLocalDate(it.transaction.occurredAt)
                    !d.isBefore(startMonth) && !d.isAfter(today)
                }
                val settledExp = monthTx.filter {
                    it.transaction.type == TransactionType.EXPENSE && it.transaction.status == FinancialStatus.SETTLED
                }.sumOf { it.transaction.amountCents }
                val settledInc = monthTx.filter {
                    it.transaction.type == TransactionType.INCOME && it.transaction.status == FinancialStatus.SETTLED
                }.sumOf { it.transaction.amountCents }
                val plannedExp = allTx.filter {
                    it.transaction.type == TransactionType.EXPENSE && it.transaction.status == FinancialStatus.PLANNED
                }.sumOf { it.transaction.amountCents }

                badges.add(AiChatToolBadge(NexusAiQueryTools.TOOL_RESUMO_FINANCEIRO, "Financeiro local · ${monthTx.size} lanç."))
                sections.add(buildString {
                    appendLine("Financeiro do mês (realizado até hoje):")
                    appendLine("• Receitas: ${DateTimeUtils.formatBrl(settledInc)}")
                    appendLine("• Despesas: ${DateTimeUtils.formatBrl(settledExp)}")
                    appendLine("• Saldo do mês: ${DateTimeUtils.formatBrl(settledInc - settledExp)}")
                    if (plannedExp > 0L) {
                        appendLine("• Previsto/futuro separado: ${DateTimeUtils.formatBrl(plannedExp)}")
                    }
                }.trim())
            }

            if (asksCrm) {
                val activeLeads = NotyrCrmStore.state.value.leads.filter {
                    !it.status.equals("Fechado", ignoreCase = true) && !it.status.equals("Perdido", ignoreCase = true)
                }
                badges.add(AiChatToolBadge(NexusAiQueryTools.TOOL_CRM_LEADS, "CRM local · ${activeLeads.size} ativo(s)"))
                sections.add(buildString {
                    appendLine("CRM ativo: ${activeLeads.size} lead(s)")
                    activeLeads.take(5).forEach { lead ->
                        val next = lead.nextStep.ifBlank { lead.status }
                        appendLine("• ${lead.name} (${lead.company.ifBlank { "Sem empresa" }}) — $next")
                    }
                }.trim())
            }

            if (asksWellness) {
                val wellness = NotyrWellnessStore.state.value
                val todayWorkout = NotyrWellnessDomain.resolveTodayWorkoutView(wellness, today)
                val scheduledHabits = wellness.habits.filter { NotyrWellnessDomain.isHabitScheduledOn(it, today) }
                val pendingHabits = scheduledHabits.filterNot { NotyrWellnessDomain.isHabitCompletedOn(it, today) }
                val workoutLabel = when {
                    todayWorkout.scheduledPlan.isRestDay -> "Dia de descanso"
                    todayWorkout.isScheduledCompletedToday -> "${todayWorkout.scheduledPlan.title} (concluído)"
                    todayWorkout.isScheduledPostponedToday -> "${todayWorkout.scheduledPlan.title} (adiado p/ amanhã)"
                    else -> "${todayWorkout.scheduledPlan.title} · ${todayWorkout.scheduledPlan.muscleGroup} (pendente)"
                }
                badges.add(AiChatToolBadge(NexusAiQueryTools.TOOL_TREINO_HABITOS, "Treino & Hábitos · ${pendingHabits.size} pend."))
                sections.add(buildString {
                    appendLine("Treino de hoje: $workoutLabel")
                    if (todayWorkout.pendingCarriedOver.isNotEmpty()) {
                        appendLine("• Treino(s) adiado(s) pendente(s): ${todayWorkout.pendingCarriedOver.joinToString { it.title }}")
                    }
                    appendLine("Hábitos pendentes hoje (${pendingHabits.size}/${scheduledHabits.size}):")
                    if (pendingHabits.isEmpty()) {
                        appendLine("• Todos os hábitos de hoje concluídos!")
                    } else {
                        pendingHabits.take(5).forEach { h -> appendLine("• ${h.title}") }
                    }
                }.trim())
            }

            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = sections.joinToString("\n\n"),
                isOfflineFallback = true,
                toolBadges = badges
            )
        }

        // Caso contrário, tenta estruturar via parser offline local
        val offlinePlan = applyPlannedFinanceSafety(
            plan = GeminiSmartInputEngine.parseOfflineFallback(
                prompt = cleanText,
                today = today,
                context = safePromptContext ?: service.buildSafePromptContext()
            ),
            today = today,
            forcePlannedBatch = false
        )
        if (!offlinePlan.isEmpty) {
            return AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Modo offline ativo. Estruturei localmente para você revisar antes de salvar:",
                isOfflineFallback = true,
                plan = SerializableSmartPlan.from(offlinePlan)
            )
        }

        return AiChatMessage(
            role = AiChatRole.ASSISTANT,
            text = "Estou em modo offline ($reasonHint). Consigo responder resumos locais da sua agenda, tarefas, finanças e CRM, concluir/adiar tarefas ou estruturar itens curtos como \"Tarefa: ...\" ou \"Gasto: R$ 50 ...\".",
            isOfflineFallback = true
        )
    }

    private fun buildPlanIntroMessage(plan: SmartInputPlan, hasImage: Boolean): String {
        val total = plan.tasks.size + plan.appointments.size + plan.events.size + plan.transactions.size
        val uncheckedPlanned = plan.transactions.count { !it.selected }
        val base = when {
            hasImage -> "Li a imagem e estruturei $total item(ns) abaixo. Revise e confirme em 1 toque:"
            total > 1 -> "Estruturei um plano com $total itens abaixo. Revise o que deseja salvar:"
            plan.transactions.isNotEmpty() -> "Preparei o lançamento financeiro abaixo para sua confirmação:"
            plan.events.isNotEmpty() -> "Preparei o evento abaixo para você revisar e salvar:"
            plan.appointments.isNotEmpty() -> "Preparei o compromisso abaixo para você revisar e salvar:"
            else -> "Preparei os detalhes abaixo para você confirmar:"
        }
        return if (uncheckedPlanned > 0) {
            "$base\n($uncheckedPlanned lançamento(s) previsto(s) vieram desmarcados por padrão para não alterar o saldo atual.)"
        } else {
            base
        }
    }

    companion object {
        /**
         * Regra #1 do Enzo:
         * Em planos em lote / viagem OU lançamentos com data futura (> hoje), força status PLANNED ("Previsto")
         * e deixa desmarcado por padrão no card de revisão para nunca bagunçar saldo/gastos do mês atual.
         */
        internal fun applyPlannedFinanceSafety(
            plan: SmartInputPlan,
            today: LocalDate,
            forcePlannedBatch: Boolean = false
        ): SmartInputPlan {
            if (plan.transactions.isEmpty()) return plan
            val totalItems = plan.tasks.size + plan.appointments.size + plan.events.size + plan.transactions.size
            val isBatchPlan = forcePlannedBatch || totalItems > 1

            var markedAnyPlannedUnchecked = false
            val adjustedTransactions = plan.transactions.map { tx ->
                val txDate = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull()
                val isFutureDate = txDate != null && txDate.isAfter(today)
                val alreadyPlanned = tx.status.equals("PLANNED", ignoreCase = true) ||
                    tx.status.equals("PREVISTO", ignoreCase = true)

                if (isBatchPlan || isFutureDate || alreadyPlanned) {
                    markedAnyPlannedUnchecked = true
                    tx.copy(
                        status = FinancialStatus.PLANNED.name,
                        selected = false
                    )
                } else {
                    tx
                }
            }

            val safetyNotice = if (markedAnyPlannedUnchecked) {
                val baseNotice = plan.notice?.trim().orEmpty()
                val note = "Lançamentos futuros/previstos marcados como \"Previsto\" e desmarcados por padrão para proteger o saldo do mês atual."
                if (baseNotice.isBlank()) note else "$baseNotice · $note"
            } else {
                plan.notice
            }

            return plan.copy(
                transactions = adjustedTransactions,
                notice = safetyNotice
            )
        }

        internal fun extractMemoryFact(rawText: String, normalized: String): String? {
            val prefixes = listOf(
                "lembra que ",
                "lembre que ",
                "lembra de que ",
                "nao esquece que ",
                "nao esqueca que ",
                "salva na memoria que ",
                "salva na memoria: ",
                "salva na minha memoria que ",
                "guarda na memoria que ",
                "guarda na minha memoria que ",
                "anota na memoria que ",
                "memoriza que ",
                "a partir de agora lembra que "
            )
            for (prefix in prefixes) {
                if (normalized.startsWith(prefix)) {
                    val idx = rawText.length - (normalized.length - prefix.length)
                    val extracted = rawText.substring(idx.coerceIn(0, rawText.length)).trim()
                    if (extracted.isNotEmpty()) return extracted
                }
            }
            return null
        }

        internal fun detectDirectTaskCommand(
            rawText: String,
            normalized: String
        ): Pair<AiChatActionKind, String>? {
            // Ignora perguntas ("quais tarefas concluir?", "como concluir...")
            if (rawText.trimEnd().endsWith("?")) return null
            if (normalized.startsWith("quais ") || normalized.startsWith("qual ") || normalized.startsWith("como ")) {
                return null
            }

            val postponeRegex = Regex(
                """^(?:adia|adiar|joga|jogar|passa|passar|empurra|empurrar)\s+(?:a\s+tarefa\s+|tarefa\s+)?(.+?)\s+(?:para|pra)\s+amanha$"""
            )
            postponeRegex.find(normalized)?.let { match ->
                val target = match.groupValues[1].trim()
                if (target.length >= 2) return AiChatActionKind.POSTPONE_TASK_TOMORROW to target
            }

            val completePrefixes = listOf(
                Regex("""^(?:conclui|concluir|conclui ai|finaliza|finalizar|terminei|terminar|feito)\s*:?\s*(?:a\s+tarefa\s+|tarefa\s+)?(.+)$"""),
                Regex("""^(?:marca|marcar|coloca|colocar)\s+(?:a\s+tarefa\s+|tarefa\s+)?(.+?)\s+como\s+(?:feita|feito|concluida|concluido)$""")
            )
            for (regex in completePrefixes) {
                regex.find(normalized)?.let { match ->
                    val target = match.groupValues[1].trim()
                    if (target.length >= 2) return AiChatActionKind.COMPLETE_TASK to target
                }
            }
            return null
        }

        internal fun findMatchingOpenTasks(
            rawQuery: String,
            openTasks: List<TaskWithDetails>
        ): List<TaskWithDetails> {
            val qNorm = normalize(rawQuery)
            if (qNorm.isBlank()) return emptyList()

            // 1. Match exato de título tem prioridade absoluta (1 resultado claro)
            val exact = openTasks.filter { normalize(it.task.title) == qNorm }
            if (exact.size == 1) return exact

            // 2. Match por substring direta
            val contains = openTasks.filter {
                val titleNorm = normalize(it.task.title)
                titleNorm.contains(qNorm) || (titleNorm.length >= 4 && qNorm.contains(titleNorm))
            }
            if (contains.isNotEmpty()) return contains

            // 3. Match por tokens significativos (>= 3 chars)
            val tokens = qNorm.split(Regex("""\s+""")).filter { it.length >= 3 }
            if (tokens.isEmpty()) return emptyList()
            return openTasks.filter { details ->
                val haystack = normalize("${details.task.title} ${details.task.description}")
                tokens.all { haystack.contains(it) }
            }
        }

        internal fun isMaterializeConversationIntent(normalized: String): Boolean {
            val phrases = listOf(
                "cria tudo isso",
                "criar tudo isso",
                "transforma isso em plano",
                "transformar isso em plano",
                "transforma em plano",
                "gera o plano",
                "gerar o plano",
                "gera as tarefas",
                "gerar as tarefas",
                "cria as tarefas e eventos",
                "criar as tarefas e eventos",
                "salva esse roteiro",
                "salvar esse roteiro",
                "salva esse plano",
                "coloca isso no app",
                "coloca tudo no app",
                "pode criar tudo",
                "pode gerar o plano",
                "pode montar o plano",
                "manda pro app",
                "joga pro app",
                "estrutura tudo isso"
            )
            return phrases.any { normalized.contains(it) }
        }

        internal fun isDirectCreationIntent(rawText: String, normalized: String): Boolean {
            if (rawText.trimEnd().endsWith("?")) return false

            // Brainstorming / planejamento conversacional vai para o chat primeiro!
            val brainstormingHints = listOf(
                "me ajuda a planejar",
                "vamos planejar",
                "quero planejar",
                "me sugere",
                "sugira",
                "ideias de",
                "roteiro de viagem",
                "o que fazer em",
                "quais restaurantes",
                "recomenda"
            )
            if (brainstormingHints.any { normalized.contains(it) }) return false

            // Prefixos estruturados explícitos
            val explicitPrefixes = listOf(
                "tarefa:", "evento:", "compromisso:", "gasto:", "despesa:", "receita:",
                "cria tarefa", "criar tarefa", "adiciona tarefa", "adicionar tarefa", "nova tarefa",
                "anota pra eu ", "anota para eu ", "me lembra de ", "lembrete:",
                "cria evento", "criar evento", "agendar ", "agenda ", "marca ", "marcar ",
                "lanca ", "lancar ", "registra ", "registrar ",
                "gastei ", "paguei ", "comprei ", "recebi ", "pix de ", "transferi "
            )
            if (explicitPrefixes.any { normalized.startsWith(it) }) return true

            // Padrão monetário forte (ex.: "R$ 85 mercado hoje")
            val hasMoneyPattern = Regex("""(?:r\$\s*\d+|\d+[.,]\d{2}\s*(?:reais|no pix|no cartao|credito|debito))""")
                .containsMatchIn(normalized)
            if (hasMoneyPattern && !normalized.startsWith("quanto")) return true

            // Múltiplas linhas com prefixo explícito
            if (rawText.contains("\n") && normalized.containsAny("tarefa:", "evento:", "gasto:", "compromisso:")) {
                return true
            }

            return false
        }

        private fun looksLikeMultiItemText(rawText: String): Boolean {
            return rawText.contains("\n") || rawText.contains(";")
        }

        private fun String.containsAny(vararg tokens: String): Boolean =
            tokens.any { this.contains(it) }

        internal fun normalize(raw: String): String {
            val nfd = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
            return Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
        }
    }
}
