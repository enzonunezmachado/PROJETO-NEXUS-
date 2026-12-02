package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.BudgetEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.GoalProgressLogEntity
import com.nexus.app.data.db.entity.InstallmentPurchaseEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.NexusDateFormat

internal class TableStatsBuilder(
    val tableName: String,
    val label: String,
    val foundInFile: Int
) {
    var newRecords: Int = 0
    var inserted: Int = 0
    var alreadyExisting: Int = 0
    var conflicts: Int = 0
    var invalid: Int = 0
    var needsReview: Int = 0
    var singletonSkipped: Int = 0
    var preservedLocalOnly: Int = 0

    fun build(isDryRun: Boolean = false): EntityMergeCounts = EntityMergeCounts(
        tableName = tableName,
        label = label,
        foundInFile = foundInFile,
        newRecords = newRecords,
        inserted = if (isDryRun) 0 else inserted,
        alreadyExisting = alreadyExisting,
        conflicts = conflicts,
        invalid = invalid,
        needsReview = needsReview,
        singletonSkipped = singletonSkipped,
        preservedLocalOnly = preservedLocalOnly
    )
}

internal data class PlannedMergeBatch(
    val settings: List<SettingsEntity>,
    val routineSettings: List<RoutineAssistantSettingsEntity>,
    val personalizationSettings: List<PersonalizationSettingsEntity>,
    val categories: List<CategoryEntity>,
    val creditCards: List<CreditCardEntity>,
    val loans: List<LoanEntity>,
    val quotes: List<QuoteEntity>,
    val briefingHistory: List<BriefingHistoryEntity>,
    val auditHistory: List<AuditHistoryEntity>,
    val errorLogs: List<ErrorLogEntity>,
    val personalGoals: List<PersonalGoalEntity>,
    val projects: List<ProjectEntity>,
    val events: List<EventEntity>,
    val creditCardStatements: List<CreditCardStatementEntity>,
    val installmentPurchases: List<InstallmentPurchaseEntity>,
    val recurringRules: List<RecurringRuleEntity>,
    val appointments: List<AppointmentEntity>,
    val goalMilestones: List<GoalMilestoneEntity>,
    val goalProgressLogs: List<GoalProgressLogEntity>,
    val budgets: List<BudgetEntity>,
    val financialGoals: List<FinancialGoalEntity>,
    val taskRecurrences: List<TaskRecurrenceEntity>,
    val tasks: List<TaskEntity>,
    val transactions: List<TransactionEntity>,
    val subtasks: List<SubtaskEntity>,
    val scheduleChecklistItems: List<ScheduleChecklistItemEntity>,
    val recurrenceExceptions: List<RecurrenceExceptionEntity>,
    val reminders: List<ReminderEntity>
)

internal data class PlannedMergeResult(
    val summary: MergeSummary,
    val batch: PlannedMergeBatch,
    val favoritesToApply: List<String>?,
    val alertsToApply: List<MarketPriceAlert>?
)

internal class EventMergeState(
    val stats: TableStatsBuilder,
    val localById: Map<String, EventEntity>,
    val localByRecurrenceOccurrence: Map<Pair<String, String>, EventEntity>,
    val accepted: MutableMap<String, EventEntity> = mutableMapOf(),
    val acceptedRecurrenceKeys: MutableSet<Pair<String, String>> = mutableSetOf(),
    val seenLocal: MutableSet<String> = mutableSetOf()
)

