package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.GoalProgressLogEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.domain.model.DailyQuoteSelection
import com.nexus.app.domain.model.DashboardBlockConfig
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.NexusDateFormat
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.util.UUID

internal class RepositoryPersonalizationAndGoalsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore
) {
    private val personalizationSettingsDao = database.personalizationSettingsDao()
    private val quoteDao = database.quoteDao()
    private val personalGoalDao = database.personalGoalDao()
    private val goalMilestoneDao = database.goalMilestoneDao()
    private val goalProgressLogDao = database.goalProgressLogDao()
    private val taskDao = database.taskDao()
    private val projectDao = database.projectDao()

    suspend fun saveGreetingAndPresentation(
        greetingEnabled: Boolean,
        greetingTemplate: String,
        dateFormatPattern: NexusDateFormat,
        showDailyQuoteOnDashboard: Boolean,
        compactDashboardMode: Boolean,
        showMetricSummaryOnDashboard: Boolean
    ): Result<Unit> = core.safeDbCall("Personalização") {
        val now = DateTimeUtils.nowEpochMillis()
        val existing = core.getOrCreatePersonalizationSettings(now)
        personalizationSettingsDao.upsert(
            existing.copy(
                greetingEnabled = greetingEnabled,
                greetingTemplate = greetingTemplate.trim().ifEmpty { "AUTO" },
                dateFormatPattern = dateFormatPattern,
                showDailyQuoteOnDashboard = showDailyQuoteOnDashboard,
                compactDashboardMode = compactDashboardMode,
                showMetricSummaryOnDashboard = showMetricSummaryOnDashboard,
                updatedAt = now
            )
        )
    }

    suspend fun saveDashboardBlocks(blocks: List<DashboardBlockConfig>): Result<Unit> =
        core.safeDbCall("Dashboard") {
            val now = DateTimeUtils.nowEpochMillis()
            val existing = core.getOrCreatePersonalizationSettings(now)
            val normalized = blocks.sortedBy { it.order }
                .mapIndexed { idx, block -> block.copy(order = idx) }
            personalizationSettingsDao.upsert(
                existing.copy(
                    dashboardBlocksJson = serializeDashboardBlocksImpl(normalized),
                    updatedAt = now
                )
            )
        }

    suspend fun resetDashboardToDefault(): Result<Unit> =
        core.safeDbCall("Dashboard") {
            val now = DateTimeUtils.nowEpochMillis()
            val existing = core.getOrCreatePersonalizationSettings(now)
            val defaults = defaultDashboardBlocksImpl()
            personalizationSettingsDao.upsert(
                existing.copy(
                    greetingEnabled = true,
                    greetingTemplate = "AUTO",
                    dateFormatPattern = NexusDateFormat.WEEKDAY_DD_MM_YYYY,
                    showDailyQuoteOnDashboard = true,
                    compactDashboardMode = false,
                    showMetricSummaryOnDashboard = true,
                    dashboardBlocksJson = serializeDashboardBlocksImpl(defaults),
                    updatedAt = now
                )
            )
        }

    suspend fun refreshDailyQuoteIfNeeded(today: LocalDate = DateTimeUtils.todayLocalDate()): Result<DailyQuoteSelection> =
        core.safeDbCall("Frase diária") {
            val now = DateTimeUtils.nowEpochMillis()
            val todayIso = today.toString()
            val personalization = core.getOrCreatePersonalizationSettings(now)
            val quotes = quoteDao.getAllOnce()
            val (selection, newlyPicked) = selectDailyQuoteImpl(quotes, personalization, todayIso)
            if (newlyPicked != null && personalization.lastQuoteDateIso != todayIso) {
                database.withTransaction {
                    personalizationSettingsDao.upsert(
                        personalization.copy(
                            previousQuoteId = personalization.lastQuoteId,
                            lastQuoteId = newlyPicked.id,
                            lastQuoteDateIso = todayIso,
                            updatedAt = now
                        )
                    )
                    quoteDao.upsert(
                        newlyPicked.copy(
                            lastShownDateIso = todayIso,
                            shownCount = newlyPicked.shownCount + 1,
                            updatedAt = now
                        )
                    )
                }
            }
            selection
        }

    suspend fun saveQuote(
        id: String? = null,
        text: String,
        author: String = "",
        isActive: Boolean = true
    ): Result<String> = core.safeDbCall("Biblioteca de Frases") {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "O texto da frase é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { quoteDao.getById(it) }
        val quoteId = existing?.id ?: UUID.randomUUID().toString()
        quoteDao.upsert(
            QuoteEntity(
                id = quoteId,
                text = cleanText,
                author = author.trim(),
                isActive = isActive,
                lastShownDateIso = existing?.lastShownDateIso,
                shownCount = existing?.shownCount ?: 0,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        quoteId
    }

    suspend fun toggleQuoteActive(quoteId: String): Result<Unit> = core.safeDbCall("Biblioteca de Frases") {
        val existing = quoteDao.getById(quoteId)
            ?: throw IllegalStateException("Frase não encontrada.")
        quoteDao.upsert(
            existing.copy(
                isActive = !existing.isActive,
                updatedAt = DateTimeUtils.nowEpochMillis()
            )
        )
    }

    suspend fun deleteQuote(quoteId: String): Result<Unit> = core.safeDbCall("Biblioteca de Frases") {
        val now = DateTimeUtils.nowEpochMillis()
        database.withTransaction {
            quoteDao.deleteById(quoteId)
            val personalization = personalizationSettingsDao.getSettings()
            if (personalization != null && personalization.lastQuoteId == quoteId) {
                personalizationSettingsDao.upsert(
                    personalization.copy(
                        lastQuoteId = null,
                        lastQuoteDateIso = null,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun importQuotesFromText(rawContent: String): Result<Int> = core.safeDbCall("Biblioteca de Frases") {
        val parsed = parseImportedQuotesImpl(rawContent)
        require(parsed.isNotEmpty()) { "Nenhuma frase válida encontrada no arquivo selecionado." }
        val now = DateTimeUtils.nowEpochMillis()
        val existingSet = quoteDao.getAllOnce()
            .map { it.text.trim().lowercase() to it.author.trim().lowercase() }
            .toMutableSet()

        val toInsert = mutableListOf<QuoteEntity>()
        parsed.forEach { (text, author) ->
            val key = text.trim().lowercase() to author.trim().lowercase()
            if (existingSet.add(key)) {
                toInsert.add(
                    QuoteEntity(
                        id = UUID.randomUUID().toString(),
                        text = text.trim(),
                        author = author.trim(),
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        if (toInsert.isNotEmpty()) {
            quoteDao.insertAll(toInsert)
        }
        toInsert.size
    }

    suspend fun exportQuotesJson(): Result<String> = core.safeDbCall("Biblioteca de Frases") {
        val items = quoteDao.getAllOnce().map {
            QuoteExportItem(
                text = it.text,
                author = it.author,
                isActive = it.isActive
            )
        }
        repositoryCompactJson.encodeToString(items)
    }

    suspend fun savePersonalGoal(
        id: String? = null,
        title: String,
        description: String = "",
        categoryId: String? = null,
        targetDateAt: Long? = null,
        status: GoalStatus = GoalStatus.ACTIVE,
        progressMode: GoalProgressMode = GoalProgressMode.AUTO,
        manualProgressPercent: Int = 0,
        notes: String = ""
    ): Result<String> = core.safeDbCall("Planejamento e Objetivos") {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "O título do objetivo é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { personalGoalDao.getById(it) }
        val goalId = existing?.id ?: UUID.randomUUID().toString()
        val safePercent = if (status == GoalStatus.COMPLETED) 100 else manualProgressPercent.coerceIn(0, 100)
        val completedAt = when {
            status == GoalStatus.COMPLETED -> existing?.completedAt ?: now
            else -> null
        }

        val entity = PersonalGoalEntity(
            id = goalId,
            title = cleanTitle,
            description = description.trim(),
            categoryId = categoryId,
            targetDateAt = targetDateAt,
            status = status,
            progressMode = progressMode,
            manualProgressPercent = safePercent,
            completedAt = completedAt,
            notes = notes.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        database.withTransaction {
            personalGoalDao.upsert(entity)
            if (existing == null) {
                core.recordAudit("PersonalGoal", goalId, "Objetivo criado", cleanTitle)
            } else if (existing.manualProgressPercent != safePercent && progressMode == GoalProgressMode.MANUAL) {
                goalProgressLogDao.insert(
                    GoalProgressLogEntity(
                        id = UUID.randomUUID().toString(),
                        goalId = goalId,
                        progressPercent = safePercent,
                        note = "Progresso manual atualizado",
                        recordedAt = now,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        goalId
    }

    suspend fun updatePersonalGoalStatus(goalId: String, status: GoalStatus): Result<Unit> =
        core.safeDbCall("Planejamento e Objetivos") {
            val existing = personalGoalDao.getById(goalId)
                ?: throw IllegalStateException("Objetivo não encontrado.")
            val now = DateTimeUtils.nowEpochMillis()
            val updated = existing.copy(
                status = status,
                completedAt = if (status == GoalStatus.COMPLETED) existing.completedAt ?: now else null,
                updatedAt = now
            )
            database.withTransaction {
                personalGoalDao.upsert(updated)
                core.recordAudit("PersonalGoal", goalId, "Status alterado para ${status.label}", existing.title)
            }
        }

    suspend fun addGoalProgressLog(goalId: String, progressPercent: Int, note: String): Result<Unit> =
        core.safeDbCall("Planejamento e Objetivos") {
            val existing = personalGoalDao.getById(goalId)
                ?: throw IllegalStateException("Objetivo não encontrado.")
            val now = DateTimeUtils.nowEpochMillis()
            val clamped = progressPercent.coerceIn(0, 100)
            database.withTransaction {
                if (existing.progressMode == GoalProgressMode.MANUAL) {
                    personalGoalDao.upsert(
                        existing.copy(
                            manualProgressPercent = clamped,
                            status = if (clamped >= 100) GoalStatus.COMPLETED else existing.status,
                            completedAt = if (clamped >= 100) existing.completedAt ?: now else existing.completedAt,
                            updatedAt = now
                        )
                    )
                }
                goalProgressLogDao.insert(
                    GoalProgressLogEntity(
                        id = UUID.randomUUID().toString(),
                        goalId = goalId,
                        progressPercent = clamped,
                        note = note.trim().ifEmpty { "Registro de evolução" },
                        recordedAt = now,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }

    suspend fun deletePersonalGoal(goalId: String): Result<Unit> =
        core.safeDbCall("Planejamento e Objetivos") {
            val now = DateTimeUtils.nowEpochMillis()
            database.withTransaction {
                taskDao.unlinkGoal(goalId, now)
                projectDao.unlinkGoal(goalId, now)
                goalMilestoneDao.deleteByGoalId(goalId)
                goalProgressLogDao.deleteByGoalId(goalId)
                personalGoalDao.deleteById(goalId)
                core.recordAudit("PersonalGoal", goalId, "Objetivo excluído", "Tarefas e projetos vinculados foram preservados")
            }
        }

    suspend fun saveMilestone(
        id: String? = null,
        goalId: String,
        title: String,
        description: String = "",
        dueAt: Long? = null
    ): Result<String> = core.safeDbCall("Marcos do Objetivo") {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "O título do marco é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { goalMilestoneDao.getById(it) }
        val currentCount = goalMilestoneDao.getByGoalOnce(goalId).size
        val milestoneId = existing?.id ?: UUID.randomUUID().toString()
        goalMilestoneDao.upsert(
            GoalMilestoneEntity(
                id = milestoneId,
                goalId = goalId,
                title = cleanTitle,
                description = description.trim(),
                dueAt = dueAt,
                isCompleted = existing?.isCompleted ?: false,
                completedAt = existing?.completedAt,
                sortOrder = existing?.sortOrder ?: currentCount,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        milestoneId
    }

    suspend fun toggleMilestoneCompleted(milestone: GoalMilestoneEntity): Result<Unit> =
        core.safeDbCall("Marcos do Objetivo") {
            val now = DateTimeUtils.nowEpochMillis()
            val nextDone = !milestone.isCompleted
            goalMilestoneDao.upsert(
                milestone.copy(
                    isCompleted = nextDone,
                    completedAt = if (nextDone) now else null,
                    updatedAt = now
                )
            )
        }

    suspend fun deleteMilestone(milestoneId: String): Result<Unit> = core.safeDbCall("Marcos do Objetivo") {
        goalMilestoneDao.deleteById(milestoneId)
    }

    suspend fun linkTaskToGoal(taskId: String, goalId: String?): Result<Unit> =
        core.safeDbCall("Planejamento e Objetivos") {
            taskDao.updateGoalLink(taskId, goalId, DateTimeUtils.nowEpochMillis())
        }

    suspend fun linkProjectToGoal(projectId: String, goalId: String?): Result<Unit> =
        core.safeDbCall("Planejamento e Objetivos") {
            projectDao.updateGoalLink(projectId, goalId, DateTimeUtils.nowEpochMillis())
        }
}
