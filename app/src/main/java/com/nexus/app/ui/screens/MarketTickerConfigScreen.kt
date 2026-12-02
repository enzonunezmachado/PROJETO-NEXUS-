package com.nexus.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.domain.model.AssetCategory
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketQuoteCalculations
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.ui.components.MarketPulseStrip
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.resolveMarketPulseItems
import com.nexus.app.ui.screens.more.TopSubScreenBar
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.MarketTickerSpeed
import com.nexus.app.ui.theme.NexusVisualPreferencesStore

private enum class TickerSourceOption(val label: String, val useFavorites: Boolean) {
    FAVORITES("Favoritos (★)", true),
    DEFAULT("Padrão", false)
}

@Composable
fun MarketTickerConfigScreen(
    usdBrlQuoteState: MarketQuoteUiState,
    marketQuoteStates: Map<String, MarketQuoteUiState>,
    favoriteCodes: List<String>,
    onToggleFavorite: (String) -> Unit,
    onOpenMarket: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val favoriteSet = remember(favoriteCodes) { favoriteCodes.toSet() }
    val previewItems = remember(
        usdBrlQuoteState,
        marketQuoteStates,
        favoriteCodes,
        visualPrefs.marketTickerUseFavorites
    ) {
        resolveMarketPulseItems(
            usdBrlQuoteState = usdBrlQuoteState,
            marketQuoteStates = marketQuoteStates,
            favoriteCodes = favoriteCodes,
            useFavorites = visualPrefs.marketTickerUseFavorites
        )
    }

    val usingFavoritesNow = visualPrefs.marketTickerUseFavorites && favoriteCodes.any {
        MarketAssetCatalog.findByCode(it) != null
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = "Barra de cotações", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ticker_preview") {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Prévia ao vivo",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (usingFavoritesNow) {
                                "${previewItems.size} favorito(s)"
                            } else {
                                "Padrão (USD · IBOV · BTC)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MarketPulseStrip(
                        items = previewItems,
                        onClick = onOpenMarket,
                        onLongClick = null,
                        marqueeEnabled = visualPrefs.marketTickerMarqueeEnabled,
                        velocityDpPerSec = visualPrefs.marketTickerSpeed.velocityDpPerSec
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Toque rápido na barra abre o Mercado. Segure o dedo em cima para abrir esta tela de configuração.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            item(key = "ticker_controls") {
                NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exibir barra de cotações",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Mostra a faixa fina de cotações nas telas Início e Finanças.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        NexusSwitch(
                            checked = visualPrefs.marketTickerEnabled,
                            onCheckedChange = NexusVisualPreferencesStore::setMarketTickerEnabled
                        )
                    }

                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rolagem contínua (letreiro)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Quando os ativos ultrapassam a largura da tela, o texto desliza sem cortes. Se couberem, fica centralizado e parado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        NexusSwitch(
                            checked = visualPrefs.marketTickerMarqueeEnabled,
                            onCheckedChange = NexusVisualPreferencesStore::setMarketTickerMarqueeEnabled
                        )
                    }

                    if (visualPrefs.marketTickerMarqueeEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Velocidade do letreiro",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        NexusGlassSegmentedControl(
                            options = MarketTickerSpeed.entries.toList(),
                            selected = visualPrefs.marketTickerSpeed,
                            labelOf = { it.label },
                            onSelect = NexusVisualPreferencesStore::setMarketTickerSpeed,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 12.dp))

                    Text(
                        text = "Ativos exibidos na barra",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "No modo Favoritos, todos os ativos com estrela no Mercado entram na barra. Sem nenhuma estrela marcada, exibe USD, IBOV e BTC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val selectedSource = if (visualPrefs.marketTickerUseFavorites) {
                        TickerSourceOption.FAVORITES
                    } else {
                        TickerSourceOption.DEFAULT
                    }
                    NexusGlassSegmentedControl(
                        options = TickerSourceOption.entries.toList(),
                        selected = selectedSource,
                        labelOf = { it.label },
                        onSelect = { NexusVisualPreferencesStore.setMarketTickerUseFavorites(it.useFavorites) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "ticker_favorites_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Ativos com estrela",
                        trailing = "${favoriteSet.size}/${MarketAssetCatalog.SUPPORTED_ASSETS.size}",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = onOpenMarket
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ShowChart,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Mercado",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            items(MarketAssetCatalog.SUPPORTED_ASSETS, key = { it.code }) { descriptor ->
                val isFavorite = descriptor.code in favoriteSet
                val state = marketQuoteStates[descriptor.code]
                    ?: if (descriptor.code == MarketAssetCatalog.USD_BRL_CODE) usdBrlQuoteState
                    else MarketQuoteUiState(assetCode = descriptor.code)
                val quote = state.quote
                val currency = quote?.quoteCurrency?.takeIf { it.isNotBlank() } ?: descriptor.quoteSymbol
                val formattedPrice = if (quote != null) {
                    if (descriptor.category == AssetCategory.CURRENCY) {
                        MarketQuoteCalculations.formatBrlRate(quote.price)
                    } else {
                        MarketQuoteCalculations.formatPrice(quote.price, descriptor.category, currency)
                    }
                } else {
                    MarketQuoteCalculations.formatEmptyPlaceholder(descriptor.category, descriptor.quoteSymbol)
                }
                val delta = quote?.changePercent

                NexusCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = isFavorite,
                    onClick = { onToggleFavorite(descriptor.code) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = descriptor.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${descriptor.ticker} · ${descriptor.category.displayLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formattedPrice,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                            if (delta != null && delta.isFinite()) {
                                Text(
                                    text = MarketQuoteCalculations.formatSignedPercent(delta),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (delta >= 0.0) palette.positive else palette.danger,
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleFavorite(descriptor.code) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (isFavorite) {
                                    "Remover ${descriptor.displayName} da barra"
                                } else {
                                    "Adicionar ${descriptor.displayName} à barra"
                                },
                                tint = if (isFavorite) palette.warning else palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