internal fun <Dto, Entity> mergeSimpleTable(
    tableName: String,
    label: String,
    dtos: List<Dto>,
    localItems: List<Entity>,
    idOf: (Dto) -> String,
    localIdOf: (Entity) -> String,
    isBasicValid: (Dto) -> Boolean,
    toEntity: (Dto) -> Entity,
    normalizeForCompare: (Entity) -> Any,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<Entity> {
    val stats = TableStatsBuilder(tableName, label, dtos.size)
    val localById = localItems.associateBy(localIdOf)
    val acceptedNewById = mutableMapOf<String, Entity>()
    val seenLocalIds = mutableSetOf<String>()

    dtos.forEach { dto ->
        val cleanId = idOf(dto)
        if (cleanId.isEmpty() || !isBasicValid(dto)) {
            stats.invalid++
            stats.needsReview++
            issues.add(
                MergeIssueItem(
                    tableName = tableName,
                    recordId = cleanId.ifEmpty { "(sem id)" },
                    kind = MergeIssueKind.INVALID_REJECTED,
                    reason = "Registro inválido ou sem identificador estável."
                )
            )
            return@forEach
        }

        val candidate = toEntity(dto)
        val existingLocal = localById[cleanId]
        if (existingLocal != null) {
            seenLocalIds.add(cleanId)
            if (normalizeForCompare(existingLocal) == normalizeForCompare(candidate)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = tableName,
                        recordId = cleanId,
                        kind = MergeIssueKind.CONFLICT_KEPT_LOCAL,
                        reason = "Registro já existe com conteúdo diferente; versão local mantida."
                    )
                )
            }
            return@forEach
        }

        val batchExisting = acceptedNewById[cleanId]
        if (batchExisting != null) {
            if (normalizeForCompare(batchExisting) == normalizeForCompare(candidate)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = tableName,
                        recordId = cleanId,
                        kind = MergeIssueKind.CONFLICT_KEPT_LOCAL,
                        reason = "ID duplicado dentro do mesmo arquivo de backup com conteúdo divergente."
                    )
                )
            }
            return@forEach
        }

        acceptedNewById[cleanId] = candidate
        stats.newRecords++
        stats.inserted++
    }

    stats.preservedLocalOnly = localItems.count { localIdOf(it) !in seenLocalIds }
    perEntity.add(stats.build())
    return acceptedNewById.values.toList()
}

internal fun <Dto, Entity, Key> mergeTableWithNaturalKey(
    tableName: String,
    label: String,
    dtos: List<Dto>,
    localItems: List<Entity>,
    idOf: (Dto) -> String,
    localIdOf: (Entity) -> String,
    naturalKeyOf: (Entity) -> Key,
    isBasicValid: (Dto) -> Boolean,
    toEntity: (Dto) -> Entity,
    normalizeForCompare: (Entity) -> Any,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): List<Entity> {
    val stats = TableStatsBuilder(tableName, label, dtos.size)
    val localById = localItems.associateBy(localIdOf)
    val localByNaturalKey = localItems.associateBy(naturalKeyOf)
    val acceptedNewById = mutableMapOf<String, Entity>()
    val acceptedNaturalKeys = mutableMapOf<Key, Entity>()
    val seenLocalIds = mutableSetOf<String>()

    dtos.forEach { dto ->
        val cleanId = idOf(dto)
        if (cleanId.isEmpty() || !isBasicValid(dto)) {
            stats.invalid++
            stats.needsReview++
            issues.add(
                MergeIssueItem(
                    tableName = tableName,
                    recordId = cleanId.ifEmpty { "(sem id)" },
                    kind = MergeIssueKind.INVALID_REJECTED,
                    reason = "Registro inválido ou sem identificador estável."
                )
            )
            return@forEach
        }

        val candidate = toEntity(dto)
        val naturalKey = naturalKeyOf(candidate)

        val existingLocal = localById[cleanId]
        if (existingLocal != null) {
            seenLocalIds.add(cleanId)
            if (normalizeForCompare(existingLocal) == normalizeForCompare(candidate)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = tableName,
                        recordId = cleanId,
                        kind = MergeIssueKind.CONFLICT_KEPT_LOCAL,
                        reason = "Registro já existe localmente com dados diferentes; mantido local."
                    )
                )
            }
            return@forEach
        }

        val collidingLocal = localByNaturalKey[naturalKey]
        if (collidingLocal != null) {
            seenLocalIds.add(localIdOf(collidingLocal))
            stats.conflicts++
            issues.add(
                MergeIssueItem(
                    tableName = tableName,
                    recordId = cleanId,
                    kind = MergeIssueKind.CONFLICT_KEPT_LOCAL,
                    reason = "Chave única ($naturalKey) já existe no banco local sob outro ID; mantido local."
                )
            )
            return@forEach
        }

        val batchDupId = acceptedNewById[cleanId]
        val batchDupKey = acceptedNaturalKeys[naturalKey]
        if (batchDupId != null || batchDupKey != null) {
            val existing = batchDupId ?: batchDupKey!!
            if (normalizeForCompare(existing) == normalizeForCompare(candidate)) {
                stats.alreadyExisting++
            } else {
                stats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = tableName,
                        recordId = cleanId,
                        kind = MergeIssueKind.CONFLICT_KEPT_LOCAL,
                        reason = "Chave única ($naturalKey) duplicada dentro do mesmo backup com conteúdo divergente."
                    )
                )
            }
            return@forEach
        }

        acceptedNewById[cleanId] = candidate
        acceptedNaturalKeys[naturalKey] = candidate
        stats.newRecords++
        stats.inserted++
    }

    stats.preservedLocalOnly = localItems.count { localIdOf(it) !in seenLocalIds }
    perEntity.add(stats.build())
    return acceptedNewById.values.toList()
}

