package com.nexus.app.data.market

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketQuoteCalculations
import com.nexus.app.domain.model.MarketQuoteSnapshot
import com.nexus.app.domain.model.QuoteModality
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val marketQuoteJson = Json { ignoreUnknownKeys = true }

private val saoPauloDateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

private val coinGeckoIdByAssetCode = mapOf(
    MarketAssetCatalog.BTC_BRL_CODE to "bitcoin",
    MarketAssetCatalog.ETH_BRL_CODE to "ethereum",
    MarketAssetCatalog.SOL_BRL_CODE to "solana"
)

private data class PtaxEntry(
    val buy: Double?,
    val sell: Double,
    val timestampEpochMs: Long,
    val localDate: LocalDate
)

internal fun parseAwesomeApiPairImpl(
    jsonBody: String,
    asset: MarketAssetCatalog.AssetDescriptor,
    fetchedAtEpochMs: Long
): RemoteQuoteFetchResult {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta JSON inválida da AwesomeAPI"
        )
    return parseAwesomeApiObject(root, asset, fetchedAtEpochMs)
}

internal fun parseAwesomeApiBatchImpl(
    jsonBody: String,
    assets: List<MarketAssetCatalog.AssetDescriptor>,
    fetchedAtEpochMs: Long
): Map<String, RemoteQuoteFetchResult> {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return assets.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "Resposta JSON inválida da AwesomeAPI"
            )
        }

    return assets.associate { asset ->
        asset.code to parseAwesomeApiObject(root, asset, fetchedAtEpochMs)
    }
}

private fun parseAwesomeApiObject(
    root: JsonObject,
    asset: MarketAssetCatalog.AssetDescriptor,
    fetchedAtEpochMs: Long
): RemoteQuoteFetchResult {
    val compactKey = "${asset.baseSymbol}${asset.quoteSymbol}"
    val pairObject = (root[compactKey] as? JsonObject)
        ?: (root[asset.code] as? JsonObject)
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Par $compactKey ausente na resposta da AwesomeAPI"
        )

    val bid = parseQuoteDoubleField(pairObject, "bid")
    if (!MarketQuoteCalculations.isValidPositiveRate(bid)) {
        return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Cotação de compra inválida na AwesomeAPI para ${asset.code}"
        )
    }
    val validBid = bid!!

    val ask = parseQuoteDoubleField(pairObject, "ask")
        ?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
    val pctChange = parseQuoteDoubleField(pairObject, "pctChange")
        ?.takeIf { it.isFinite() }

    val previousClose = pctChange?.let { pct ->
        val factor = 1.0 + (pct / 100.0)
        if (factor > 0.0) (validBid / factor).takeIf { it.isFinite() && it > 0.0 } else null
    }

    val timestampRaw = (pairObject["timestamp"] as? JsonPrimitive)?.contentOrNull?.trim()?.toLongOrNull()
    val createDateRaw = (pairObject["create_date"] as? JsonPrimitive)?.contentOrNull?.trim()
    val sourceTimestampMs = when {
        timestampRaw != null && timestampRaw > 0L -> {
            if (timestampRaw < 10_000_000_000L) timestampRaw * 1000L else timestampRaw
        }
        !createDateRaw.isNullOrBlank() -> parseSaoPauloTimestampInternal(createDateRaw) ?: fetchedAtEpochMs
        else -> fetchedAtEpochMs
    }

    return RemoteQuoteFetchResult.Success(
        MarketQuoteSnapshot(
            assetCode = asset.code,
            category = asset.category,
            baseCurrency = asset.baseSymbol,
            quoteCurrency = asset.quoteSymbol,
            modality = QuoteModality.COMMERCIAL,
            price = validBid,
            bidPrice = validBid,
            askPrice = ask,
            previousClose = previousClose,
            changePercent = pctChange,
            variationPeriodLabel = if (pctChange != null) "Dia" else null,
            trend = MarketQuoteCalculations.computeTrend(pctChange),
            sourceName = "AwesomeAPI",
            sourceTimestampEpochMs = sourceTimestampMs,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    )
}

