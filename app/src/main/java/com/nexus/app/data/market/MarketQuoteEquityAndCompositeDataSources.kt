package com.nexus.app.data.market

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.MarketAssetCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Orquestra múltiplas fontes públicas sem exigir chave paga.
 * Mantém a modalidade fiel à fonte que respondeu com sucesso e isola falhas por ativo.
 */
class CompositeMarketQuoteRemoteDataSource(
    private val providers: List<MarketQuoteRemoteDataSource>
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        providers.any { it.supports(asset) }

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        var lastFailure: RemoteQuoteFetchResult.Failure? = null
        for (provider in providers) {
            if (!provider.supports(asset)) continue
            when (val result = provider.fetchQuote(asset)) {
                is RemoteQuoteFetchResult.Success -> return result
                is RemoteQuoteFetchResult.Failure -> lastFailure = result
            }
        }
        return lastFailure ?: RemoteQuoteFetchResult.Failure(
            reason = FailureReason.UNSUPPORTED_ASSET,
            detail = "Nenhuma fonte configurada para ${asset.code}"
        )
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> {
        val resolved = mutableMapOf<String, RemoteQuoteFetchResult>()
        val pending = assets.toMutableList()

        for (provider in providers) {
            if (pending.isEmpty()) break
            val supportedSubset = pending.filter { provider.supports(it) }
            if (supportedSubset.isEmpty()) continue

            val batchResult = provider.fetchQuotes(supportedSubset)
            for (asset in supportedSubset) {
                val res = batchResult[asset.code] ?: continue
                if (res is RemoteQuoteFetchResult.Success) {
                    resolved[asset.code] = res
                    pending.removeAll { it.code == asset.code }
                } else {
                    resolved[asset.code] = res
                }
            }
        }

        for (asset in pending) {
            if (asset.code !in resolved) {
                resolved[asset.code] = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.UNSUPPORTED_ASSET,
                    detail = "Nenhuma fonte configurada para ${asset.code}"
                )
            }
        }

        return resolved
    }
}

/**
 * Roteia categorias distintas (Moedas, Criptomoedas) para suas respectivas fontes especializadas
 * sem depender de uma unica API para todo o mercado.
 */
class CategoryRoutedMarketQuoteRemoteDataSource(
    private val routes: Map<AssetCategory, MarketQuoteRemoteDataSource>
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        routes[asset.category]?.supports(asset) == true

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        val route = routes[asset.category]
            ?: return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Categoria sem fonte configurada: ${asset.category.displayLabel}"
            )
        return route.fetchQuote(asset)
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> = coroutineScope {
        val grouped = assets.groupBy { it.category }
        val deferred = grouped.map { (category, categoryAssets) ->
            async {
                val route = routes[category]
                if (route == null) {
                    categoryAssets.associate { asset ->
                        asset.code to RemoteQuoteFetchResult.Failure(
                            reason = FailureReason.UNSUPPORTED_ASSET,
                            detail = "Categoria sem fonte configurada: ${category.displayLabel}"
                        )
                    }
                } else {
                    route.fetchQuotes(categoryAssets)
                }
            }
        }
        buildMap {
            deferred.awaitAll().forEach { putAll(it) }
        }
    }
}

/**
 * Fonte oficial pública da B3 (/mds/api/v1/instrumentQuotation/{symbol}) para IBOV e ações B3 (fallback).
 */
class B3QuoteDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val supportedCodes: Set<String> = DEFAULT_SUPPORTED_CODES
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code in supportedCodes && asset.code in SYMBOL_PATH_BY_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        val symbolPath = SYMBOL_PATH_BY_CODE[asset.code]
        if (symbolPath == null || !supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela fonte pública B3: ${asset.code}"
            )
        }
        val url = "https://cotacao.b3.com.br/mds/api/v1/instrumentQuotation/$symbolPath"
        val response = transport.get(url).getOrElse { err ->
            return mapExceptionToFailure(err, "B3")
        }
        return when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseB3InstrumentQuotation(response.body, asset, clock())
            429 -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.RATE_LIMITED,
                httpStatusCode = 429,
                detail = "Limite temporário de requisições da B3 atingido"
            )
            else -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.HTTP_ERROR,
                httpStatusCode = response.statusCode,
                detail = "Erro HTTP ${response.statusCode} ao consultar B3"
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
        private val SYMBOL_PATH_BY_CODE = mapOf(
            MarketAssetCatalog.IBOV_CODE to "ibov",
            MarketAssetCatalog.PETR4_CODE to "PETR4",
            MarketAssetCatalog.VALE3_CODE to "VALE3",
            MarketAssetCatalog.ITUB4_CODE to "ITUB4"
        )
        val DEFAULT_SUPPORTED_CODES: Set<String> = SYMBOL_PATH_BY_CODE.keys
    }
}

/**
 * Fonte gratuita sem chave para ações brasileiras liberadas na brapi.dev (PETR4, VALE3, ITUB4) em lote único.
 */
