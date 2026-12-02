package com.nexus.app.data.backup

import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketAlertRules
import com.nexus.app.domain.model.MarketAlertStatus
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteCalculations
import java.util.UUID

internal fun applyMarketConfigWithRollbackImpl(
    watchlistRepo: MarketWatchlistRepository?,
    alertRepo: MarketAlertRepository?,
    validatedFavorites: List<String>?,
    validatedAlerts: List<MarketPriceAlert>?
): Triple<Int, Int, Boolean> {
    if (watchlistRepo == null && alertRepo == null) {
        return Triple(0, 0, false)
    }

    val previousFavorites = watchlistRepo?.favoriteCodes?.value
    val previousAlerts = alertRepo?.alerts?.value
    var favoritesApplied = false
    var alertsApplied = false
    var restoredFavoritesCount = 0
    var restoredAlertsCount = 0

    try {
        if (validatedFavorites != null && watchlistRepo != null) {
            restoredFavoritesCount = watchlistRepo.replaceAllFavorites(validatedFavorites).size
            favoritesApplied = true
        }
        if (validatedAlerts != null && alertRepo != null) {
            restoredAlertsCount = alertRepo.replaceAllAlerts(validatedAlerts).size
            alertsApplied = true
        }
    } catch (ex: Exception) {
        rollbackMarketConfigImpl(
            watchlistRepo = watchlistRepo,
            alertRepo = alertRepo,
            previousFavorites = if (favoritesApplied) previousFavorites else null,
            previousAlerts = if (alertsApplied) previousAlerts else null
        )
        throw ex
    }

    val applied = (validatedFavorites != null && watchlistRepo != null) ||
        (validatedAlerts != null && alertRepo != null)
    return Triple(restoredFavoritesCount, restoredAlertsCount, applied)
}

internal fun rollbackMarketConfigImpl(
    watchlistRepo: MarketWatchlistRepository?,
    alertRepo: MarketAlertRepository?,
    previousFavorites: List<String>?,
    previousAlerts: List<MarketPriceAlert>?
) {
    if (watchlistRepo != null && previousFavorites != null) {
        runCatching { watchlistRepo.replaceAllFavorites(previousFavorites) }
    }
    if (alertRepo != null && previousAlerts != null) {
        runCatching { alertRepo.replaceAllAlerts(previousAlerts) }
    }
}

internal fun sanitizeFavoriteCodesImpl(codes: List<String>): List<String> =
    codes
        .map { it.trim() }
        .filter { MarketAssetCatalog.findByCode(it) != null }
        .distinct()

internal fun sanitizePriceAlertsImpl(
    dtos: List<MarketPriceAlertBackupDto>,
    fallbackNowEpochMs: Long
): List<MarketPriceAlert> {
    return dtos.mapNotNull { dto ->
        val code = dto.assetCode.trim()
        val descriptor = MarketAssetCatalog.findByCode(code) ?: return@mapNotNull null
        val condition = runCatching {
            MarketAlertCondition.valueOf(dto.condition.trim())
        }.getOrNull() ?: return@mapNotNull null

        if (!MarketQuoteCalculations.isValidPositiveRate(dto.targetPrice)) {
            return@mapNotNull null
        }

        val declaredUnit = dto.currencyOrUnit.trim()
        if (declaredUnit.isNotEmpty()) {
            val expectedUnit = MarketAlertRules.unitLabelFor(descriptor)
            val matchesUnit = declaredUnit.equals(expectedUnit, ignoreCase = true) ||
                (!descriptor.isPointsUnit && declaredUnit.equals(descriptor.quoteSymbol, ignoreCase = true))
            if (!matchesUnit) return@mapNotNull null
        }

        val id = dto.id.trim().ifBlank { UUID.randomUUID().toString() }
        val createdAt = if (dto.createdAtEpochMs > 0L) dto.createdAtEpochMs else fallbackNowEpochMs
        val updatedAt = when {
            dto.updatedAtEpochMs >= createdAt -> dto.updatedAtEpochMs
            dto.updatedAtEpochMs > 0L -> dto.updatedAtEpochMs
            else -> createdAt
        }

        val parsedStatus = runCatching {
            MarketAlertStatus.valueOf(dto.status.trim())
        }.getOrNull()

        // Regra segura para estados inválidos/inconsistentes:
        // - Status desconhecido -> PAUSED (evita disparo indevido após restauração).
        // - WAITING com isActive=false -> PAUSED (respeita inatividade sem notificar).
        val resolvedStatus = when {
            parsedStatus == null -> MarketAlertStatus.PAUSED
            parsedStatus == MarketAlertStatus.WAITING && !dto.isActive -> MarketAlertStatus.PAUSED
            else -> parsedStatus
        }

        val validTriggeredAt = dto.triggeredAtEpochMs?.takeIf { it > 0L }
        val validTriggeredPrice = dto.triggeredPrice?.takeIf {
            MarketQuoteCalculations.isValidPositiveRate(it)
        }
        val validTriggeredSource = dto.triggeredQuoteSource?.trim()?.takeIf { it.isNotEmpty() }
        val validTriggeredQuoteTs = dto.triggeredQuoteTimestampEpochMs?.takeIf { it > 0L }
        val validLastEvaluatedTs = dto.lastEvaluatedQuoteFetchedAtEpochMs?.takeIf { it > 0L }

        when (resolvedStatus) {
            MarketAlertStatus.TRIGGERED -> MarketPriceAlert(
                id = id,
                assetCode = descriptor.code,
                condition = condition,
                targetPrice = dto.targetPrice,
                isActive = false,
                status = MarketAlertStatus.TRIGGERED,
                createdAtEpochMs = createdAt,
                updatedAtEpochMs = updatedAt,
                triggeredAtEpochMs = validTriggeredAt ?: updatedAt,
                triggeredPrice = validTriggeredPrice,
                triggeredQuoteSource = validTriggeredSource,
                triggeredQuoteTimestampEpochMs = validTriggeredQuoteTs,
                awaitingConditionReset = false,
                lastEvaluatedQuoteFetchedAtEpochMs = validLastEvaluatedTs
            )

            MarketAlertStatus.PAUSED -> MarketPriceAlert(
                id = id,
                assetCode = descriptor.code,
                condition = condition,
                targetPrice = dto.targetPrice,
                isActive = false,
                status = MarketAlertStatus.PAUSED,
                createdAtEpochMs = createdAt,
                updatedAtEpochMs = updatedAt,
                triggeredAtEpochMs = validTriggeredAt,
                triggeredPrice = validTriggeredPrice,
                triggeredQuoteSource = validTriggeredSource,
                triggeredQuoteTimestampEpochMs = validTriggeredQuoteTs,
                awaitingConditionReset = false,
                lastEvaluatedQuoteFetchedAtEpochMs = validLastEvaluatedTs
            )

            MarketAlertStatus.WAITING -> MarketPriceAlert(
                id = id,
                assetCode = descriptor.code,
                condition = condition,
                targetPrice = dto.targetPrice,
                isActive = true,
                status = MarketAlertStatus.WAITING,
                createdAtEpochMs = createdAt,
                updatedAtEpochMs = updatedAt,
                triggeredAtEpochMs = validTriggeredAt,
                triggeredPrice = validTriggeredPrice,
                triggeredQuoteSource = validTriggeredSource,
                triggeredQuoteTimestampEpochMs = validTriggeredQuoteTs,
                awaitingConditionReset = dto.awaitingConditionReset,
                lastEvaluatedQuoteFetchedAtEpochMs = validLastEvaluatedTs
            )
        }
    }.distinctBy { it.id }
}
