package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.DailyQuoteSelection
import com.nexus.app.domain.model.DashboardBlockConfig
import com.nexus.app.domain.model.DashboardBlockType
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.QuoteLibraryStatus
import com.nexus.app.domain.model.RecurrenceFrequency
import com.nexus.app.domain.model.StatementStatus
import com.nexus.app.domain.model.TaskDistributionSummary
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.rules.AgendaEngine
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

@Serializable
internal data class QuoteExportItem(
    val text: String,
    val author: String = "",
    val isActive: Boolean = true
)

internal val repositoryCompactJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
    prettyPrint = true
    isLenient = true
}

internal fun defaultDashboardBlocksImpl(): List<DashboardBlockConfig> {
    val priorityOrder = listOf(
        DashboardBlockType.GREETING,
        DashboardBlockType.DAILY_QUOTE,
        DashboardBlockType.TASK_SUMMARY,
        DashboardBlockType.FINANCE_SUMMARY,
        DashboardBlockType.CHARTS_INDICATORS,
        DashboardBlockType.TODAY_AGENDA,
        DashboardBlockType.GOALS,
        DashboardBlockType.UPCOMING_EVENTS,
        DashboardBlockType.UPCOMING_PAYMENTS
    )
    return priorityOrder.mapIndexed { index, type ->
        DashboardBlockConfig(
            type = type,
            enabled = true,
            order = index,
            maxItems = when (type) {
                DashboardBlockType.TASK_SUMMARY -> 4
                DashboardBlockType.TODAY_AGENDA -> 4
                DashboardBlockType.UPCOMING_EVENTS -> 3
                DashboardBlockType.UPCOMING_PAYMENTS -> 4
                DashboardBlockType.GOALS -> 3
                else -> 4
            }
        )
    }
}

internal fun computeMonthlyTaskDistributionImpl(
    tasks: List<TaskEntity>,
    targetMonth: YearMonth,
    nowEpoch: Long,
    today: LocalDate
): TaskDistributionSummary {
    val datedMonthTasks = tasks.filter { t ->
        t.status != TaskStatus.CANCELLED &&
            t.dueAt != null &&
            YearMonth.from(DateTimeUtils.epochToLocalDate(t.dueAt)) == targetMonth
    }
    val completed = datedMonthTasks.count { it.status == TaskStatus.COMPLETED }
    val inProgress = datedMonthTasks.count { it.status == TaskStatus.IN_PROGRESS }
    val pending = datedMonthTasks.count {
        it.status == TaskStatus.NOT_STARTED ||
            it.status == TaskStatus.WAITING ||
            it.status == TaskStatus.BLOCKED
    }
    val overdue = tasks.count { AgendaEngine.isTaskOverdue(it, nowEpoch, today) }
    val undatedPending = tasks.count { !it.status.isTerminal && it.dueAt == null }
    return TaskDistributionSummary(
        completedCount = completed,
        pendingCount = pending,
        inProgressCount = inProgress,
        overdueCount = overdue,
        undatedPendingCount = undatedPending
    )
}

internal fun parseDashboardBlocksImpl(json: String): List<DashboardBlockConfig> {
    val defaults = defaultDashboardBlocksImpl()
    if (json.isBlank()) return defaults
    return runCatching {
        val parsed = repositoryCompactJson.decodeFromString<List<DashboardBlockConfig>>(json)
        val byType = parsed.associateBy { it.type }
        val existingOrdered = parsed
            .distinctBy { it.type }
            .sortedBy { it.order }
        val missing = defaults.filter { it.type !in byType }
        (existingOrdered + missing).mapIndexed { index, block ->
            block.copy(order = index)
        }
    }.getOrDefault(defaults)
}

internal fun serializeDashboardBlocksImpl(blocks: List<DashboardBlockConfig>): String {
    val normalized = blocks.distinctBy { it.type }
        .sortedBy { it.order }
        .mapIndexed { idx, block -> block.copy(order = idx) }
    return repositoryCompactJson.encodeToString(normalized)
}

internal fun toggleDashboardBlockImpl(
    blocks: List<DashboardBlockConfig>,
    type: DashboardBlockType,
    enabled: Boolean
): List<DashboardBlockConfig> = blocks.map { block ->
    if (block.type == type) block.copy(enabled = enabled) else block
}

