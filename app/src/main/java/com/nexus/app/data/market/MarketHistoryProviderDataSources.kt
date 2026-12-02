package com.nexus.app.data.market

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketHistoryGranularity
import com.nexus.app.domain.model.MarketHistoryRange
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class BcbOlindaHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val todayProvider: () -> LocalDate = DateTimeUtils::todayLocalDate
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        (asset.code == MarketAssetCatalog.USD_BRL_CODE || asset.code == MarketAssetCatalog.EUR_BRL_CODE) &&
            range != MarketHistoryRange.D1

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        if (!supports(asset, range)) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "PTAX histórico indisponível para ${asset.code} (${range.key})"
            )
        }
        val lookbackDays = if (range == MarketHistoryRange.W1) 9L else range.calendarDays.toLong()
        val endDate = todayProvider()
        val startDate = endDate.minusDays(lookbackDays)
        val startParam = startDate.format(OLINDA_DATE_FORMATTER)
        val endParam = endDate.format(OLINDA_DATE_FORMATTER)

        val url = if (asset.code == MarketAssetCatalog.USD_BRL_CODE) {
            "https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata/" +
                "CotacaoDolarPeriodo(dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)" +
                "?@dataInicial='$startParam'&@dataFinalCotacao='$endParam'" +
                "&\$top=400&\$orderby=dataHoraCotacao%20asc&\$format=json"
        } else {
            "https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata/" +
                "CotacaoMoedaPeriodo(moeda=@moeda,dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)" +
                "?@moeda='${asset.baseSymbol}'&@dataInicial='$startParam'&@dataFinalCotacao='$endParam'" +
                "&\$filter=contains(tipoBoletim,'Fechamento')&\$top=400&\$orderby=dataHoraCotacao%20asc&\$format=json"
        }

        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "Banco Central (PTAX)")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseBcbOlindaHistory(response.body, asset, range, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "Banco Central (PTAX)")
        }
    }

    companion object {
        private val OLINDA_DATE_FORMATTER = DateTimeFormatter.ofPattern("MM-dd-yyyy", Locale.US)
    }
}

class AwesomeApiDailyHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        (asset.code == MarketAssetCatalog.USD_BRL_CODE || asset.code == MarketAssetCatalog.EUR_BRL_CODE) &&
            range != MarketHistoryRange.D1

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        if (!supports(asset, range)) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "AwesomeAPI histórico indisponível para ${asset.code} (${range.key})"
            )
        }
        val daysCount = when (range) {
            MarketHistoryRange.W1 -> 7
            MarketHistoryRange.M1 -> 30
            MarketHistoryRange.M3 -> 90
            MarketHistoryRange.M6 -> 180
            MarketHistoryRange.Y1 -> 360
            MarketHistoryRange.D1 -> 7
        }
        val url = "https://economia.awesomeapi.com.br/json/daily/${asset.code}/$daysCount"
        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "AwesomeAPI")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseAwesomeApiDailyHistory(response.body, asset, range, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "AwesomeAPI")
        }
    }
}

class FrankfurterHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val todayProvider: () -> LocalDate = DateTimeUtils::todayLocalDate
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        (asset.code == MarketAssetCatalog.USD_BRL_CODE || asset.code == MarketAssetCatalog.EUR_BRL_CODE) &&
            range != MarketHistoryRange.D1

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        if (!supports(asset, range)) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Frankfurter histórico indisponível para ${asset.code} (${range.key})"
            )
        }
        val lookbackDays = if (range == MarketHistoryRange.W1) 9L else range.calendarDays.toLong()
        val endDate = todayProvider()
        val startDate = endDate.minusDays(lookbackDays)
        val url = "https://api.frankfurter.app/$startDate..$endDate?from=${asset.baseSymbol}&to=${asset.quoteSymbol}"

        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "Frankfurter (BCE)")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseFrankfurterHistory(response.body, asset, range, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "Frankfurter (BCE)")
        }
    }
}

class CoinGeckoHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        MarketHistoryParsers.coinGeckoIdFor(asset.code) != null

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        val coinId = MarketHistoryParsers.coinGeckoIdFor(asset.code)
            ?: return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela CoinGecko: ${asset.code}"
            )
        val url = "https://api.coingecko.com/api/v3/coins/$coinId/market_chart" +
            "?vs_currency=${asset.quoteSymbol.lowercase(Locale.US)}&days=${range.calendarDays}"

        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "CoinGecko")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseCoinGeckoMarketChart(response.body, asset, range, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "CoinGecko")
        }
    }
}

class OkxHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        asset.code in setOf(
            MarketAssetCatalog.BTC_BRL_CODE,
            MarketAssetCatalog.ETH_BRL_CODE,
            MarketAssetCatalog.SOL_BRL_CODE
        )

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        if (!supports(asset, range)) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela OKX: ${asset.code}"
            )
        }
        val (bar, limit, granularity) = when (range) {
            MarketHistoryRange.D1 -> Triple("15m", 96, MarketHistoryGranularity.INTRADAY)
            MarketHistoryRange.W1 -> Triple("1H", 168, MarketHistoryGranularity.INTRADAY)
            MarketHistoryRange.M1 -> Triple("4H", 180, MarketHistoryGranularity.INTRADAY)
            MarketHistoryRange.M3 -> Triple("1D", 90, MarketHistoryGranularity.DAILY)
            MarketHistoryRange.M6 -> Triple("1D", 180, MarketHistoryGranularity.DAILY)
            MarketHistoryRange.Y1 -> Triple("1D", 300, MarketHistoryGranularity.DAILY)
        }
        val url = "https://www.okx.com/api/v5/market/candles?instId=${asset.code}&bar=$bar&limit=$limit"
        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "OKX Spot")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseOkxCandles(response.body, asset, range, granularity, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "OKX Spot")
        }
    }
}

class BrapiHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        asset.code in setOf(
            MarketAssetCatalog.PETR4_CODE,
            MarketAssetCatalog.VALE3_CODE,
            MarketAssetCatalog.ITUB4_CODE
        )

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        if (!supports(asset, range)) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado sem token na brapi.dev: ${asset.code}"
            )
        }
        val (brapiRange, interval, granularity) = when (range) {
            MarketHistoryRange.D1 -> Triple("1d", "15m", MarketHistoryGranularity.INTRADAY)
            MarketHistoryRange.W1 -> Triple("5d", "1h", MarketHistoryGranularity.INTRADAY)
            MarketHistoryRange.M1 -> Triple("1mo", "1d", MarketHistoryGranularity.DAILY)
            MarketHistoryRange.M3 -> Triple("3mo", "1d", MarketHistoryGranularity.DAILY)
            MarketHistoryRange.M6 -> Triple("6mo", "1d", MarketHistoryGranularity.DAILY)
            MarketHistoryRange.Y1 -> Triple("1y", "1d", MarketHistoryGranularity.DAILY)
        }
        val url = "https://brapi.dev/api/quote/${asset.ticker}?range=$brapiRange&interval=$interval"
        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "brapi.dev")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseBrapiHistorical(response.body, asset, range, granularity, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "brapi.dev")
        }
    }
}

class B3FluctuationHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        range == MarketHistoryRange.D1 && asset.code in setOf(
            MarketAssetCatalog.IBOV_CODE,
            MarketAssetCatalog.PETR4_CODE,
            MarketAssetCatalog.VALE3_CODE,
            MarketAssetCatalog.ITUB4_CODE
        )

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        if (!supports(asset, range)) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "B3 Flutuação Diária disponível apenas para 1D em ativos B3"
            )
        }
        val url = "https://cotacao.b3.com.br/mds/api/v1/DailyFluctuationHistory/${asset.ticker}"
        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "B3 (Pregão Público)")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseB3DailyFluctuation(response.body, asset, clock())
        } else {
            mapHistoryHttpFailure(response.statusCode, "B3 (Pregão Público)")
        }
    }
}

class NasdaqHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val todayProvider: () -> LocalDate = DateTimeUtils::todayLocalDate
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        (asset.code == MarketAssetCatalog.IXIC_CODE || asset.code == MarketAssetCatalog.MELI_CODE) &&
            range != MarketHistoryRange.W1

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        val target = when (asset.code) {
            MarketAssetCatalog.IXIC_CODE -> "COMP" to "index"
            MarketAssetCatalog.MELI_CODE -> "MELI" to "stocks"
            else -> return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado na Nasdaq: ${asset.code}"
            )
        }
        if (range == MarketHistoryRange.W1) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Nasdaq não oferece endpoint dedicado 1W intradiário para ${asset.code}"
            )
        }

        val headers = mapOf(
            "Origin" to "https://www.nasdaq.com",
            "Referer" to "https://www.nasdaq.com/"
        )

        return if (range == MarketHistoryRange.D1) {
            val url = "https://api.nasdaq.com/api/quote/${target.first}/chart?assetclass=${target.second}"
            val response = transport.get(url, headers).getOrElse { err ->
                return mapHistoryExceptionToFailure(err, "Nasdaq")
            }
            if (response.statusCode in 200..299) {
                MarketHistoryParsers.parseNasdaqChart(response.body, asset, clock())
            } else {
                mapHistoryHttpFailure(response.statusCode, "Nasdaq")
            }
        } else {
            val endDate = todayProvider()
            val startDate = endDate.minusDays(range.calendarDays.toLong())
            val url = "https://api.nasdaq.com/api/quote/${target.first}/historical" +
                "?assetclass=${target.second}&fromdate=$startDate&limit=300&todate=$endDate"
            val response = transport.get(url, headers).getOrElse { err ->
                return mapHistoryExceptionToFailure(err, "Nasdaq")
            }
            if (response.statusCode in 200..299) {
                MarketHistoryParsers.parseNasdaqHistoricalTable(response.body, asset, range, clock())
            } else {
                mapHistoryHttpFailure(response.statusCode, "Nasdaq")
            }
        }
    }
}

class CnbcHistoryDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val todayProvider: () -> LocalDate = DateTimeUtils::todayLocalDate
) : MarketHistoryRemoteDataSource {

    private data class CnbcTarget(val symbol: String, val zoneId: ZoneId)

    private val targets = mapOf(
        MarketAssetCatalog.IBOV_CODE to CnbcTarget(".BVSP", DateTimeUtils.ZONE_SAO_PAULO),
        MarketAssetCatalog.SPX_CODE to CnbcTarget(".SPX", ZoneId.of("America/New_York")),
        MarketAssetCatalog.IXIC_CODE to CnbcTarget(".IXIC", ZoneId.of("America/New_York")),
        MarketAssetCatalog.MELI_CODE to CnbcTarget("MELI", ZoneId.of("America/New_York"))
    )

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        asset.code in targets

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        val target = targets[asset.code]
            ?: return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela CNBC: ${asset.code}"
            )

        val endDate = todayProvider()
        val (barType, lookbackDays, granularity, latestOnly) = when (range) {
            MarketHistoryRange.D1 -> Quad("30M", 6L, MarketHistoryGranularity.INTRADAY, true)
            MarketHistoryRange.W1 -> Quad("1H", 7L, MarketHistoryGranularity.INTRADAY, false)
            MarketHistoryRange.M1 -> Quad("1D", 30L, MarketHistoryGranularity.DAILY, false)
            MarketHistoryRange.M3 -> Quad("1D", 90L, MarketHistoryGranularity.DAILY, false)
            MarketHistoryRange.M6 -> Quad("1D", 180L, MarketHistoryGranularity.DAILY, false)
            MarketHistoryRange.Y1 -> Quad("1D", 365L, MarketHistoryGranularity.DAILY, false)
        }
        val startDate = endDate.minusDays(lookbackDays)
        val startParam = "${startDate.format(BASIC_DATE_FMT)}000000"
        val endParam = "${endDate.format(BASIC_DATE_FMT)}235959"
        val url = "https://ts-api.cnbc.com/harmony/app/bars/${target.symbol}/$barType/" +
            "$startParam/$endParam/adjusted/EST5EDT.json"

        val response = transport.get(url).getOrElse { err ->
            return mapHistoryExceptionToFailure(err, "CNBC Market")
        }
        return if (response.statusCode in 200..299) {
            MarketHistoryParsers.parseCnbcBars(
                jsonBody = response.body,
                asset = asset,
                range = range,
                granularity = granularity,
                marketZone = target.zoneId,
                latestSessionOnly = latestOnly,
                fetchedAtEpochMs = clock()
            )
        } else {
            mapHistoryHttpFailure(response.statusCode, "CNBC Market")
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        private val BASIC_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
    }
}
