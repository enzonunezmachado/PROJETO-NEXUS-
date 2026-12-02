package com.nexus.app.data.backup

import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.MarketPriceAlert

internal data class MarketMergePlanSlice(
    val favoritesFound: Int,
    val favoritesAdded: Int,
    val favoritesExisting: Int,
    val favoritesToApply: List<String>?,
    val alertsFound: Int,
    val alertsAdded: Int,
    val alertsExisting: Int,
    val alertsConflicts: Int,
    val alertsInvalid: Int,
    val alertsToApply: List<MarketPriceAlert>?
)

internal data class SingletonsAndLevel0PlanSlice(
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
    val validCategoryIds: MutableSet<String>,
    val validCardIds: MutableSet<String>
)

internal fun planMarketMergeSlice(
    payload: NexusBackupPayload,
    now: Long,
    currentFavorites: List<String>,
    currentAlerts: List<MarketPriceAlert>,
    hasWatchlistRepo: Boolean,
    hasAlertRepo: Boolean,
    issues: MutableList<MergeIssueItem>
): MarketMergePlanSlice {
    val rawFavCodes = payload.marketConfig?.favoriteAssetCodes
    val rawAlertDtos = payload.marketConfig?.priceAlerts

    var marketFavFound = 0
    var marketFavAdded = 0
    var marketFavExisting = 0
    var favoritesToApply: List<String>? = null

    if (rawFavCodes != null) {
        marketFavFound = rawFavCodes.size
        val sanitized = BackupManager.sanitizeFavoriteCodes(rawFavCodes)
        val missing = sanitized.filter { it !in currentFavorites }
        marketFavExisting = sanitized.count { it in currentFavorites }
        marketFavAdded = missing.size
        if (missing.isNotEmpty() && hasWatchlistRepo) {
            favoritesToApply = (currentFavorites + missing).distinct()
        }
    }

    var marketAlertsFound = 0
    var marketAlertsAdded = 0
    var marketAlertsExisting = 0
    var marketAlertsConflicts = 0
    var marketAlertsInvalid = 0
    var alertsToApply: List<MarketPriceAlert>? = null

    if (rawAlertDtos != null) {
        marketAlertsFound = rawAlertDtos.size
        val localAlertsById = currentAlerts.associateBy { it.id }
        val seenAlertIds = mutableSetOf<String>()
        val addedAlerts = mutableListOf<MarketPriceAlert>()

        rawAlertDtos.forEach { dto ->
            val sanitizedSingle = BackupManager.sanitizePriceAlerts(listOf(dto), now).firstOrNull()
            if (dto.id.isBlank() || sanitizedSingle == null) {
                marketAlertsInvalid++
                issues.add(
                    MergeIssueItem(
                        tableName = "market_alerts",
                        recordId = dto.id.ifBlank { "(sem id)" },
                        kind = MergeIssueKind.INVALID_REJECTED,
                        reason = "Alerta de preço inválido ou com ativo/unidade incompatível."
                    )
                )
            } else if (!seenAlertIds.add(sanitizedSingle.id)) {
                marketAlertsExisting++
            } else {
                val local = localAlertsById[sanitizedSingle.id]
                if (local == null) {
                    addedAlerts.add(sanitizedSingle)
                    marketAlertsAdded++
                } else if (areMarketAlertsSemanticallyEqual(local, sanitizedSingle)) {
                    marketAlertsExisting++
                } else {
                    marketAlertsConflicts++
                    issues.add(
                        MergeIssueItem(
                            tableName = "market_alerts",
                            recordId = sanitizedSingle.id,
                            kind = MergeIssueKind.CONFLICT_KEPT_LOCAL,
                            reason = "Alerta de mercado já existe com configuração diferente; mantido local."
                        )
                    )
                }
            }
        }
        if (addedAlerts.isNotEmpty() && hasAlertRepo) {
            alertsToApply = currentAlerts + addedAlerts
        }
    }

    return MarketMergePlanSlice(
        favoritesFound = marketFavFound,
        favoritesAdded = marketFavAdded,
        favoritesExisting = marketFavExisting,
        favoritesToApply = favoritesToApply,
        alertsFound = marketAlertsFound,
        alertsAdded = marketAlertsAdded,
        alertsExisting = marketAlertsExisting,
        alertsConflicts = marketAlertsConflicts,
        alertsInvalid = marketAlertsInvalid,
        alertsToApply = alertsToApply
    )
}

