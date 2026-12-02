package com.nexus.app

import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketQuoteSnapshot
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.QuoteModality
import com.nexus.app.ui.components.DEFAULT_MARKET_PULSE_CODES
import com.nexus.app.ui.components.resolveMarketPulseItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketPulseStripUnitTests {

    private fun quoteState(
        code: String,
        price: Double,
        changePercent: Double?,
        category: AssetCategory,
        quoteCurrency: String = "BRL"
    ): MarketQuoteUiState = MarketQuoteUiState(
        assetCode = code,
        quote = MarketQuoteSnapshot(
            assetCode = code,
            category = category,
            baseCurrency = code.substringBefore("-"),
            quoteCurrency = quoteCurrency,
            modality = QuoteModality.SPOT,
            price = price,
            changePercent = changePercent,
            sourceName = "Test",
            sourceTimestampEpochMs = 1_700_000_000_000L,
            fetchedAtEpochMs = 1_700_000_000_000L
        )
    )

    @Test
    fun emptyFavoritesFallsBackToDefaultThreeAssets() {
        val usd = quoteState(MarketAssetCatalog.USD_BRL_CODE, 5.5922, 0.43, AssetCategory.CURRENCY)
        val ibov = quoteState(MarketAssetCatalog.IBOV_CODE, 174631.18, -2.08, AssetCategory.INDEX)
        val btc = quoteState(MarketAssetCatalog.BTC_BRL_CODE, 512000.0, 1.25, AssetCategory.CRYPTO)

        val items = resolveMarketPulseItems(
            usdBrlQuoteState = usd,
            marketQuoteStates = mapOf(
                MarketAssetCatalog.IBOV_CODE to ibov,
                MarketAssetCatalog.BTC_BRL_CODE to btc
            ),
            favoriteCodes = emptyList(),
            useFavorites = true
        )

        assertEquals(DEFAULT_MARKET_PULSE_CODES, items.map { it.code })
        assertEquals(listOf("USD", "IBOV", "BTC"), items.map { it.label })
        assertTrue(items[0].value.startsWith("R$ "))
        assertTrue(items[1].value.endsWith(" pts"))
        assertTrue(items[2].value.startsWith("R$ "))
        assertTrue(items.none { it.isFavorite })
    }

    @Test
    fun starredFavoritesReplaceDefaultsInSavedOrder() {
        val usd = quoteState(MarketAssetCatalog.USD_BRL_CODE, 5.5922, 0.43, AssetCategory.CURRENCY)
        val btc = quoteState(MarketAssetCatalog.BTC_BRL_CODE, 512000.0, 1.25, AssetCategory.CRYPTO)
        val meli = quoteState(MarketAssetCatalog.MELI_CODE, 1850.5, -0.8, AssetCategory.STOCK, "USD")

        val items = resolveMarketPulseItems(
            usdBrlQuoteState = usd,
            marketQuoteStates = mapOf(
                MarketAssetCatalog.BTC_BRL_CODE to btc,
                MarketAssetCatalog.MELI_CODE to meli
            ),
            favoriteCodes = listOf(MarketAssetCatalog.BTC_BRL_CODE, MarketAssetCatalog.MELI_CODE),
            useFavorites = true
        )

        assertEquals(listOf(MarketAssetCatalog.BTC_BRL_CODE, MarketAssetCatalog.MELI_CODE), items.map { it.code })
        assertEquals(listOf("BTC", "MELI"), items.map { it.label })
        assertTrue(items[1].value.startsWith("US$ "))
        assertTrue(items.all { it.isFavorite })
    }

    @Test
    fun useFavoritesFalseAlwaysUsesDefaults() {
        val usd = quoteState(MarketAssetCatalog.USD_BRL_CODE, 5.5922, 0.43, AssetCategory.CURRENCY)
        val items = resolveMarketPulseItems(
            usdBrlQuoteState = usd,
            marketQuoteStates = emptyMap(),
            favoriteCodes = listOf(MarketAssetCatalog.PETR4_CODE, MarketAssetCatalog.ETH_BRL_CODE),
            useFavorites = false
        )

        assertEquals(DEFAULT_MARKET_PULSE_CODES, items.map { it.code })
        assertFalse(items.any { it.code == MarketAssetCatalog.PETR4_CODE })
    }

    @Test
    fun deduplicatesAndIgnoresUnknownCodesWithSafeFallback() {
        val usd = quoteState(MarketAssetCatalog.USD_BRL_CODE, 5.5, 0.0, AssetCategory.CURRENCY)

        val validDeduped = resolveMarketPulseItems(
            usdBrlQuoteState = usd,
            marketQuoteStates = emptyMap(),
            favoriteCodes = listOf("UNKNOWN_TICKER", MarketAssetCatalog.PETR4_CODE, MarketAssetCatalog.PETR4_CODE),
            useFavorites = true
        )
        assertEquals(listOf(MarketAssetCatalog.PETR4_CODE), validDeduped.map { it.code })
        assertEquals("R$ --", validDeduped.first().value)

        val allInvalid = resolveMarketPulseItems(
            usdBrlQuoteState = usd,
            marketQuoteStates = emptyMap(),
            favoriteCodes = listOf("INVALID_1", "INVALID_2"),
            useFavorites = true
        )
        assertEquals(DEFAULT_MARKET_PULSE_CODES, allInvalid.map { it.code })
    }
}
