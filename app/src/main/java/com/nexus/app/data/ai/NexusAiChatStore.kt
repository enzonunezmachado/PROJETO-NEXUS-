package com.nexus.app.data.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
enum class AiChatRole {
    USER,
    ASSISTANT
}

@Serializable
enum class AiChatActionKind {
    COMPLETE_TASK,
    POSTPONE_TASK_TOMORROW,
    CREATE_TASK,
    MEMORY_APPEND
}

@Serializable
data class AiChatToolBadge(
    val toolName: String,
    val summaryLabel: String
)

@Serializable
data class AiChatExecutedAction(
    val actionKind: AiChatActionKind,
    val summaryLabel: String,
    val detailLabel: String = "",
    val taskId: String? = null,
    val taskTitle: String? = null,
    val previousStatusName: String? = null,
    val previousDueAt: Long? = null,
    val previousHasDueTime: Boolean = false,
    val previousMemoryContent: String? = null,
    val addedMemoryLine: String? = null,
    val undone: Boolean = false
)

@Serializable
data class AiChatTaskChoice(
    val taskId: String,
    val title: String,
    val subtitle: String = "",
    val actionKind: AiChatActionKind
)

@Serializable
data class SerializableSmartPlan(
    val tasks: List<SmartTaskDraft> = emptyList(),
    val appointments: List<SmartAppointmentDraft> = emptyList(),
    val events: List<SmartEventDraft> = emptyList(),
    val transactions: List<SmartTransactionDraft> = emptyList(),
    val sourceName: String = SmartPlanSource.OFFLINE_FALLBACK.name,
    val modelUsed: String? = null,
    val notice: String? = null
) {
    fun toSmartInputPlan(): SmartInputPlan = SmartInputPlan(
        tasks = tasks,
        appointments = appointments,
        events = events,
        transactions = transactions,
        source = SmartPlanSource.entries.firstOrNull { it.name == sourceName } ?: SmartPlanSource.OFFLINE_FALLBACK,
        modelUsed = modelUsed,
        notice = notice
    )

    companion object {
        fun from(plan: SmartInputPlan): SerializableSmartPlan = SerializableSmartPlan(
            tasks = plan.tasks,
            appointments = plan.appointments,
            events = plan.events,
            transactions = plan.transactions,
            sourceName = plan.source.name,
            modelUsed = plan.modelUsed,
            notice = plan.notice
        )
    }
}

@Serializable
data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: AiChatRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val hasImageAttachment: Boolean = false,
    val isOfflineFallback: Boolean = false,
    val modelUsed: String? = null,
    val toolBadges: List<AiChatToolBadge> = emptyList(),
    val plan: SerializableSmartPlan? = null,
    val planSaved: Boolean = false,
    val planSavedSummary: String? = null,
    val executedAction: AiChatExecutedAction? = null,
    val disambiguationChoices: List<AiChatTaskChoice> = emptyList()
)

@Serializable
data class AiChatSessionSummary(
    val id: String,
    val title: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val messageCount: Int,
    val lastPreview: String = ""
)

@Serializable
data class AiChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Nova conversa",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val rollingSummary: String = "",
    val summarizedMessageCount: Int = 0,
    val messages: List<AiChatMessage> = emptyList()
)

@Serializable
private data class AiChatIndexFile(
    val activeChatId: String? = null,
    val sessions: List<AiChatSessionSummary> = emptyList()
)

data class AiChatHistoryTurn(
    val role: AiChatRole,
    val text: String
)

/**
 * Armazenamento dedicado de conversas da IA fora do Room:
 * - Um arquivo JSON por conversa (`chat_<id>.json`)
 * - Um índice leve (`index.json`) para listagem instantânea
 * Apagar um chat remove SOMENTE o arquivo da conversa, nunca registros do Room.
 */
class NexusAiChatStore(context: Context) {
    private val chatsDir: File = File(context.applicationContext.filesDir, CHATS_DIR_NAME)
    private val indexFile: File = File(chatsDir, INDEX_FILE_NAME)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private fun ensureDir() {
        if (!chatsDir.exists()) {
            chatsDir.mkdirs()
        }
    }

    private fun chatFile(sessionId: String): File {
        val safeId = sessionId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(chatsDir, "chat_$safeId.json")
    }