class BrapiB3StockDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.category == AssetCategory.STOCK && asset.code in KEYLESS_B3_STOCKS

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        if (!supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo exige autenticação na brapi.dev ou não pertence à lista gratuita: ${asset.code}"
            )
        }
        return fetchQuotes(listOf(asset))[asset.code] ?: RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta vazia da brapi.dev"
        )
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> {
        val supported = assets.filter { supports(it) }
        val unsupported = assets.filterNot { supports(it) }.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não disponível sem chave na brapi.dev: ${asset.code}"
            )
        }
        if (supported.isEmpty()) return unsupported

        val symbolsParam = supported.joinToString(",") { it.ticker }
        val url = "https://brapi.dev/api/quote/$symbolsParam"
        val response = transport.get(url).getOrElse { err ->
            val failure = mapExceptionToFailure(err, "brapi.dev")
            return unsupported + supported.associate { it.code to failure }
        }
        val parsed = when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseBrapiBatch(response.body, supported, clock())
            429 -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.RATE_LIMITED,
                    httpStatusCode = 429,
                    detail = "Limite temporário de requisições da brapi.dev atingido"
                )
                supported.associate { it.code to failure }
            }
            else -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.HTTP_ERROR,
                    httpStatusCode = response.statusCode,
                    detail = "Erro HTTP ${response.statusCode} ao consultar brapi.dev"
                )
                supported.associate { it.code to failure }
            }
        }
        return unsupported + parsed
    }

    companion object {
        private val KEYLESS_B3_STOCKS = setOf(
            MarketAssetCatalog.PETR4_CODE,
            MarketAssetCatalog.VALE3_CODE,
            MarketAssetCatalog.ITUB4_CODE
        )
    }
}

/**
 * Fonte pública gratuita em lote para índices globais e ações dos EUA (SPX, IXIC, MELI e fallback IBOV).
 */
class CnbcMarketDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis,
    private val supportedCodes: Set<String> = DEFAULT_SUPPORTED_CODES
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code in supportedCodes && asset.code in CNBC_SYMBOL_BY_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        if (!supports(asset)) {
            return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não habilitado na fonte CNBC: ${asset.code}"
            )
        }
        return fetchQuotes(listOf(asset))[asset.code] ?: RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Resposta vazia da CNBC"
        )
    }

    override suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> {
        val supported = assets.filter { supports(it) }
        val unsupported = assets.filterNot { supports(it) }.associate { asset ->
            asset.code to RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não habilitado na fonte CNBC: ${asset.code}"
            )
        }
        if (supported.isEmpty()) return unsupported

        val symbolsParam = supported.mapNotNull { CNBC_SYMBOL_BY_CODE[it.code] }.joinToString("%7C")
        val url = "https://quote.cnbc.com/quote-html-webservice/restQuote/symbolType/symbol" +
            "?symbols=$symbolsParam&requestMethod=itv&noform=1&partnerId=2&fund=1&exthrs=1&output=json&events=1"
        val headers = mapOf(
            "User-Agent" to BROWSER_USER_AGENT,
            "Accept" to "application/json, text/plain, */*"
        )
        val response = transport.get(url, headers = headers).getOrElse { err ->
            val failure = mapExceptionToFailure(err, "CNBC Market")
            return unsupported + supported.associate { it.code to failure }
        }
        val parsed = when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseCnbcBatch(
                jsonBody = response.body,
                assets = supported,
                symbolForAsset = { CNBC_SYMBOL_BY_CODE[it.code] },
                fetchedAtEpochMs = clock()
            )
            429 -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.RATE_LIMITED,
                    httpStatusCode = 429,
                    detail = "Limite temporário de requisições da CNBC atingido"
                )
                supported.associate { it.code to failure }
            }
            else -> {
                val failure = RemoteQuoteFetchResult.Failure(
                    reason = FailureReason.HTTP_ERROR,
                    httpStatusCode = response.statusCode,
                    detail = "Erro HTTP ${response.statusCode} ao consultar CNBC Market"
                )
                supported.associate { it.code to failure }
            }
        }
        return unsupported + parsed
    }

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private val CNBC_SYMBOL_BY_CODE = mapOf(
            MarketAssetCatalog.SPX_CODE to ".SPX",
            MarketAssetCatalog.IXIC_CODE to ".IXIC",
            MarketAssetCatalog.MELI_CODE to "MELI",
            MarketAssetCatalog.IBOV_CODE to ".BVSP"
        )
        val DEFAULT_SUPPORTED_CODES: Set<String> = CNBC_SYMBOL_BY_CODE.keys
    }
}

/**
 * Fonte pública oficial da Nasdaq usada como fallback para IXIC (COMP) e MELI.
 */
class NasdaqPublicDataSource(
    private val transport: MarketHttpTransport,
    private val clock: () -> Long = DateTimeUtils::nowEpochMillis
) : MarketQuoteRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean =
        asset.code in TARGET_BY_CODE

    override suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult {
        val target = TARGET_BY_CODE[asset.code]
            ?: return RemoteQuoteFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Ativo não suportado pela API pública da Nasdaq: ${asset.code}"
            )
        val url = "https://api.nasdaq.com/api/quote/${target.first}/info?assetclass=${target.second}"
        val headers = mapOf(
            "User-Agent" to BROWSER_USER_AGENT,
            "Accept" to "application/json, text/plain, */*",
            "Origin" to "https://www.nasdaq.com",
            "Referer" to "https://www.nasdaq.com/"
        )
        val response = transport.get(url, headers = headers).getOrElse { err ->
            return mapExceptionToFailure(err, "Nasdaq")
        }
        return when (response.statusCode) {
            in 200..299 -> MarketQuoteParsers.parseNasdaqInfo(response.body, asset, clock())
            429 -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.RATE_LIMITED,
                httpStatusCode = 429,
                detail = "Limite temporário de requisições da Nasdaq atingido"
            )
            else -> RemoteQuoteFetchResult.Failure(
                reason = FailureReason.HTTP_ERROR,
                httpStatusCode = response.statusCode,
                detail = "Erro HTTP ${response.statusCode} ao consultar Nasdaq"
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
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private val TARGET_BY_CODE = mapOf(
            MarketAssetCatalog.IXIC_CODE to ("COMP" to "index"),
            MarketAssetCatalog.MELI_CODE to ("MELI" to "stocks")
        )
    }
}
