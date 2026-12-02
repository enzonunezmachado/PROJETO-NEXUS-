package com.nexus.app.data.market

import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketHistoryRange
import com.nexus.app.domain.model.MarketHistorySeries
import java.io.IOException
import java.net.SocketTimeoutException

sealed class RemoteHistoryFetchResult {
    data class Success(val series: MarketHistorySeries) : RemoteHistoryFetchResult()
    data class Failure(
        val reason: FailureReason,
        val httpStatusCode: Int? = null,
        val detail: String
    ) : RemoteHistoryFetchResult()
}

interface MarketHistoryRemoteDataSource {
    fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean = true

    suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult
}

internal fun mapHistoryHttpFailure(
    statusCode: Int,
    providerName: String
): RemoteHistoryFetchResult.Failure = when (statusCode) {
    429 -> RemoteHistoryFetchResult.Failure(
        reason = FailureReason.RATE_LIMITED,
        httpStatusCode = 429,
        detail = "Limite de requisições atingido em $providerName"
    )
    else -> RemoteHistoryFetchResult.Failure(
        reason = FailureReason.HTTP_ERROR,
        httpStatusCode = statusCode,
        detail = "Erro HTTP $statusCode em $providerName"
    )
}

internal fun mapHistoryExceptionToFailure(
    throwable: Throwable,
    providerName: String
): RemoteHistoryFetchResult.Failure = when (throwable) {
    is SocketTimeoutException -> RemoteHistoryFetchResult.Failure(
        reason = FailureReason.TIMEOUT,
        detail = "Tempo esgotado ao consultar $providerName"
    )
    is IOException -> RemoteHistoryFetchResult.Failure(
        reason = FailureReason.NETWORK_UNAVAILABLE,
        detail = "Falha de rede ao consultar $providerName"
    )
    else -> RemoteHistoryFetchResult.Failure(
        reason = FailureReason.INVALID_RESPONSE,
        detail = "Erro inesperado em $providerName: ${throwable.localizedMessage ?: "desconhecido"}"
    )
}

class CompositeMarketHistoryRemoteDataSource(
    private val providers: List<MarketHistoryRemoteDataSource>
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        providers.any { it.supports(asset, range) }

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        val eligible = providers.filter { it.supports(asset, range) }
        if (eligible.isEmpty()) {
            return RemoteHistoryFetchResult.Failure(
                reason = FailureReason.UNSUPPORTED_ASSET,
                detail = "Intervalo ${range.key} indisponível para ${asset.code}"
            )
        }
        var lastFailure: RemoteHistoryFetchResult.Failure? = null
        for (provider in eligible) {
            when (val res = provider.fetchHistory(asset, range)) {
                is RemoteHistoryFetchResult.Success -> return res
                is RemoteHistoryFetchResult.Failure -> lastFailure = res
            }
        }
        return lastFailure ?: RemoteHistoryFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Nenhuma fonte retornou histórico válido para ${asset.code}"
        )
    }
}

class AssetCategoryRoutedHistoryDataSource(
    private val byAssetCode: Map<String, MarketHistoryRemoteDataSource>
) : MarketHistoryRemoteDataSource {

    override fun supports(asset: MarketAssetCatalog.AssetDescriptor, range: MarketHistoryRange): Boolean =
        byAssetCode[asset.code]?.supports(asset, range) == true

    override suspend fun fetchHistory(
        asset: MarketAssetCatalog.AssetDescriptor,
        range: MarketHistoryRange
    ): RemoteHistoryFetchResult {
        val route = byAssetCode[asset.code] ?: return RemoteHistoryFetchResult.Failure(
            reason = FailureReason.UNSUPPORTED_ASSET,
            detail = "Ativo sem provedor histórico configurado: ${asset.code}"
        )
        return route.fetchHistory(asset, range)
    }
}