internal suspend fun mergeSingletonsAndLevel0Tables(
    storage: BackupStorageGateway,
    payload: NexusBackupPayload,
    now: Long,
    isDryRun: Boolean,
    issues: MutableList<MergeIssueItem>,
    perEntity: MutableList<EntityMergeCounts>
): SingletonsAndLevel0PlanSlice {
    // 1. Singletons (Regra 6 — nunca sobrescrever configurações singleton silenciosamente)
    val localSettings = storage.getSettings()
    val settingsStats = TableStatsBuilder("settings", "Configurações", payload.settings.size)
    val newSettings = mutableListOf<SettingsEntity>()
    if (localSettings.isNotEmpty()) {
        val local = localSettings.first()
        settingsStats.preservedLocalOnly = 0
        payload.settings.forEach { dto ->
            settingsStats.singletonSkipped++
            val incoming = SettingsEntity(
                id = SettingsEntity.SINGLETON_ID,
                userName = dto.userName.ifBlank { "Enzo" },
                darkTheme = dto.darkTheme,
                declaredBalanceCents = dto.declaredBalanceCents,
                createdAt = local.createdAt,
                updatedAt = local.updatedAt
            )
            if (incoming == local) {
                settingsStats.alreadyExisting++
            } else {
                settingsStats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = "settings",
                        recordId = SettingsEntity.SINGLETON_ID,
                        kind = MergeIssueKind.SINGLETON_PRESERVED,
                        reason = "Configuração singleton preservada localmente (nome, tema e saldo declarado)."
                    )
                )
            }
        }
    } else if (payload.settings.isNotEmpty()) {
        val dto = payload.settings.first()
        val entity = SettingsEntity(
            id = SettingsEntity.SINGLETON_ID,
            userName = dto.userName.ifBlank { "Enzo" },
            darkTheme = dto.darkTheme,
            declaredBalanceCents = dto.declaredBalanceCents,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
        newSettings.add(entity)
        settingsStats.newRecords = 1
        settingsStats.inserted = 1
        if (payload.settings.size > 1) {
            settingsStats.singletonSkipped = payload.settings.size - 1
        }
    }
    perEntity.add(settingsStats.build(isDryRun))

    val localRoutine = storage.getRoutineSettings()
    val routineStats = TableStatsBuilder(
        "routine_assistant_settings",
        "Configurações de rotina",
        payload.routineSettings.size
    )
    val newRoutineSettings = mutableListOf<RoutineAssistantSettingsEntity>()
    if (localRoutine.isNotEmpty()) {
        val local = localRoutine.first()
        payload.routineSettings.forEach { dto ->
            routineStats.singletonSkipped++
            val incoming = normalizeRoutineSettings(dto, local.createdAt, local.updatedAt)
            if (incoming == local) {
                routineStats.alreadyExisting++
            } else {
                routineStats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = "routine_assistant_settings",
                        recordId = RoutineAssistantSettingsEntity.SINGLETON_ID,
                        kind = MergeIssueKind.SINGLETON_PRESERVED,
                        reason = "Configuração de rotina/notificações preservada localmente."
                    )
                )
            }
        }
    } else if (payload.routineSettings.isNotEmpty()) {
        val dto = payload.routineSettings.first()
        val entity = normalizeRoutineSettings(
            dto = dto,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
        newRoutineSettings.add(entity)
        routineStats.newRecords = 1
        routineStats.inserted = 1
        if (payload.routineSettings.size > 1) {
            routineStats.singletonSkipped = payload.routineSettings.size - 1
        }
    }
    perEntity.add(routineStats.build(isDryRun))

    val localPers = storage.getPersonalizationSettings()
    val persStats = TableStatsBuilder(
        "personalization_settings",
        "Personalização do painel",
        payload.personalizationSettings.size
    )
    val newPersonalizationSettings = mutableListOf<PersonalizationSettingsEntity>()
    if (localPers.isNotEmpty()) {
        val local = localPers.first()
        payload.personalizationSettings.forEach { dto ->
            persStats.singletonSkipped++
            val incoming = normalizePersonalization(dto, local.createdAt, local.updatedAt)
            if (incoming == local) {
                persStats.alreadyExisting++
            } else {
                persStats.conflicts++
                issues.add(
                    MergeIssueItem(
                        tableName = "personalization_settings",
                        recordId = PersonalizationSettingsEntity.SINGLETON_ID,
                        kind = MergeIssueKind.SINGLETON_PRESERVED,
                        reason = "Personalização do dashboard preservada localmente."
                    )
                )
            }
        }
    } else if (payload.personalizationSettings.isNotEmpty()) {
        val dto = payload.personalizationSettings.first()
        val entity = normalizePersonalization(
            dto = dto,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
        )
        newPersonalizationSettings.add(entity)
        persStats.newRecords = 1
        persStats.inserted = 1
        if (payload.personalizationSettings.size > 1) {
            persStats.singletonSkipped = payload.personalizationSettings.size - 1
        }
    }
    perEntity.add(persStats.build(isDryRun))

    // 2. Level 0 — Sem dependências estrangeiras
    val localCategories = storage.getCategories()
    val validCategoryIds = localCategories.map { it.id }.toMutableSet()
    val newCategories = mergeSimpleTable(
        tableName = "categories",
        label = "Categorias",
        dtos = payload.categories,
        localItems = localCategories,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        isBasicValid = { it.name.isNotBlank() },
        toEntity = { dto ->
            CategoryEntity(
                id = dto.id.trim(),
                name = dto.name.trim(),
                colorHex = dto.colorHex.ifBlank { "#9A9A9A" },
                scope = CategoryScope.fromStringOrDefault(dto.scope),
                isDefault = dto.isDefault,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )
    validCategoryIds.addAll(newCategories.map { it.id })

    val localCards = storage.getCreditCards()
    val validCardIds = localCards.map { it.id }.toMutableSet()
    val newCards = mergeSimpleTable(
        tableName = "credit_cards",
        label = "Cartões de crédito",
        dtos = payload.creditCards,
        localItems = localCards,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        isBasicValid = { it.name.isNotBlank() },
        toEntity = { dto ->
            CreditCardEntity(
                id = dto.id.trim(),
                name = dto.name.trim(),
                institution = dto.institution,
                totalLimitCents = dto.totalLimitCents,
                availableLimitCents = dto.availableLimitCents,
                closingDay = dto.closingDay.coerceIn(1, 31),
                dueDay = dto.dueDay.coerceIn(1, 31),
                colorHex = dto.colorHex.ifBlank { "#9A9A9A" },
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )
    validCardIds.addAll(newCards.map { it.id })

    val localLoans = storage.getLoans()
    val newLoans = mergeSimpleTable(
        tableName = "loans",
        label = "Empréstimos",
        dtos = payload.loans,
        localItems = localLoans,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        isBasicValid = {
            it.creditor.isNotBlank() &&
                it.installmentsTotal >= 1 &&
                it.originalAmountCents >= 0L &&
                it.contractedAmountCents >= 0L &&
                it.remainingBalanceCents >= 0L
        },
        toEntity = { dto ->
            LoanEntity(
                id = dto.id.trim(),
                creditor = dto.creditor.trim(),
                originalAmountCents = dto.originalAmountCents,
                contractedAmountCents = dto.contractedAmountCents,
                installmentsTotal = dto.installmentsTotal.coerceAtLeast(1),
                installmentAmountCents = dto.installmentAmountCents,
                paidInstallments = dto.paidInstallments.coerceAtLeast(0),
                nextDueAt = dto.nextDueAt,
                remainingBalanceCents = dto.remainingBalanceCents.coerceAtLeast(0L),
                finalDateAt = dto.finalDateAt,
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )

    val localQuotes = storage.getQuotes()
    val newQuotes = mergeSimpleTable(
        tableName = "quotes",
        label = "Frases",
        dtos = payload.quotes,
        localItems = localQuotes,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        isBasicValid = { it.text.isNotBlank() },
        toEntity = { dto ->
            QuoteEntity(
                id = dto.id.trim(),
                text = dto.text.trim(),
                author = dto.author.trim(),
                isActive = dto.isActive,
                lastShownDateIso = dto.lastShownDateIso,
                shownCount = dto.shownCount.coerceAtLeast(0),
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )

    val localBriefings = storage.getBriefingHistory()
    val newBriefings = mergeTableWithNaturalKey(
        tableName = "briefing_history",
        label = "Histórico de briefings",
        dtos = payload.briefingHistory,
        localItems = localBriefings,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        naturalKeyOf = { entity -> entity.briefingType to entity.dateIso },
        isBasicValid = { it.dateIso.isNotBlank() },
        toEntity = { dto ->
            BriefingHistoryEntity(
                id = dto.id.trim(),
                briefingType = BriefingType.fromStringOrDefault(dto.briefingType),
                dateIso = dto.dateIso.trim(),
                summaryText = dto.summaryText,
                tasksCount = dto.tasksCount.coerceAtLeast(0),
                appointmentsCount = dto.appointmentsCount.coerceAtLeast(0),
                billsDueCount = dto.billsDueCount.coerceAtLeast(0),
                overdueCount = dto.overdueCount.coerceAtLeast(0),
                reviewedAt = dto.reviewedAt,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )

    val localAudits = storage.getAuditHistory()
    val newAudits = mergeSimpleTable(
        tableName = "audit_history",
        label = "Auditoria",
        dtos = payload.auditHistory,
        localItems = localAudits,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        isBasicValid = { it.entityType.isNotBlank() && it.action.isNotBlank() },
        toEntity = { dto ->
            AuditHistoryEntity(
                id = dto.id.trim(),
                entityType = dto.entityType,
                entityId = dto.entityId,
                action = dto.action,
                summary = dto.summary,
                occurredAt = if (dto.occurredAt > 0L) dto.occurredAt else now,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )

    val localErrors = storage.getErrorLogs()
    val newErrors = mergeSimpleTable(
        tableName = "error_logs",
        label = "Logs de erro",
        dtos = payload.errorLogs,
        localItems = localErrors,
        idOf = { it.id.trim() },
        localIdOf = { it.id },
        isBasicValid = { it.message.isNotBlank() },
        toEntity = { dto ->
            ErrorLogEntity(
                id = dto.id.trim(),
                source = dto.source.ifBlank { "Backup" },
                message = dto.message,
                stackTrace = dto.stackTrace,
                occurredAt = if (dto.occurredAt > 0L) dto.occurredAt else now,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
        },
        normalizeForCompare = { it.copy(createdAt = 0L, updatedAt = 0L) },
        issues = issues,
        perEntity = perEntity
    )

    return SingletonsAndLevel0PlanSlice(
        settings = newSettings,
        routineSettings = newRoutineSettings,
        personalizationSettings = newPersonalizationSettings,
        categories = newCategories,
        creditCards = newCards,
        loans = newLoans,
        quotes = newQuotes,
        briefingHistory = newBriefings,
        auditHistory = newAudits,
        errorLogs = newErrors,
        validCategoryIds = validCategoryIds,
        validCardIds = validCardIds
    )
}