internal fun moveDashboardBlockImpl(
    blocks: List<DashboardBlockConfig>,
    type: DashboardBlockType,
    delta: Int
): List<DashboardBlockConfig> {
    val sorted = blocks.sortedBy { it.order }.toMutableList()
    val currentIndex = sorted.indexOfFirst { it.type == type }
    if (currentIndex == -1) return sorted
    val targetIndex = (currentIndex + delta).coerceIn(0, sorted.lastIndex)
    if (targetIndex == currentIndex) return sorted
    val item = sorted.removeAt(currentIndex)
    sorted.add(targetIndex, item)
    return sorted.mapIndexed { index, block -> block.copy(order = index) }
}

internal fun updateDashboardBlockConfigImpl(
    blocks: List<DashboardBlockConfig>,
    updated: DashboardBlockConfig
): List<DashboardBlockConfig> = blocks.map { block ->
    if (block.type == updated.type) updated.copy(order = block.order) else block
}

internal fun selectDailyQuoteImpl(
    quotes: List<QuoteEntity>,
    personalization: PersonalizationSettingsEntity?,
    todayIso: String
): Pair<DailyQuoteSelection, QuoteEntity?> {
    val activeQuotes = quotes.filter { it.isActive && it.text.isNotBlank() }
        .sortedWith(compareBy<QuoteEntity> { it.createdAt }.thenBy { it.id })
    if (activeQuotes.isEmpty()) {
        return DailyQuoteSelection(
            quote = null,
            libraryStatus = QuoteLibraryStatus.EMPTY,
            totalQuotesCount = quotes.size,
            activeQuotesCount = 0
        ) to null
    }

    if (activeQuotes.size == 1) {
        val single = activeQuotes.first()
        val needsPersist = personalization?.lastQuoteDateIso != todayIso || personalization.lastQuoteId != single.id
        return DailyQuoteSelection(
            quote = single,
            libraryStatus = QuoteLibraryStatus.SINGLE_QUOTE,
            totalQuotesCount = quotes.size,
            activeQuotesCount = 1
        ) to (if (needsPersist) single else null)
    }

    val sameDayPersisted = personalization?.takeIf { it.lastQuoteDateIso == todayIso }
        ?.lastQuoteId
        ?.let { savedId -> activeQuotes.firstOrNull { it.id == savedId } }
    if (sameDayPersisted != null) {
        return DailyQuoteSelection(
            quote = sameDayPersisted,
            libraryStatus = QuoteLibraryStatus.ROTATING,
            totalQuotesCount = quotes.size,
            activeQuotesCount = activeQuotes.size
        ) to null
    }

    val lastQuoteId = personalization?.lastQuoteId
    val candidates = activeQuotes.filter { it.id != lastQuoteId }.ifEmpty { activeQuotes }
    val minShownCount = candidates.minOf { it.shownCount }
    val leastShownPool = candidates.filter { it.shownCount == minShownCount }
    val index = abs(todayIso.hashCode()) % leastShownPool.size
    val picked = leastShownPool[index]

    return DailyQuoteSelection(
        quote = picked,
        libraryStatus = QuoteLibraryStatus.ROTATING,
        totalQuotesCount = quotes.size,
        activeQuotesCount = activeQuotes.size
    ) to picked
}

internal fun isGoalOverdueImpl(
    goal: PersonalGoalEntity,
    startOfTodayEpoch: Long
): Boolean {
    if (goal.status != GoalStatus.ACTIVE) return false
    val target = goal.targetDateAt ?: return false
    return target < startOfTodayEpoch
}

internal fun computeGoalProgressPercentImpl(
    goal: PersonalGoalEntity,
    milestones: List<GoalMilestoneEntity>,
    linkedTasks: List<TaskWithDetails>,
    linkedProjects: List<ProjectWithProgress>
): Int {
    if (goal.status == GoalStatus.COMPLETED) return 100
    if (goal.progressMode == GoalProgressMode.MANUAL) {
        return goal.manualProgressPercent.coerceIn(0, 100)
    }
    val totalItems = milestones.size + linkedTasks.size + linkedProjects.size
    if (totalItems == 0) return 0
    val completedItems = milestones.count { it.isCompleted } +
        linkedTasks.count { it.task.status == TaskStatus.COMPLETED } +
        linkedProjects.count { it.project.status == ProjectStatus.COMPLETED }
    return ((completedItems * 100.0) / totalItems.toDouble()).toInt().coerceIn(0, 100)
}

