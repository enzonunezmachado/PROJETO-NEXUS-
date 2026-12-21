package com.nexus.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketQuoteCalculations
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.isReducedMotionEnabled

data class MarketPulseItem(
    val code: String,
    val label: String,
    val value: String,
    val delta: Double?,
    val isFavorite: Boolean = false
)

val DEFAULT_MARKET_PULSE_CODES: List<String> = listOf(
    MarketAssetCatalog.USD_BRL_CODE,
    MarketAssetCatalog.IBOV_CODE,
    MarketAssetCatalog.BTC_BRL_CODE
)

/**
 * Resolve os ativos exibidos na barra compacta de cotações:
 * - Se [useFavorites] estiver ativo e houver ao menos 1 ativo favoritado (★) válido,
 *   exibe exclusivamente os favoritos na ordem salva.
 * - Caso contrário, exibe o trio padrão (USD, IBOV, BTC).
 */
fun resolveMarketPulseItems(
    usdBrlQuoteState: MarketQuoteUiState,
    marketQuoteStates: Map<String, MarketQuoteUiState>,
    favoriteCodes: List<String>,
    useFavorites: Boolean = true
): List<MarketPulseItem> {
    val validFavorites = favoriteCodes
        .distinct()
        .filter { MarketAssetCatalog.findByCode(it) != null }
    val targetCodes = if (useFavorites && validFavorites.isNotEmpty()) {
        validFavorites
    } else {
        DEFAULT_MARKET_PULSE_CODES
    }
    val favoriteSet = validFavorites.toSet()

    return targetCodes.mapNotNull { code ->
        val descriptor = MarketAssetCatalog.findByCode(code) ?: return@mapNotNull null
        val state = marketQuoteStates[code]
            ?: if (code == MarketAssetCatalog.USD_BRL_CODE) usdBrlQuoteState
            else MarketQuoteUiState(assetCode = code)
        val quote = state.quote
        val label = when (descriptor.category) {
            AssetCategory.CURRENCY, AssetCategory.CRYPTO -> descriptor.baseSymbol
            AssetCategory.INDEX, AssetCategory.STOCK -> descriptor.ticker
        }
        val currency = quote?.quoteCurrency?.takeIf { it.isNotBlank() } ?: descriptor.quoteSymbol
        val formattedValue = if (quote != null) {
            if (descriptor.category == AssetCategory.CURRENCY) {
                MarketQuoteCalculations.formatBrlRate(quote.price)
            } else {
                MarketQuoteCalculations.formatPrice(quote.price, descriptor.category, currency)
            }
        } else {
            MarketQuoteCalculations.formatEmptyPlaceholder(descriptor.category, descriptor.quoteSymbol)
        }
        MarketPulseItem(
            code = code,
            label = label,
            value = formattedValue,
            delta = quote?.changePercent,
            isFavorite = code in favoriteSet
        )
    }
}

/**
 * Barra compacta padronizada de cotações para Início e Finanças:
 * - Sempre mantém altura fina em uma única linha (sem quebras e sem reticências).
 * - Quando os ativos cabem na largura disponível, ficam centralizados e estáticos.
 * - Quando ultrapassam a largura da tela, deslizam suavemente em loop contínuo (letreiro).
 * - Toque simples abre o Mercado; toque longo abre a configuração da barra.
 */
@Composable
fun MarketPulseStrip(
    items: List<MarketPulseItem>,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    marqueeEnabled: Boolean = true,
    velocityDpPerSec: Float = 36f,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val shouldMarquee = marqueeEnabled && !reducedMotion
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .nexusTactileCombinedClickable(
                onLongClick = onLongClick,
                onClick = onClick
            )
            .background(
                Brush.horizontalGradient(
                    listOf(
                        if (palette.isDark) Color(0xFF141418).copy(alpha = 0.88f) else palette.surface,
                        if (palette.isDark) Color(0xFF0E0E11).copy(alpha = 0.84f) else palette.surfaceElevated
                    )
                ),
                shape
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (palette.isDark) Color.White.copy(alpha = 0.16f) else palette.border
                ),
                shape
            )
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        val trackModifier = if (shouldMarquee) {
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    animationMode = MarqueeAnimationMode.Immediately,
                    repeatDelayMillis = 0,
                    initialDelayMillis = 900,
                    spacing = MarqueeSpacing(28.dp),
                    velocity = velocityDpPerSec.coerceIn(16f, 80f).dp
                )
        } else {
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .horizontalScroll(rememberScrollState())
        }

        Box(
            modifier = trackModifier,
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        Text(
                            text = "·",
                            color = palette.textSecondary.copy(alpha = 0.45f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    MarketPulseItemCell(item = item)
                }
            }
        }
    }
}

/**
 * Variante flutuante do Ticker de Mercado para o header minimalista da tela Início:
 * - Sem fundo de card, cápsula ou borda.
 * - Máscara real de transparência (BlendMode.DstIn) nas extremidades, fixa fora do marquee,
 *   para surgir perto do `•••` e sumir suavemente antes da logo `NOTYR` sem manchar o halftone.
 */
@Composable
fun HeaderMarketTicker(
    items: List<MarketPulseItem>,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    marqueeEnabled: Boolean = true,
    velocityDpPerSec: Float = 36f,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val shouldMarquee = marqueeEnabled && !reducedMotion

    Box(
        modifier = modifier
            .height(30.dp)
            .clipToBounds()
            .nexusTactileCombinedClickable(
                onLongClick = onLongClick,
                onClick = onClick
            )
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                if (size.width > 0f) {
                    val fadePx = 18.dp.toPx().coerceAtMost(size.width * 0.22f)
                    val endStop = (fadePx / size.width).coerceIn(0.02f, 0.40f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            endStop to Color.Black,
                            (1f - endStop) to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val trackModifier = if (shouldMarquee) {
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    animationMode = MarqueeAnimationMode.Immediately,
                    repeatDelayMillis = 0,
                    initialDelayMillis = 900,
                    spacing = MarqueeSpacing(26.dp),
                    velocity = velocityDpPerSec.coerceIn(16f, 80f).dp
                )
        } else {
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .horizontalScroll(rememberScrollState())
        }

        Box(
            modifier = trackModifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        Text(
                            text = "·",
                            color = palette.textSecondary.copy(alpha = 0.50f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    MarketPulseItemCell(item = item)
                }
            }
        }
    }
}

@Composable
private fun MarketPulseItemCell(item: MarketPulseItem) {
    val palette = LocalNexusPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = item.value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            softWrap = false
        )
        val delta = item.delta
        if (delta != null && delta.isFinite()) {
            Text(
                text = MarketQuoteCalculations.formatSignedPercent(delta),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (delta >= 0.0) palette.positive else palette.danger,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
