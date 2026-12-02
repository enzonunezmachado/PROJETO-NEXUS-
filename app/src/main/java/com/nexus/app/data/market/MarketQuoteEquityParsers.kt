package com.nexus.app.data.market

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketQuoteCalculations
import com.nexus.app.domain.model.MarketQuoteSnapshot
import com.nexus.app.domain.model.QuoteModality
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val nasdaqDateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US)
private val nasdaqDateOnlyFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val cnbcDateOnlyFormatter =
    DateTimeFormatter.ofPattern("MM/dd/yy", Locale.US)
private val cnbcIsoDateFormatter =
    DateTimeFormatter.ISO_LOCAL_DATE
private val zoneNewYork: ZoneId = ZoneId.of("America/New_York")

internal fun parseB3InstrumentQuotationImpl(
    jsonBody: String,
    asset: MarketAssetCatalog.AssetDescriptor,
    fetchedAtEpochMs: Long
): RemoteQuoteFetchResult {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta JSON inválida da B3"
        )
    val statusCode = ((root["BizSts"] as? JsonObject)?.get("cd") as? JsonPrimitive)?.contentOrNull
    if (!statusCode.equals("OK", ignoreCase = true)) {
        return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Status inválido da B3 para ${asset.ticker}"
        )
    }
    val tradArray = root["Trad"] as? JsonArray
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Dados de negociação ausentes na B3 para ${asset.ticker}"
        )
    val firstTrad = tradArray.firstOrNull() as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Nenhuma cotação listada na B3 para ${asset.ticker}"
        )
    val scty = firstTrad["scty"] as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Estrutura scty ausente na B3 para ${asset.ticker}"
        )
    val qtn = scty["SctyQtn"] as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Estrutura SctyQtn ausente na B3 para ${asset.ticker}"
        )
    val price = parseQuoteDoubleField(qtn, "curPrc")
    if (!MarketQuoteCalculations.isValidPositiveRate(price)) {
        return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Preço inválido na B3 para ${asset.ticker}"
        )
    }
    val validPrice = price!!
    val pctChange = parseQuoteDoubleField(qtn, "prcFlcn")?.takeIf { it.isFinite() }
    val previousClose = pctChange?.let { pct ->
        val factor = 1.0 + (pct / 100.0)
        if (factor > 0.0) (validPrice / factor).takeIf { it.isFinite() && it > 0.0 } else null
    }
    val msgDateTime = ((root["Msg"] as? JsonObject)?.get("dtTm") as? JsonPrimitive)?.contentOrNull?.trim()
    val sourceTimestampMs = msgDateTime?.let(::parseSaoPauloTimestampInternal) ?: fetchedAtEpochMs

    return RemoteQuoteFetchResult.Success(
        MarketQuoteSnapshot(
            assetCode = asset.code,
            category = asset.category,
            baseCurrency = asset.ticker,
            quoteCurrency = asset.quoteSymbol,
            modality = QuoteModality.DELAYED,
            price = validPrice,
            previousClose = previousClose,
            changePercent = pctChange,
            variationPeriodLabel = if (pctChange != null) "Dia" else null,
            trend = MarketQuoteCalculations.computeTrend(pctChange),
            sourceName = "B3 (Cotação Pública)",
            sourceTimestampEpochMs = sourceTimestampMs,
            fetchedAtEpochMs = fetchedAtEpochMs,
            exchange = "B3",
            isDelayed = true,
            delayNotice = "Feed público da B3 com atraso aproximado de 15 min"
        )
    )
}

