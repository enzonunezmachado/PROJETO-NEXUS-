package com.nexus.app.data.market

import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketQuoteSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

enum class FailureReason {
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    RATE_LIMITED,
    HTTP_ERROR,
    INVALID_RESPONSE,
    UNSUPPORTED_ASSET
}

sealed class RemoteQuoteFetchResult {
    data class Success(val quote: MarketQuoteSnapshot) : RemoteQuoteFetchResult()
    data class Failure(
        val reason: FailureReason,
        val httpStatusCode: Int? = null,
        val detail: String
    ) : RemoteQuoteFetchResult()
}

interface MarketQuoteRemoteDataSource {
    fun supports(asset: MarketAssetCatalog.AssetDescriptor): Boolean = true

    suspend fun fetchQuote(asset: MarketAssetCatalog.AssetDescriptor): RemoteQuoteFetchResult

    suspend fun fetchQuotes(
        assets: List<MarketAssetCatalog.AssetDescriptor>
    ): Map<String, RemoteQuoteFetchResult> {
        return assets.associate { asset ->
            asset.code to fetchQuote(asset)
        }
    }
}

data class HttpResponsePayload(
    val statusCode: Int,
    val body: String
)

interface MarketHttpTransport {
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): Result<HttpResponsePayload>
}

class HttpsUrlConnectionTransport(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 10_000
) : MarketHttpTransport {
    override suspend fun get(url: String, headers: Map<String, String>): Result<HttpResponsePayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "NEXUS-Android/1.0")
                    headers.forEach { (key, value) -> setRequestProperty(key, value) }
                }
                try {
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    HttpResponsePayload(statusCode = code, body = body)
                } finally {
                    connection.disconnect()
                }
            }
        }
}

internal fun mapExceptionToFailure(error: Throwable, sourceLabel: String): RemoteQuoteFetchResult.Failure {
    return when (error) {
        is SocketTimeoutException -> RemoteQuoteFetchResult.Failure(
            reason = FailureReason.TIMEOUT,
            detail = "Tempo limite excedido ao consultar $sourceLabel"
        )
        is IOException -> RemoteQuoteFetchResult.Failure(
            reason = FailureReason.NETWORK_UNAVAILABLE,
            detail = "Falha de rede ao consultar $sourceLabel"
        )
        else -> RemoteQuoteFetchResult.Failure(
            reason = FailureReason.INVALID_RESPONSE,
            detail = "Erro inesperado ao consultar $sourceLabel"
        )
    }
}