internal fun parseBcbOlindaPtaxImpl(
    jsonBody: String,
    asset: MarketAssetCatalog.AssetDescriptor,
    fetchedAtEpochMs: Long
): RemoteQuoteFetchResult {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta JSON inválida do Banco Central (PTAX)"
        )

    val entriesArray = root["value"] as? JsonArray
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Campo value ausente na resposta do Banco Central (PTAX)"
        )

    val validEntries = entriesArray.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val sell = parseQuoteDoubleField(obj, "cotacaoVenda") ?: return@mapNotNull null
        if (!MarketQuoteCalculations.isValidPositiveRate(sell)) return@mapNotNull null

        val buy = parseQuoteDoubleField(obj, "cotacaoCompra")
            ?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
        val dateStr = (obj["dataHoraCotacao"] as? JsonPrimitive)?.contentOrNull?.trim()
            ?: return@mapNotNull null
        val ts = parseSaoPauloTimestampInternal(dateStr) ?: return@mapNotNull null
        val date = DateTimeUtils.toLocalDate(ts)
        PtaxEntry(
            buy = buy,
            sell = sell,
            timestampEpochMs = ts,
            localDate = date
        )
    }.sortedByDescending { it.timestampEpochMs }

    if (validEntries.isEmpty()) {
        return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Nenhuma cotação PTAX válida encontrada para ${asset.code}"
        )
    }

    val latest = validEntries.first()
    val previousDay = validEntries.firstOrNull { it.localDate.isBefore(latest.localDate) }
    val changePercent = MarketQuoteCalculations.computeChangePercent(
        currentPrice = latest.sell,
        previousPrice = previousDay?.sell
    )

    return RemoteQuoteFetchResult.Success(
        MarketQuoteSnapshot(
            assetCode = asset.code,
            category = asset.category,
            baseCurrency = asset.baseSymbol,
            quoteCurrency = asset.quoteSymbol,
            modality = QuoteModality.PTAX,
            price = latest.sell,
            bidPrice = latest.buy,
            askPrice = latest.sell,
            previousClose = previousDay?.sell,
            changePercent = changePercent,
            variationPeriodLabel = if (changePercent != null) "Diária" else null,
            trend = MarketQuoteCalculations.computeTrend(changePercent),
            sourceName = "Banco Central (PTAX)",
            sourceTimestampEpochMs = latest.timestampEpochMs,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    )
}

internal fun parseCoinGeckoPricesImpl(
    jsonBody: String,
    assets: List<MarketAssetCatalog.AssetDescriptor>,
    fetchedAtEpochMs: Long
): Map<String, RemoteQuoteFetchResult> {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return assets.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "Resposta JSON inválida da CoinGecko"
            )
        }

    return assets.associate { asset ->
        val coinId = coinGeckoIdByAssetCode[asset.code]
        if (coinId == null) {
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não mapeado na CoinGecko: ${asset.code}"
            )
        } else {
            val coinObj = root[coinId] as? JsonObject
            if (coinObj == null) {
                asset.code to RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.INVALID_RESPONSE,
                    detail = "Ativo $coinId ausente na resposta da CoinGecko"
                )
            } else {
                val priceBrl = parseQuoteDoubleField(coinObj, "brl")
                if (!MarketQuoteCalculations.isValidPositiveRate(priceBrl)) {
                    asset.code to RemoteQuoteFetchResult.Failure(
                        reason = FailureReason.INVALID_RESPONSE,
                        detail = "Preço BRL inválido na CoinGecko para ${asset.code}"
                    )
                } else {
                    val validPrice = priceBrl!!
                    val change24h = parseQuoteDoubleField(coinObj, "brl_24h_change")
                        ?.takeIf { it.isFinite() }
                    val previousClose = change24h?.let { pct ->
                        val factor = 1.0 + (pct / 100.0)
                        if (factor > 0.0) (validPrice / factor).takeIf { it.isFinite() && it > 0.0 } else null
                    }
                    val updatedSec = (coinObj["last_updated_at"] as? JsonPrimitive)
                        ?.contentOrNull?.trim()?.toLongOrNull()
                    val sourceTimestampMs = if (updatedSec != null && updatedSec > 0L) {
                        if (updatedSec < 10_000_000_000L) updatedSec * 1000L else updatedSec
                    } else {
                        fetchedAtEpochMs
                    }
                    asset.code to RemoteQuoteFetchResult.Success(
                        MarketQuoteSnapshot(
                            assetCode = asset.code,
                            category = asset.category,
                            baseCurrency = asset.baseSymbol,
                            quoteCurrency = asset.quoteSymbol,
                            modality = QuoteModality.SPOT,
                            price = validPrice,
                            previousClose = previousClose,
                            changePercent = change24h,
                            variationPeriodLabel = if (change24h != null) "24h" else null,
                            trend = MarketQuoteCalculations.computeTrend(change24h),
                            sourceName = "CoinGecko",
                            sourceTimestampEpochMs = sourceTimestampMs,
                            fetchedAtEpochMs = fetchedAtEpochMs
                        )
                    )
                }
            }
        }
    }
}