    suspend fun loadIndex(): Pair<String?, List<AiChatSessionSummary>> = withContext(Dispatchers.IO) {
        ensureDir()
        val parsed = readIndexFile()
        parsed.activeChatId to parsed.sessions.sortedByDescending { it.updatedAtMillis }
    }

    suspend fun loadOrCreateActiveSession(): Pair<AiChatSession, List<AiChatSessionSummary>> = withContext(Dispatchers.IO) {
        ensureDir()
        val index = readIndexFile()
        val targetId = index.activeChatId ?: index.sessions.maxByOrNull { it.updatedAtMillis }?.id
        val loaded = targetId?.let { readSessionFile(it) }
        if (loaded != null) {
            return@withContext loaded to index.sessions.sortedByDescending { it.updatedAtMillis }
        }
        val fresh = createNewSessionSync()
        val updatedIndex = readIndexFile()
        fresh to updatedIndex.sessions.sortedByDescending { it.updatedAtMillis }
    }

    suspend fun loadSession(sessionId: String): AiChatSession? = withContext(Dispatchers.IO) {
        ensureDir()
        val session = readSessionFile(sessionId) ?: return@withContext null
        val index = readIndexFile()
        writeIndexFile(index.copy(activeChatId = session.id))
        session
    }

    suspend fun createNewSession(): Pair<AiChatSession, List<AiChatSessionSummary>> = withContext(Dispatchers.IO) {
        ensureDir()
        val fresh = createNewSessionSync()
        val index = readIndexFile()
        fresh to index.sessions.sortedByDescending { it.updatedAtMillis }
    }

    suspend fun saveSession(session: AiChatSession): List<AiChatSessionSummary> = withContext(Dispatchers.IO) {
        ensureDir()
        val normalized = updateRollingSummaryIfNeeded(session)
        writeSessionFile(normalized)
        val index = readIndexFile()
        val summary = buildSummary(normalized)
        val updatedList = (index.sessions.filterNot { it.id == normalized.id } + summary)
            .sortedByDescending { it.updatedAtMillis }
        writeIndexFile(
            AiChatIndexFile(
                activeChatId = normalized.id,
                sessions = updatedList
            )
        )
        updatedList
    }

    /**
     * Remove apenas o histórico JSON da conversa selecionada.
     * Nunca apaga tarefas, compromissos, eventos ou finanças do banco Room.
     */
    suspend fun deleteSession(sessionId: String): Pair<AiChatSession, List<AiChatSessionSummary>> = withContext(Dispatchers.IO) {
        ensureDir()
        runCatching { chatFile(sessionId).delete() }
        val index = readIndexFile()
        val remaining = index.sessions.filterNot { it.id == sessionId }.sortedByDescending { it.updatedAtMillis }
        val nextSession = remaining.firstOrNull()?.id?.let { readSessionFile(it) } ?: createNewSessionSync()
        val finalIndex = readIndexFile()
        val finalList = (finalIndex.sessions.filterNot { it.id == sessionId || it.id == nextSession.id } + buildSummary(nextSession))
            .sortedByDescending { it.updatedAtMillis }
        writeIndexFile(AiChatIndexFile(activeChatId = nextSession.id, sessions = finalList))
        nextSession to finalList
    }

    private fun createNewSessionSync(): AiChatSession {
        val now = System.currentTimeMillis()
        val session = AiChatSession(
            id = UUID.randomUUID().toString(),
            title = "Nova conversa",
            createdAtMillis = now,
            updatedAtMillis = now,
            messages = emptyList()
        )
        writeSessionFile(session)
        val index = readIndexFile()
        val updated = (index.sessions + buildSummary(session)).sortedByDescending { it.updatedAtMillis }
        writeIndexFile(AiChatIndexFile(activeChatId = session.id, sessions = updated))
        return session
    }

    private fun buildSummary(session: AiChatSession): AiChatSessionSummary {
        val derivedTitle = if (session.title != "Nova conversa" && session.title.isNotBlank()) {
            session.title
        } else {
            deriveChatTitle(session.messages)
        }
        val lastPreview = session.messages.lastOrNull()?.text
            ?.replace("\n", " ")
            ?.trim()
            ?.take(90)
            .orEmpty()
        return AiChatSessionSummary(
            id = session.id,
            title = derivedTitle,
            createdAtMillis = session.createdAtMillis,
            updatedAtMillis = session.updatedAtMillis,
            messageCount = session.messages.size,
            lastPreview = lastPreview
        )
    }