internal fun parseBrapiBatchImpl(
    jsonBody: String,
    assets: List<MarketAssetCatalog.AssetDescriptor>,
    fetchedAtEpochMs: Long
): Map<String, RemoteQuoteFetchResult> {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return assets.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "Resposta JSON inválida da brapi.dev"
            )
        }
    val resultsArray = root["results"] as? JsonArray
        ?: return assets.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "Campo results ausente na resposta da brapi.dev"
            )
        }
    val bySymbol = resultsArray.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val sym = (obj["symbol"] as? JsonPrimitive)?.contentOrNull?.trim()?.uppercase()
            ?: return@mapNotNull null
        sym to obj
    }.toMap()

    return assets.associate { asset ->
        val obj = bySymbol[asset.ticker.uppercase()]
        if (obj == null) {
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "Ativo ${asset.ticker} ausente na resposta da brapi.dev"
            )
        } else {
            val price = parseQuoteDoubleField(obj, "regularMarketPrice")
            if (!MarketQuoteCalculations.isValidPositiveRate(price)) {
                asset.code to RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.INVALID_RESPONSE,
                    detail = "Preço inválido na brapi.dev para ${asset.ticker}"
                )
            } else {
                val validPrice = price!!
                val currency = (obj["currency"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: asset.quoteSymbol
                val prevClose = parseQuoteDoubleField(obj, "regularMarketPreviousClose")
                    ?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
                val pctChange = parseQuoteDoubleField(obj, "regularMarketChangePercent")
                    ?.takeIf { it.isFinite() }
                    ?: MarketQuoteCalculations.computeChangePercent(validPrice, prevClose)
                val timeRaw = (obj["regularMarketTime"] as? JsonPrimitive)?.contentOrNull?.trim()
                val sourceTs = timeRaw?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
                    ?: fetchedAtEpochMs

                asset.code to RemoteQuoteFetchResult.Success(
                    MarketQuoteSnapshot(
                        assetCode = asset.code,
                        category = asset.category,
                        baseCurrency = asset.ticker,
                        quoteCurrency = currency,
                        modality = QuoteModality.EXCHANGE,
                        price = validPrice,
                        previousClose = prevClose,
                        changePercent = pctChange,
                        variationPeriodLabel = if (pctChange != null) "Dia" else null,
                        trend = MarketQuoteCalculations.computeTrend(pctChange),
                        sourceName = "brapi.dev (B3)",
                        sourceTimestampEpochMs = sourceTs,
                        fetchedAtEpochMs = fetchedAtEpochMs,
                        exchange = "B3",
                        isDelayed = false,
                        delayNotice = null
                    )
                )
            }
        }
    }
}

internal fun parseCnbcBatchImpl(
    jsonBody: String,
    assets: List<MarketAssetCatalog.AssetDescriptor>,
    symbolForAsset: (MarketAssetCatalog.AssetDescriptor) -> String?,
    fetchedAtEpochMs: Long
): Map<String, RemoteQuoteFetchResult> {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return assets.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "Resposta JSON inválida da CNBC"
            )
        }
    val quoteResult = root["FormattedQuoteResult"] as? JsonObject
    val quotesArray = quoteResult?.get("FormattedQuote") as? JsonArray
        ?: return assets.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.INVALID_RESPONSE,
                detail = "FormattedQuote ausente na resposta da CNBC"
            )
        }
    val bySymbol = quotesArray.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val sym = (obj["symbol"] as? JsonPrimitive)?.contentOrNull?.trim()?.uppercase()
            ?: return@mapNotNull null
        sym to obj
    }.toMap()

    return assets.associate { asset ->
        val providerSym = symbolForAsset(asset)?.uppercase()
        val obj = providerSym?.let { bySymbol[it] }
        if (obj == null) {
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo ${asset.ticker} não retornado pela CNBC"
            )
        } else {
            val lastRaw = (obj["last"] as? JsonPrimitive)?.contentOrNull
            val price = parseUsNumericTextInternal(lastRaw)
            if (!MarketQuoteCalculations.isValidPositiveRate(price)) {
                asset.code to RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.INVALID_RESPONSE,
                    detail = "Cotação inválida na CNBC para ${asset.ticker}"
                )
            } else {
                val validPrice = price!!
                val pctRaw = (obj["change_pct"] as? JsonPrimitive)?.contentOrNull
                val pctChange = parseUsChangePercentInternal(pctRaw)
                val netChange = parseUsChangeValueInternal((obj["change"] as? JsonPrimitive)?.contentOrNull)
                val prevDayClosing = parseUsNumericTextInternal(
                    (obj["previous_day_closing"] as? JsonPrimitive)?.contentOrNull
                )?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
                val computedPrev = netChange?.let { delta ->
                    (validPrice - delta).takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
                } ?: prevDayClosing

                val currencyCode = (obj["currencyCode"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: asset.quoteSymbol
                val rawExchange = (obj["exchange"] as? JsonPrimitive)?.contentOrNull?.trim()
                val resolvedExchange = normalizeExchangeNameInternal(rawExchange, asset.exchange)
                val realTime = (obj["realTime"] as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)
                val marketStatus = (obj["curmktstatus"] as? JsonPrimitive)?.contentOrNull?.trim()
                val isDelayedQuote = !realTime || marketStatus.equals("PRE_MKT", ignoreCase = true) ||
                    marketStatus.equals("POST_MKT", ignoreCase = true)
                val delayNotice = when {
                    !realTime -> "Dados com atraso ou último fechamento"
                    marketStatus.equals("PRE_MKT", ignoreCase = true) -> "Pré-mercado · referência último fechamento"
                    marketStatus.equals("POST_MKT", ignoreCase = true) -> "Pós-mercado · referência último fechamento"
                    else -> null
                }
                val modality = when {
                    isDelayedQuote -> QuoteModality.DELAYED
                    asset.category == AssetCategory.INDEX -> QuoteModality.INDEX
                    else -> QuoteModality.EXCHANGE
                }

                val timeZoneTag = (obj["timeZone"] as? JsonPrimitive)?.contentOrNull?.trim()
                val lastTimeDate = (obj["last_timedate"] as? JsonPrimitive)?.contentOrNull?.trim()
                val lastTimeIso = (obj["last_time"] as? JsonPrimitive)?.contentOrNull?.trim()
                val sourceTs = parseCnbcTimestampInternal(
                    lastTimeDate = lastTimeDate,
                    lastTimeIso = lastTimeIso,
                    timeZoneTag = timeZoneTag
                ) ?: fetchedAtEpochMs

                asset.code to RemoteQuoteFetchResult.Success(
                    MarketQuoteSnapshot(
                        assetCode = asset.code,
                        category = asset.category,
                        baseCurrency = asset.ticker,
                        quoteCurrency = currencyCode,
                        modality = modality,
                        price = validPrice,
                        previousClose = computedPrev,
                        changePercent = pctChange,
                        variationPeriodLabel = if (pctChange != null) "Dia" else null,
                        trend = MarketQuoteCalculations.computeTrend(pctChange),
                        sourceName = "CNBC Market",
                        sourceTimestampEpochMs = sourceTs,
                        fetchedAtEpochMs = fetchedAtEpochMs,
                        exchange = resolvedExchange,
                        isDelayed = isDelayedQuote,
                        delayNotice = delayNotice
                    )
                )
            }
        }
    }
}