internal fun parseCoinPaprikaTickerImpl(
    jsonBody: String,
    asset: MarketAssetCatalog.AssetDescriptor,
    fetchedAtEpochMs: Long
): RemoteQuoteFetchResult {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta JSON inválida da CoinPaprika"
        )
    val quotesObj = root["quotes"] as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Objeto quotes ausente na resposta da CoinPaprika"
        )
    val brlObj = quotesObj["BRL"] as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Cotação BRL ausente na resposta da CoinPaprika"
        )
    val price = parseQuoteDoubleField(brlObj, "price")
    if (!MarketQuoteCalculations.isValidPositiveRate(price)) {
        return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Preço inválido na CoinPaprika para ${asset.code}"
        )
    }
    val validPrice = price!!
    val change24h = parseQuoteDoubleField(brlObj, "percent_change_24h")
        ?.takeIf { it.isFinite() }
    val previousClose = change24h?.let { pct ->
        val factor = 1.0 + (pct / 100.0)
        if (factor > 0.0) (validPrice / factor).takeIf { it.isFinite() && it > 0.0 } else null
    }
    val lastUpdatedIso = (root["last_updated"] as? JsonPrimitive)?.contentOrNull?.trim()
    val sourceTimestampMs = lastUpdatedIso
        ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        ?: fetchedAtEpochMs

    return RemoteQuoteFetchResult.Success(
        MarketQuoteSnapshot(
            assetCode = asset.code,
            category = asset.category,
            baseCurrency = asset.baseSymbol,
            quoteCurrency = asset.quoteSymbol,
            modality = QuoteModality.SPOT,
            price = validPrice,
            previousClose = previousClose,
            changePercent = change24h,
            variationPeriodLabel = if (change24h != null) "24h" else null,
            trend = MarketQuoteCalculations.computeTrend(change24h),
            sourceName = "CoinPaprika",
            sourceTimestampEpochMs = sourceTimestampMs,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    )
}

internal fun parseSaoPauloTimestampInternal(raw: String): Long? {
    val normalized = raw.trim().replace('T', ' ')
    val withoutFraction = normalized.substringBefore('.').trim()
    if (withoutFraction.length < 19) return null
    val candidate = withoutFraction.take(19)
    return runCatching {
        val ldt = LocalDateTime.parse(candidate, saoPauloDateTimeFormatter)
        ldt.atZone(DateTimeUtils.ZONE_SAO_PAULO).toInstant().toEpochMilli()
    }.getOrNull()
}

internal fun parseQuoteDoubleField(obj: JsonObject, key: String): Double? {
    val raw = (obj[key] as? JsonPrimitive)?.contentOrNull?.trim() ?: return null
    if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) return null
    return raw.replace(",", ".").toDoubleOrNull()
}
