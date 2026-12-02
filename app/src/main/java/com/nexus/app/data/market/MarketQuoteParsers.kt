package com.nexus.app.data.market

import com.nexus.app.domain.model.MarketAssetCatalog

object MarketQuoteParsers {
    fun parseAwesomeApiUsdBrl(
        jsonBody: String,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseAwesomeApiPair(
        jsonBody = jsonBody,
        asset = MarketAssetCatalog.USD_BRL,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    fun parseAwesomeApiPair(
        jsonBody: String,
        asset: MarketAssetCatalog.AssetDescriptor,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseAwesomeApiPairImpl(
        jsonBody = jsonBody,
        asset = asset,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    fun parseAwesomeApiBatch(
        jsonBody: String,
        assets: List<MarketAssetCatalog.AssetDescriptor>,
        fetchedAtEpochMs: Long
    ): Map<String, RemoteQuoteFetchResult> = parseAwesomeApiBatchImpl(
        jsonBody = jsonBody,
        assets = assets,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa a resposta OData da API Olinda do Banco Central do Brasil (PTAX) para USD ou EUR.
     * Modalidade explicitamente marcada como QuoteModality.PTAX.
     */
    fun parseBcbOlindaPtaxUsdBrl(
        jsonBody: String,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseBcbOlindaPtax(
        jsonBody = jsonBody,
        asset = MarketAssetCatalog.USD_BRL,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    fun parseBcbOlindaPtax(
        jsonBody: String,
        asset: MarketAssetCatalog.AssetDescriptor,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseBcbOlindaPtaxImpl(
        jsonBody = jsonBody,
        asset = asset,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa a resposta em lote da CoinGecko (/api/v3/simple/price) em BRL.
     * Exemplo: {"bitcoin":{"brl":371523,"brl_24h_change":-0.96,"last_updated_at":1795003282}}
     */
    fun parseCoinGeckoPrices(
        jsonBody: String,
        assets: List<MarketAssetCatalog.AssetDescriptor>,
        fetchedAtEpochMs: Long
    ): Map<String, RemoteQuoteFetchResult> = parseCoinGeckoPricesImpl(
        jsonBody = jsonBody,
        assets = assets,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa a resposta individual da CoinPaprika (/v1/tickers/{id}?quotes=BRL).
     */
    fun parseCoinPaprikaTicker(
        jsonBody: String,
        asset: MarketAssetCatalog.AssetDescriptor,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseCoinPaprikaTickerImpl(
        jsonBody = jsonBody,
        asset = asset,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa resposta pública oficial da B3 (/mds/api/v1/instrumentQuotation/{symbol})
     * para IBOV ou ações B3 (PETR4, VALE3, ITUB4). Feed público gratuito possui atraso (~15 min).
     */
    fun parseB3InstrumentQuotation(
        jsonBody: String,
        asset: MarketAssetCatalog.AssetDescriptor,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseB3InstrumentQuotationImpl(
        jsonBody = jsonBody,
        asset = asset,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa resposta em lote da brapi.dev (/api/quote/PETR4,VALE3,ITUB4) para ações B3 gratuitas.
     */
    fun parseBrapiBatch(
        jsonBody: String,
        assets: List<MarketAssetCatalog.AssetDescriptor>,
        fetchedAtEpochMs: Long
    ): Map<String, RemoteQuoteFetchResult> = parseBrapiBatchImpl(
        jsonBody = jsonBody,
        assets = assets,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa lote da CNBC Quote Webservice (.SPX, .IXIC, MELI, .BVSP).
     */
    fun parseCnbcBatch(
        jsonBody: String,
        assets: List<MarketAssetCatalog.AssetDescriptor>,
        symbolForAsset: (MarketAssetCatalog.AssetDescriptor) -> String?,
        fetchedAtEpochMs: Long
    ): Map<String, RemoteQuoteFetchResult> = parseCnbcBatchImpl(
        jsonBody = jsonBody,
        assets = assets,
        symbolForAsset = symbolForAsset,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    /**
     * Analisa resposta pública da Nasdaq (/api/quote/{symbol}/info?assetclass={type})
     * usada como fallback para IXIC (COMP) e MELI.
     */
    fun parseNasdaqInfo(
        jsonBody: String,
        asset: MarketAssetCatalog.AssetDescriptor,
        fetchedAtEpochMs: Long
    ): RemoteQuoteFetchResult = parseNasdaqInfoImpl(
        jsonBody = jsonBody,
        asset = asset,
        fetchedAtEpochMs = fetchedAtEpochMs
    )

    internal fun parseSaoPauloTimestamp(raw: String): Long? = parseSaoPauloTimestampInternal(raw)

    internal fun parseUsNumericText(raw: String?): Double? = parseUsNumericTextInternal(raw)

    internal fun parseUsChangePercent(raw: String?): Double? = parseUsChangePercentInternal(raw)

    internal fun parseUsChangeValue(raw: String?): Double? = parseUsChangeValueInternal(raw)
}