internal fun parseNasdaqInfoImpl(
    jsonBody: String,
    asset: MarketAssetCatalog.AssetDescriptor,
    fetchedAtEpochMs: Long
): RemoteQuoteFetchResult {
    val root = runCatching { marketQuoteJson.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta JSON inválida da Nasdaq"
        )
    val data = root["data"] as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Campo data ausente na Nasdaq para ${asset.ticker}"
        )
    val primary = data["primaryData"] as? JsonObject
        ?: return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Dados primários ausentes na Nasdaq para ${asset.ticker}"
        )
    val price = parseUsNumericTextInternal((primary["lastSalePrice"] as? JsonPrimitive)?.contentOrNull)
    if (!MarketQuoteCalculations.isValidPositiveRate(price)) {
        return RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Preço inválido na Nasdaq para ${asset.ticker}"
        )
    }
    val validPrice = price!!
    val pctChange = parseUsChangePercentInternal((primary["percentageChange"] as? JsonPrimitive)?.contentOrNull)
    val keyStats = data["keyStats"] as? JsonObject
    val prevCloseFromStats = ((keyStats?.get("previousclose") as? JsonObject)
        ?.get("value") as? JsonPrimitive)?.contentOrNull?.let(::parseUsNumericTextInternal)
        ?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
    val netChange = parseUsChangeValueInternal((primary["netChange"] as? JsonPrimitive)?.contentOrNull)
    val prevClose = prevCloseFromStats ?: netChange?.let { delta ->
        (validPrice - delta).takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
    }
    val bidPrice = parseUsNumericTextInternal((primary["bidPrice"] as? JsonPrimitive)?.contentOrNull)
        ?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
    val askPrice = parseUsNumericTextInternal((primary["askPrice"] as? JsonPrimitive)?.contentOrNull)
        ?.takeIf { MarketQuoteCalculations.isValidPositiveRate(it) }
    val isRealTime = (primary["isRealTime"] as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)
    val marketStatus = (data["marketStatus"] as? JsonPrimitive)?.contentOrNull?.trim()
    val rawExchange = (data["exchange"] as? JsonPrimitive)?.contentOrNull?.trim()
    val resolvedExchange = normalizeExchangeNameInternal(rawExchange, asset.exchange)
    val lastTradeTs = (primary["lastTradeTimestamp"] as? JsonPrimitive)?.contentOrNull?.trim()
    val sourceTs = lastTradeTs?.let(::parseNasdaqTimestampInternal) ?: fetchedAtEpochMs

    val isDelayedQuote = !isRealTime
    val modality = when {
        isDelayedQuote -> QuoteModality.DELAYED
        asset.category == AssetCategory.INDEX -> QuoteModality.INDEX
        else -> QuoteModality.EXCHANGE
    }
    val delayNotice = when {
        !isRealTime -> "Cotação pública Nasdaq (fechamento ou atraso)"
        !marketStatus.isNullOrBlank() && !marketStatus.equals("Market Open", ignoreCase = true) ->
            "Status Nasdaq: $marketStatus"
        else -> null
    }

    return RemoteQuoteFetchResult.Success(
        MarketQuoteSnapshot(
            assetCode = asset.code,
            category = asset.category,
            baseCurrency = asset.ticker,
            quoteCurrency = asset.quoteSymbol,
            modality = modality,
            price = validPrice,
            bidPrice = bidPrice,
            askPrice = askPrice,
            previousClose = prevClose,
            changePercent = pctChange,
            variationPeriodLabel = if (pctChange != null) "Dia" else null,
            trend = MarketQuoteCalculations.computeTrend(pctChange),
            sourceName = "Nasdaq",
            sourceTimestampEpochMs = sourceTs,
            fetchedAtEpochMs = fetchedAtEpochMs,
            exchange = resolvedExchange,
            isDelayed = isDelayedQuote,
            delayNotice = delayNotice
        )
    )
}