internal fun parseImportedQuotesImpl(rawContent: String): List<Pair<String, String>> {
    val trimmed = rawContent.trim()
    if (trimmed.isEmpty()) return emptyList()

    if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
        val jsonParsed = runCatching {
            val elem = repositoryCompactJson.parseToJsonElement(trimmed)
            val array: JsonArray = when (elem) {
                is JsonArray -> elem
                is JsonObject -> elem["quotes"] as? JsonArray ?: JsonArray(emptyList())
                else -> JsonArray(emptyList())
            }
            array.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let { it to "" }
                    is JsonObject -> {
                        val text = (item["text"] ?: item["quote"] ?: item["frase"])
                            ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val author = (item["author"] ?: item["autor"])
                            ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        if (text.isNotEmpty()) text to author else null
                    }
                    else -> null
                }
            }
        }.getOrNull()
        if (!jsonParsed.isNullOrEmpty()) return jsonParsed
    }

    return trimmed.lines()
        .mapNotNull { line ->
            val clean = line.trim()
            if (clean.isEmpty() || clean.startsWith("#")) return@mapNotNull null
            val separators = listOf(" | ", " — ", " - ")
            val matchedSep = separators.firstOrNull { clean.contains(it) }
            if (matchedSep != null) {
                val parts = clean.split(matchedSep, limit = 2)
                val quoteText = parts[0].trim().trim('"', '“', '”')
                val authorText = parts.getOrNull(1)?.trim().orEmpty()
                if (quoteText.isNotEmpty()) quoteText to authorText else null
            } else {
                val quoteText = clean.trim('"', '“', '”')
                if (quoteText.isNotEmpty()) quoteText to "" else null
            }
        }
}

internal fun effectiveStatementStatusImpl(stmt: CreditCardStatementEntity): CreditCardStatementEntity {
    if (stmt.status == StatementStatus.PAID) return stmt
    val startOfToday = DateTimeUtils.localDateToStartOfDayEpoch(DateTimeUtils.todayLocalDate())
    return if (stmt.dueAt < startOfToday) {
        stmt.copy(status = StatementStatus.OVERDUE)
    } else {
        stmt
    }
}

internal fun advanceDateByFrequencyImpl(
    date: LocalDate,
    frequency: RecurrenceFrequency,
    customDays: Int
): LocalDate = when (frequency) {
    RecurrenceFrequency.DAILY -> date.plusDays(1)
    RecurrenceFrequency.WEEKLY -> date.plusWeeks(1)
    RecurrenceFrequency.BIWEEKLY -> date.plusWeeks(2)
    RecurrenceFrequency.MONTHLY -> date.plusMonths(1)
    RecurrenceFrequency.BIMONTHLY -> date.plusMonths(2)
    RecurrenceFrequency.QUARTERLY -> date.plusMonths(3)
    RecurrenceFrequency.SEMIANNUAL -> date.plusMonths(6)
    RecurrenceFrequency.ANNUAL -> date.plusYears(1)
    RecurrenceFrequency.CUSTOM_DAYS -> date.plusDays(customDays.coerceAtLeast(1).toLong())
}

internal fun defaultFactoryCategoriesImpl(now: Long): List<CategoryEntity> {
    val general = listOf(
        Triple("cat-default-pessoal", "Pessoal", "#4C8BF5"),
        Triple("cat-default-trabalho", "Trabalho", "#9A9A9A"),
        Triple("cat-default-saude", "Saúde", "#34C759"),
        Triple("cat-default-estudos", "Estudos", "#E5A000")
    ).map { (id, name, color) ->
        CategoryEntity(
            id = id,
            name = name,
            colorHex = color,
            scope = CategoryScope.GENERAL,
            isDefault = true,
            createdAt = now,
            updatedAt = now
        )
    }
    val finance = listOf(
        Triple("cat-fin-alimentacao", "Alimentação", "#E5A000"),
        Triple("cat-fin-transporte", "Transporte", "#4C8BF5"),
        Triple("cat-fin-faculdade", "Faculdade", "#9A9A9A"),
        Triple("cat-fin-moradia", "Moradia", "#F2F2F2"),
        Triple("cat-fin-tecnologia", "Tecnologia", "#4C8BF5"),
        Triple("cat-fin-assinaturas", "Assinaturas", "#E5A000"),
        Triple("cat-fin-compras", "Compras", "#9A9A9A"),
        Triple("cat-fin-eventos", "Eventos", "#34C759"),
        Triple("cat-fin-saude", "Saúde e bem-estar", "#34C759"),
        Triple("cat-fin-salario", "Salário", "#34C759"),
        Triple("cat-fin-freelance", "Freelance", "#34C759"),
        Triple("cat-fin-outros", "Outros", "#777777")
    ).map { (id, name, color) ->
        CategoryEntity(
            id = id,
            name = name,
            colorHex = color,
            scope = CategoryScope.FINANCE,
            isDefault = true,
            createdAt = now,
            updatedAt = now
        )
    }
    return general + finance
}
