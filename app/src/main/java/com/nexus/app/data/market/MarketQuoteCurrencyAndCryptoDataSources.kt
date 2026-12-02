package com.nexus.app.data.market

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.MarketAssetCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class AwesomeApiUsdBrlDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code == MarketAssetCatalog.USD_BRL_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        if (!supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo ainda não habilitado nesta fonte: ${asset.code}"
            )
        }
        val response = transport.get(AWESOME_USD_BRL_URL).getOrElse { err ->
            return mapExceptionToFailure(err, "AwesomeAPI")
        }
        return when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseAwesomeApiUsdBrl(response.body, clock())
            429 -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.RATE_LIMITED,
                httpStatusCode = 429,
                detail = "Limite temporário de requisições da AwesomeAPI atingido"
            )
            else -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.HTTP_ERROR,
                httpStatusCode = response.statusCode,
                detail = "Erro HTTP ${response.statusCode} ao consultar AwesomeAPI"
            )
        }
    }

    companion object {
        const val AWESOME_USD_BRL_URL = "https://economia.awesomeapi.com.br/json/last/USD-BRL"
    }
}

/**
 * Fonte comercial para moedas fiduciarias (USD/BRL e EUR/BRL) com suporte a lote em chamada unica.
 */
class AwesomeApiCurrencyDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.category == AssetCategory.CURRENCY &&
            (asset.code == MarketAssetCatalog.USD_BRL_CODE || asset.code == MarketAssetCatalog.EUR_BRL_CODE)

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        if (!supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela fonte AwesomeAPI Moedas: ${asset.code}"
            )
        }
        return fetchQuotes(listOf(asset))[asset.code] ?: RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta vazia da AwesomeAPI"
        )
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> {
        val supported = assets.filter { supports(it) }
        val unsupported = assets.filterNot { supports(it) }.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela AwesomeAPI Moedas: ${asset.code}"
            )
        }
        if (supported.isEmpty()) return unsupported

        val pairsParam = supported.joinToString(",") { it.code }
        val url = "https://economia.awesomeapi.com.br/json/last/$pairsParam"
        val response = transport.get(url).getOrElse { err ->
            val failure = mapExceptionToFailure(err, "AwesomeAPI")
            return unsupported + supported.associate { it.code to failure }
        }
        val parsed = when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseAwesomeApiBatch(response.body, supported, clock())
            429 -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.RATE_LIMITED,
                    httpStatusCode = 429,
                    detail = "Limite temporário de requisições da AwesomeAPI atingido"
                )
                supported.associate { it.code to failure }
            }
            else -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.HTTP_ERROR,
                    httpStatusCode = response.statusCode,
                    detail = "Erro HTTP ${response.statusCode} ao consultar AwesomeAPI"
                )
                supported.associate { it.code to failure }
            }
        }
        return unsupported + parsed
    }
}

class BcbOlindaPtaxDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val todayProvider: () -> LocalDate = DateTimeUtils::todayLocalDate
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code == MarketAssetCatalog.USD_BRL_CODE || asset.code == MarketAssetCatalog.EUR_BRL_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        if (!supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela API PTAX do BCB: ${asset.code}"
            )
        }
        val endDate = todayProvider()
        val startDate = endDate.minusDays(14)
        val startParam = startDate.format(OLINDA_DATE_FORMATTER)
        val endParam = endDate.format(OLINDA_DATE_FORMATTER)
        val url = if (asset.code == MarketAssetCatalog.USD_BRL_CODE) {
            "https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata/" +
                "CotacaoDolarPeriodo(dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)" +
                "?@dataInicial='$startParam'&@dataFinalCotacao='$endParam'" +
                "&\$top=10&\$orderby=dataHoraCotacao%20desc&\$format=json"
        } else {
            "https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata/" +
                "CotacaoMoedaPeriodo(moeda=@moeda,dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)" +
                "?@moeda='${asset.baseSymbol}'&@dataInicial='$startParam'&@dataFinalCotacao='$endParam'" +
                "&\$top=20&\$orderby=dataHoraCotacao%20desc&\$format=json"
        }

        val response = transport.get(url).getOrElse { err ->
            return mapExceptionToFailure(err, "Banco Central (PTAX)")
        }
        return when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseBcbOlindaPtax(response.body, asset, clock())
            429 -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.RATE_LIMITED,
                httpStatusCode = 429,
                detail = "Limite de requisições atingido no serviço PTAX"
            )
            else -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.HTTP_ERROR,
                httpStatusCode = response.statusCode,
                detail = "Erro HTTP ${response.statusCode} ao consultar PTAX (BCB)"
            )
        }
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> = coroutineScope {
        assets.map { asset ->
            async { asset.code to fetchQuote(asset) }
        }.awaitAll().toMap()
    }

    companion object {
        private val OLINDA_DATE_FORMATTER = DateTimeFormatter.ofPattern("MM-dd-yyyy", Locale.US)
    }
}

class CoinGeckoCryptoDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code in COIN_IDS_BY_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        if (!supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela CoinGecko: ${asset.code}"
            )
        }
        return fetchQuotes(listOf(asset))[asset.code] ?: RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta vazia da CoinGecko"
        )
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> {
        val supported = assets.filter { supports(it) }
        val unsupported = assets.filterNot { supports(it) }.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela CoinGecko: ${asset.code}"
            )
        }
        if (supported.isEmpty()) return unsupported

        val idsParam = supported.mapNotNull { COIN_IDS_BY_CODE[it.code] }.distinct().joinToString(",")
        val url = "https://api.coingecko.com/api/v3/simple/price" +
            "?ids=$idsParam&vs_currencies=brl&include_24hr_change=true&include_last_updated_at=true"

        val response = transport.get(url).getOrElse { err ->
            val failure = mapExceptionToFailure(err, "CoinGecko")
            return unsupported + supported.associate { it.code to failure }
        }
        val parsed = when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseCoinGeckoPrices(response.body, supported, clock())
            429 -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.RATE_LIMITED,
                    httpStatusCode = 429,
                    detail = "Limite temporário de requisições da CoinGecko atingido"
                )
                supported.associate { it.code to failure }
            }
            else -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.HTTP_ERROR,
                    httpStatusCode = response.statusCode,
                    detail = "Erro HTTP ${response.statusCode} ao consultar CoinGecko"
                )
                supported.associate { it.code to failure }
            }
        }
        return unsupported + parsed
    }

    companion object {
        private val COIN_IDS_BY_CODE = mapOf(
            MarketAssetCatalog.BTC_BRL_CODE to "bitcoin",
            MarketAssetCatalog.ETH_BRL_CODE to "ethereum",
            MarketAssetCatalog.SOL_BRL_CODE to "solana"
        )
    }
}

class CoinPaprikaCryptoDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code in PAPRIKA_IDS_BY_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        val tickerId = PAPRIKA_IDS_BY_CODE[asset.code]
            ?: return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela CoinPaprika: ${asset.code}"
            )
        val url = "https://api.coinpaprika.com/v1/tickers/$tickerId?quotes=BRL"
        val response = transport.get(url).getOrElse { err ->
            return mapExceptionToFailure(err, "CoinPaprika")
        }
        return when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseCoinPaprikaTicker(response.body, asset, clock())
            429 -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.RATE_LIMITED,
                httpStatusCode = 429,
                detail = "Limite temporário de requisições da CoinPaprika atingido"
            )
            else -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.HTTP_ERROR,
                httpStatusCode = response.statusCode,
                detail = "Erro HTTP ${response.statusCode} ao consultar CoinPaprika"
            )
        }
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> = coroutineScope {
        assets.map { asset ->
            async { asset.code to fetchQuote(asset) }
        }.awaitAll().toMap()
    }

    companion object {
        private val PAPRIKA_IDS_BY_CODE = mapOf(
            MarketAssetCatalog.BTC_BRL_CODE to "btc-bitcoin",
            MarketAssetCatalog.ETH_BRL_CODE to "eth-ethereum",
            MarketAssetCatalog.SOL_BRL_CODE to "sol-solana"
        )
    }
}