internal fun parseUsNumericTextInternal(raw: String?): Double? {
    val text = raw?.trim() ?: return null
    if (text.isEmpty() || text.equals("null", ignoreCase = true) ||
        text.equals("N/A", ignoreCase = true) || text.equals("NA", ignoreCase = true) ||
        text.equals("UNCH", ignoreCase = true)
    ) {
        return null
    }
    val cleaned = text
        .replace("$", "")
        .replace("US$", "")
        .replace("R$", "")
        .replace(",", "")
        .replace("%", "")
        .replace(" ", "")
    return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
}

internal fun parseUsChangePercentInternal(raw: String?): Double? {
    val text = raw?.trim() ?: return null
    if (text.equals("UNCH", ignoreCase = true)) return 0.0
    return parseUsNumericTextInternal(text)
}

internal fun parseUsChangeValueInternal(raw: String?): Double? {
    val text = raw?.trim() ?: return null
    if (text.equals("UNCH", ignoreCase = true)) return 0.0
    return parseUsNumericTextInternal(text)
}

private fun parseCnbcTimestampInternal(
    lastTimeDate: String?,
    lastTimeIso: String?,
    timeZoneTag: String?
): Long? {
    val zone = when {
        timeZoneTag.equals("BET", ignoreCase = true) ||
            timeZoneTag.equals("BRT", ignoreCase = true) -> DateTimeUtils.ZONE_SAO_PAULO
        else -> zoneNewYork
    }
    if (!lastTimeDate.isNullOrBlank()) {
        val dateToken = lastTimeDate.trim().substringBefore(' ').trim()
        val parsedDate = runCatching { LocalDate.parse(dateToken, cnbcDateOnlyFormatter) }.getOrNull()
        if (parsedDate != null) {
            return parsedDate.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
        }
    }
    if (!lastTimeIso.isNullOrBlank()) {
        val isoParsed = runCatching { Instant.parse(lastTimeIso.trim()).toEpochMilli() }.getOrNull()
        if (isoParsed != null) return isoParsed
        val dateOnly = runCatching { LocalDate.parse(lastTimeIso.trim(), cnbcIsoDateFormatter) }.getOrNull()
        if (dateOnly != null) {
            return dateOnly.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
        }
    }
    return null
}

private fun parseNasdaqTimestampInternal(raw: String): Long? {
    val cleaned = raw
        .replace("Closed at ", "", ignoreCase = true)
        .replace(" ET", "", ignoreCase = true)
        .replace(" EST", "", ignoreCase = true)
        .replace(" EDT", "", ignoreCase = true)
        .trim()
    runCatching { LocalDateTime.parse(cleaned, nasdaqDateTimeFormatter) }.getOrNull()?.let { ldt ->
        return ldt.atZone(zoneNewYork).toInstant().toEpochMilli()
    }
    runCatching { LocalDate.parse(cleaned, nasdaqDateOnlyFormatter) }.getOrNull()?.let { date ->
        return date.atTime(LocalTime.NOON).atZone(zoneNewYork).toInstant().toEpochMilli()
    }
    return null
}

private fun normalizeExchangeNameInternal(rawExchange: String?, fallback: String?): String? {
    val trimmed = rawExchange?.trim()?.takeIf { it.isNotEmpty() } ?: return fallback
    return when {
        trimmed.equals("INDEX", ignoreCase = true) -> fallback ?: "Índice"
        trimmed.contains("Sao Paulo", ignoreCase = true) -> "B3"
        trimmed.equals("NASDAQ", ignoreCase = true) -> "Nasdaq"
        trimmed.startsWith("NASDAQ", ignoreCase = true) -> trimmed
        else -> trimmed
    }
}