internal fun normalizeRoutineSettings(
    dto: RoutineAssistantSettingsBackupDto,
    createdAt: Long,
    updatedAt: Long
): RoutineAssistantSettingsEntity = RoutineAssistantSettingsEntity(
    id = RoutineAssistantSettingsEntity.SINGLETON_ID,
    notificationsEnabled = dto.notificationsEnabled,
    scheduleChannelEnabled = dto.scheduleChannelEnabled,
    financeChannelEnabled = dto.financeChannelEnabled,
    eventsChannelEnabled = dto.eventsChannelEnabled,
    routineChannelEnabled = dto.routineChannelEnabled,
    morningBriefingEnabled = dto.morningBriefingEnabled,
    morningBriefingHour = dto.morningBriefingHour.coerceIn(0, 23),
    morningBriefingMinute = dto.morningBriefingMinute.coerceIn(0, 59),
    nightReviewEnabled = dto.nightReviewEnabled,
    nightReviewHour = dto.nightReviewHour.coerceIn(0, 23),
    nightReviewMinute = dto.nightReviewMinute.coerceIn(0, 59),
    quietHoursEnabled = dto.quietHoursEnabled,
    quietHoursStartHour = dto.quietHoursStartHour.coerceIn(0, 23),
    quietHoursStartMinute = dto.quietHoursStartMinute.coerceIn(0, 59),
    quietHoursEndHour = dto.quietHoursEndHour.coerceIn(0, 23),
    quietHoursEndMinute = dto.quietHoursEndMinute.coerceIn(0, 59),
    defaultTaskReminderMinutes = dto.defaultTaskReminderMinutes.coerceAtLeast(0),
    defaultAppointmentReminderMinutes = dto.defaultAppointmentReminderMinutes.coerceAtLeast(0),
    defaultEventReminderMinutes = dto.defaultEventReminderMinutes.coerceAtLeast(0),
    defaultFinanceReminderMinutes = dto.defaultFinanceReminderMinutes.coerceAtLeast(0),
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun normalizePersonalization(
    dto: PersonalizationSettingsBackupDto,
    createdAt: Long,
    updatedAt: Long
): PersonalizationSettingsEntity = PersonalizationSettingsEntity(
    id = PersonalizationSettingsEntity.SINGLETON_ID,
    greetingEnabled = dto.greetingEnabled,
    greetingTemplate = dto.greetingTemplate.ifBlank { "AUTO" },
    dateFormatPattern = NexusDateFormat.fromStringOrDefault(dto.dateFormatPattern),
    showDailyQuoteOnDashboard = dto.showDailyQuoteOnDashboard,
    compactDashboardMode = dto.compactDashboardMode,
    showMetricSummaryOnDashboard = dto.showMetricSummaryOnDashboard,
    dashboardBlocksJson = dto.dashboardBlocksJson,
    lastQuoteDateIso = dto.lastQuoteDateIso,
    lastQuoteId = dto.lastQuoteId,
    previousQuoteId = dto.previousQuoteId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun areMarketAlertsSemanticallyEqual(
    a: MarketPriceAlert,
    b: MarketPriceAlert
): Boolean = a.id == b.id &&
    a.assetCode == b.assetCode &&
    a.condition == b.condition &&
    a.targetPrice == b.targetPrice &&
    a.isActive == b.isActive &&
    a.status == b.status
