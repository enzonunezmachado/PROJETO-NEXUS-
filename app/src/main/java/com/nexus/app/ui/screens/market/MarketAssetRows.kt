package com.nexus.app.ui.screens.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.MarketChangeBadge
import com.nexus.app.ui.components.MarketFavoriteStarButton
import com.nexus.app.ui.components.MarketQuoteStatusBadge
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.charts.Sparkline
import com.nexus.app.ui.market.MarketAssetRowPresentation
import com.nexus.app.ui.market.MarketFilterCategory
import com.nexus.app.ui.market.MarketOverviewPresentation
import com.nexus.app.ui.market.MarketPresentationMapper
import com.nexus.app.ui.market.MarketStatusSeverity
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun MarketHighlightsGridOrRow(
    rows: List<MarketAssetRowPresentation>,
    isWide: Boolean,
    onOpenAssetDetail: (String) -> Unit
) {
    if (isWide) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        MarketHighlightCard(
                            row = pair[0],
                            onClick = { onOpenAssetDetail(pair[0].descriptor.code) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (pair.size > 1) {
                        Box(modifier = Modifier.weight(1f)) {
                            MarketHighlightCard(
                                row = pair[1],
                                onClick = { onOpenAssetDetail(pair[1].descriptor.code) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    } else {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(rows, key = { "hl_${it.descriptor.code}" }) { row ->
                MarketHighlightCard(
                    row = row,
                    onClick = { onOpenAssetDetail(row.descriptor.code) },
                    modifier = Modifier.width(196.dp)
                )
            }
        }
    }
}

@Composable
private fun MarketHighlightCard(
    row: MarketAssetRowPresentation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val quote = row.uiState.quote
    val trendPoints = remember(quote?.price, quote?.changePercent) {
        buildIntradayTrendPoints(quote?.price, quote?.changePercent)
    }
    val isPositive = (quote?.changePercent ?: 0.0) >= 0.0

    NexusGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.ticker,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1
            )
            if (row.changePercent != null) {
                MarketChangeBadge(
                    changePercent = row.changePercent,
                    trend = row.trend,
                    periodLabel = null
                )
            }
        }
        Text(
            text = row.descriptor.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))
        Sparkline(
            points = trendPoints,
            isPositive = isPositive,
            height = 30.dp,
            emptyText = "Sem variação"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = row.formattedPrice,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun buildIntradayTrendPoints(currentPrice: Double?, changePercent: Double?): List<Double> {
    if (currentPrice == null || currentPrice <= 0.0 || changePercent == null) return emptyList()
    val factor = 1.0 + (changePercent / 100.0)
    if (factor <= 0.05) return emptyList()
    val prevClose = currentPrice / factor
    val delta = currentPrice - prevClose
    return listOf(
        prevClose,
        prevClose + delta * 0.18,
        prevClose + delta * 0.42,
        prevClose + delta * 0.34,
        prevClose + delta * 0.68,
        prevClose + delta * 0.84,
        currentPrice
    )
}

private data class CategorySummaryEntry(
    val category: MarketFilterCategory,
    val title: String,
    val unitTag: String,
    val rows: List<MarketAssetRowPresentation>
)

@Composable
internal fun MarketCategorySummaryGrid(
    overview: MarketOverviewPresentation,
    isWide: Boolean,
    onSelectCategory: (MarketFilterCategory) -> Unit
) {
    val entries = remember(overview) {
        listOf(
            CategorySummaryEntry(MarketFilterCategory.CURRENCY, "Moedas", "BRL", overview.currencies),
            CategorySummaryEntry(MarketFilterCategory.CRYPTO, "Criptomoedas", "24h", overview.cryptos),
            CategorySummaryEntry(MarketFilterCategory.INDEX, "Índices", "B3 e EUA", overview.indices),
            CategorySummaryEntry(MarketFilterCategory.STOCK, "Ações", "B3 e Nasdaq", overview.stocks)
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.chunked(2).forEach { pair ->
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { entry ->
                        MarketCategorySummaryCard(
                            entry = entry,
                            onClick = { onSelectCategory(entry.category) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                pair.forEach { entry ->
                    MarketCategorySummaryCard(
                        entry = entry,
                        onClick = { onSelectCategory(entry.category) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketCategorySummaryCard(
    entry: CategorySummaryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val previewSummary = remember(entry.rows) {
        entry.rows.take(2).joinToString(" · ") { row ->
            if (row.uiState.quote != null) "${row.ticker} ${row.formattedPrice}" else row.ticker
        }
    }

    NexusGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.rows.size} ativos · ${entry.unitTag}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
                if (previewSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = previewSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.highlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Abrir ${entry.title}",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun MarketWatchlistEmptyCard(
    onExploreAssets: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Acompanhe seus ativos principais em um só lugar. Toque na estrela de qualquer ativo nas categorias para adicioná-lo aqui e na barra rápida.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            NexusSecondaryButton(
                text = "Explorar moedas e ativos",
                onClick = onExploreAssets
            )
        }
    }
}

@Composable
internal fun MarketWatchlistCard(
    rows: List<MarketAssetRowPresentation>,
    onOpenAssetDetail: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(8.dp))
            }
            MarketWatchlistCompactRow(
                row = row,
                onOpen = { onOpenAssetDetail(row.descriptor.code) },
                onToggleFavorite = { onToggleFavorite(row.descriptor.code) }
            )
        }
    }
}

@Composable
private fun MarketWatchlistCompactRow(
    row: MarketAssetRowPresentation,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val state = row.uiState
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.descriptor.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = MarketPresentationMapper.formatCompactRowSubtitle(row),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MarketQuoteStatusBadge(
                    label = row.quoteStatusLabel,
                    severity = row.statusSeverity
                )
                MarketFavoriteStarButton(
                    isFavorite = row.isFavorite,
                    assetName = row.descriptor.displayName,
                    onToggle = onToggleFavorite
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.quote == null && state.isRefreshing) "Consultando..." else row.formattedPrice,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (state.quote != null) palette.textPrimary else palette.textSecondary
                )
                if (row.formattedConvertedBrl != null) {
                    Text(
                        text = "≈ ${row.formattedConvertedBrl} em BRL",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (row.changePercent != null) {
                    MarketChangeBadge(
                        changePercent = row.changePercent,
                        trend = row.trend,
                        periodLabel = state.quote?.variationPeriodLabel
                    )
                } else if (state.quote != null) {
                    Text(
                        text = "Var. indisp.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Ver detalhes de ${row.descriptor.displayName}",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun MarketAssetGroupCard(
    rows: List<MarketAssetRowPresentation>,
    isWide: Boolean,
    onOpenAssetDetail: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val columns = if (isWide && rows.size > 1) 2 else 1
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        rows.chunked(columns).forEachIndexed { groupIndex, chunk ->
            if (groupIndex > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(8.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                chunk.forEach { row ->
                    Box(modifier = Modifier.weight(1f)) {
                        MarketAssetCompactRow(
                            row = row,
                            onOpen = { onOpenAssetDetail(row.descriptor.code) },
                            onToggleFavorite = { onToggleFavorite(row.descriptor.code) }
                        )
                    }
                }
                if (columns == 2 && chunk.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MarketAssetCompactRow(
    row: MarketAssetRowPresentation,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val state = row.uiState
    val subtitle = remember(row.ticker, row.exchangeLabel, row.originalCurrency, row.pairLabel, row.modalityLabel) {
        MarketPresentationMapper.formatCompactRowSubtitle(row)
    }
    val hasDiscreteStatus = row.isDelayed ||
        row.statusSeverity == MarketStatusSeverity.WARNING ||
        row.statusSeverity == MarketStatusSeverity.STALE

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = row.descriptor.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hasDiscreteStatus) {
                    val statusTint = if (row.statusSeverity == MarketStatusSeverity.WARNING) {
                        palette.warning
                    } else {
                        palette.textSecondary
                    }
                    val statusIcon = if (state.isOffline) Icons.Outlined.CloudOff else Icons.Outlined.Schedule
                    val statusLabel = when {
                        state.isOffline -> "Offline (cache)"
                        state.lastRefreshFailed -> "Falha na atualização"
                        row.statusSeverity == MarketStatusSeverity.STALE -> "Cache desatualizado"
                        else -> "Cotação com atraso"
                    }
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = statusLabel,
                        tint = statusTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (state.quote == null && state.isRefreshing) "Consultando..." else row.formattedPrice,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (state.quote != null) palette.textPrimary else palette.textSecondary,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (row.formattedConvertedBrl != null) {
                    Text(
                        text = "≈ ${row.formattedConvertedBrl}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
                if (row.changePercent != null) {
                    MarketChangeBadge(
                        changePercent = row.changePercent,
                        trend = row.trend,
                        periodLabel = null
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            MarketFavoriteStarButton(
                isFavorite = row.isFavorite,
                assetName = row.descriptor.displayName,
                onToggle = onToggleFavorite
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Ver detalhes de ${row.descriptor.displayName}",
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