    private fun readIndexFile(): AiChatIndexFile {
        if (!indexFile.exists()) return AiChatIndexFile()
        return runCatching {
            json.decodeFromString<AiChatIndexFile>(indexFile.readText())
        }.getOrElse { AiChatIndexFile() }
    }

    private fun writeIndexFile(index: AiChatIndexFile) {
        val tmp = File(chatsDir, "$INDEX_FILE_NAME.tmp")
        tmp.writeText(json.encodeToString(index))
        tmp.renameTo(indexFile)
    }

    private fun readSessionFile(sessionId: String): AiChatSession? {
        val target = chatFile(sessionId)
        if (!target.exists()) return null
        return runCatching {
            json.decodeFromString<AiChatSession>(target.readText())
        }.getOrNull()
    }

    private fun writeSessionFile(session: AiChatSession) {
        val target = chatFile(session.id)
        val tmp = File(chatsDir, "${target.name}.tmp")
        tmp.writeText(json.encodeToString(session))
        tmp.renameTo(target)
    }

    companion object {
        private const val CHATS_DIR_NAME = "notyr_ai_chats"
        private const val INDEX_FILE_NAME = "index.json"
        const val RECENT_WINDOW_MESSAGES = 12
        const val SUMMARY_TRIGGER_MESSAGES = 16
        private const val MAX_ROLLING_SUMMARY_CHARS = 2400

        fun deriveChatTitle(messages: List<AiChatMessage>): String {
            val firstUser = messages.firstOrNull { it.role == AiChatRole.USER && it.text.isNotBlank() }?.text
                ?.replace("\n", " ")
                ?.trim()
                ?: return "Nova conversa"
            return if (firstUser.length <= 42) firstUser else firstUser.take(40).trimEnd() + "…"
        }

        /**
         * Mantém o histórico completo salvo localmente, mas compacta mensagens antigas
         * em um resumo rolante quando o chat fica longo (>16 mensagens) para preservar
         * contexto sem estourar cota nem latência da API.
         */
        fun updateRollingSummaryIfNeeded(session: AiChatSession): AiChatSession {
            val derivedTitle = if (session.title == "Nova conversa" && session.messages.isNotEmpty()) {
                deriveChatTitle(session.messages)
            } else {
                session.title
            }
            if (session.messages.size <= SUMMARY_TRIGGER_MESSAGES) {
                return session.copy(title = derivedTitle)
            }
            val cutoff = (session.messages.size - RECENT_WINDOW_MESSAGES).coerceAtLeast(0)
            if (cutoff <= session.summarizedMessageCount) {
                return session.copy(title = derivedTitle)
            }
            val newlyArchived = session.messages.subList(session.summarizedMessageCount, cutoff)
            val appendedBlock = buildString {
                if (session.rollingSummary.isNotBlank()) {
                    appendLine(session.rollingSummary.trim())
                }
                newlyArchived.forEach { msg ->
                    val prefix = if (msg.role == AiChatRole.USER) "Usuário" else "Assistente"
                    val clean = msg.text.replace("\n", " ").trim().take(160)
                    if (clean.isNotEmpty()) {
                        appendLine("- $prefix: $clean")
                    }
                }
            }.trim()
            val clampedSummary = if (appendedBlock.length > MAX_ROLLING_SUMMARY_CHARS) {
                "…" + appendedBlock.takeLast(MAX_ROLLING_SUMMARY_CHARS - 1)
            } else {
                appendedBlock
            }
            return session.copy(
                title = derivedTitle,
                rollingSummary = clampedSummary,
                summarizedMessageCount = cutoff
            )
        }

        fun buildRecentHistoryForModel(session: AiChatSession): List<AiChatHistoryTurn> {
            return session.messages
                .takeLast(RECENT_WINDOW_MESSAGES)
                .filter { it.text.isNotBlank() }
                .map { msg ->
                    AiChatHistoryTurn(
                        role = msg.role,
                        text = msg.text.take(1800)
                    )
                }
        }
    }
}
