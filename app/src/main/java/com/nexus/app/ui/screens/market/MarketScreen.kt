package com.nexus.app.ui.screens.market

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketAlertStatus
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.market.MarketFilterCategory
import com.nexus.app.ui.market.MarketOverviewPresentation
import com.nexus.app.ui.market.MarketPresentationMapper
import com.nexus.app.ui.screens.MarketAlertEditorSheet
import com.nexus.app.ui.screens.MarketAlertEditorState
import com.nexus.app.ui.screens.MarketAlertsSectionCard
import com.nexus.app.ui.screens.more.TopSubScreenBar
import com.nexus.app.ui.screens.rememberMarketNotificationPermissionState
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun MarketScreen(
    quoteStates: Map<String, MarketQuoteUiState>,
    favoriteCodes: List<String> = emptyList(),
    alerts: List<MarketPriceAlert> = emptyList(),
    onRefreshAsset: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onAutoRefreshIfStale: () -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onCreateAlert: (String, MarketAlertCondition, Double, Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateAlert: (String, String, MarketAlertCondition, Double, Boolean) -> Unit = { _, _, _, _, _ -> },
    onToggleAlertActive: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteAlert: (String) -> Unit = {},
    onOpenAssetDetail: (String) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    var selectedFilter by remember { mutableStateOf(MarketFilterCategory.SUMMARY) }
    var alertEditorState by remember { mutableStateOf<MarketAlertEditorState?>(null) }
    val (hasNotificationPermission, requestNotificationPermission) =
        rememberMarketNotificationPermissionState()

    val overview = remember(quoteStates, favoriteCodes) {
        MarketPresentationMapper.buildOverview(
            states = quoteStates,
            favoriteCodes = favoriteCodes
        )
    }
    val alertRows = remember(alerts, quoteStates) {
        MarketPresentationMapper.buildAlertRows(
            alerts = alerts,
            states = quoteStates
        )
    }
    val highlightRows = remember(overview, favoriteCodes) {
        MarketPresentationMapper.pickHighlightRows(
            overview = overview,
            favoriteCodes = favoriteCodes,
            limit = 4
        )
    }

    val waitingAlertsCount = remember(alerts) {
        alerts.count { it.status == MarketAlertStatus.WAITING }
    }
    val triggeredAlertsCount = remember(alerts) {
        alerts.count { it.status == MarketAlertStatus.TRIGGERED }
    }
    val alertsSummary = when {
        alerts.isEmpty() -> "Nenhum configurado"
        triggeredAlertsCount > 0 -> "$waitingAlertsCount ativo(s) · $triggeredAlertsCount disparado(s)"
        else -> "$waitingAlertsCount ativo(s)"
    }
    val openNewAlertEditor = {
        alertEditorState = MarketAlertEditorState(
            initialAssetCode = favoriteCodes.firstOrNull() ?: MarketAssetCatalog.USD_BRL_CODE,
            lockAssetSelection = false
        )
    }

    LaunchedEffect(Unit) {
        onAutoRefreshIfStale()
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (showTopBar) {
            TopSubScreenBar(title = "Mercado", onBack = onBack)
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "mkt_metadata_strip") {
                    MarketMetadataStrip(
                        overview = overview,
                        showSingleRefreshAction = showTopBar,
                        onRefreshAll = onRefreshAll
                    )
                }

                item(key = "mkt_category_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MarketFilterCategory.entries.forEach { filter ->
                            val isSelected = selectedFilter == filter
                            val label = when (filter) {
                                MarketFilterCategory.WATCHLIST ->
                                    if (overview.watchlist.isNotEmpty()) "${filter.label} (${overview.watchlist.size})" else filter.label
                                MarketFilterCategory.ALERTS ->
                                    if (alerts.isNotEmpty()) "${filter.label} (${alerts.size})" else filter.label
                                else -> filter.label
                            }
                            NexusGlassPill(
                                selected = isSelected,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                onClick = { selectedFilter = filter }
                            ) {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) palette.background else palette.textPrimary
                                )
                            }
                        }
                    }
                }

                when (selectedFilter) {
                    MarketFilterCategory.SUMMARY -> {
                        if (highlightRows.isNotEmpty()) {
                            item(key = "mkt_summary_highlights") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SectionHeader(
                                        title = "Destaques",
                                        trailing = if (favoriteCodes.isNotEmpty()) "Favoritos e referências" else "Principais ativos"
                                    )
                                    MarketHighlightsGridOrRow(
                                        rows = highlightRows,
                                        isWide = isWide,
                                        onOpenAssetDetail = onOpenAssetDetail
                                    )
                                }
                            }
                        }

                        item(key = "mkt_summary_shortcuts") {
                            val watchlistSubtitle = if (overview.watchlist.isEmpty()) {
                                "Nenhum favorito · toque na ★ nos ativos"
                            } else {
                                "${overview.watchlist.size} ativo(s) marcado(s)"
                            }
                            val alertsTint = if (triggeredAlertsCount > 0) palette.positive else palette.highlight

                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MarketCompactShortcutBanner(
                                        title = "Acompanhamento",
                                        subtitle = watchlistSubtitle,
                                        icon = Icons.Outlined.StarOutline,
                                        iconTint = palette.warning,
                                        onClick = { selectedFilter = MarketFilterCategory.WATCHLIST },
                                        modifier = Modifier.weight(1f)
                                    )
                                    MarketCompactShortcutBanner(
                                        title = "Alertas de preço",
                                        subtitle = alertsSummary,
                                        icon = Icons.Outlined.NotificationsActive,
                                        iconTint = alertsTint,
                                        onClick = { selectedFilter = MarketFilterCategory.ALERTS },
                                        actionLabel = "Novo",
                                        onActionClick = openNewAlertEditor,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MarketCompactShortcutBanner(
                                        title = "Acompanhamento",
                                        subtitle = watchlistSubtitle,
                                        icon = Icons.Outlined.StarOutline,
                                        iconTint = palette.warning,
                                        onClick = { selectedFilter = MarketFilterCategory.WATCHLIST }
                                    )
                                    MarketCompactShortcutBanner(
                                        title = "Alertas de preço",
                                        subtitle = alertsSummary,
                                        icon = Icons.Outlined.NotificationsActive,
                                        iconTint = alertsTint,
                                        onClick = { selectedFilter = MarketFilterCategory.ALERTS },
                                        actionLabel = "Novo",
                                        onActionClick = openNewAlertEditor
                                    )
                                }
                            }
                        }

                        item(key = "mkt_summary_categories") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Categorias",
                                    trailing = "Toque para explorar"
                                )
                                MarketCategorySummaryGrid(
                                    overview = overview,
                                    isWide = isWide,
                                    onSelectCategory = { category -> selectedFilter = category }
                                )
                            }
                        }
                    }

                    MarketFilterCategory.WATCHLIST -> {
                        item(key = "mkt_section_watchlist") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Acompanhamento",
                                    trailing = if (overview.watchlist.isEmpty()) {
                                        "Sem favoritos"
                                    } else {
                                        "${overview.watchlist.size} favorito(s)"
                                    }
                                )
                                if (overview.watchlist.isEmpty()) {
                                    MarketWatchlistEmptyCard(
                                        onExploreAssets = { selectedFilter = MarketFilterCategory.CURRENCY }
                                    )
                                } else {
                                    MarketWatchlistCard(
                                        rows = overview.watchlist,
                                        onOpenAssetDetail = onOpenAssetDetail,
                                        onToggleFavorite = onToggleFavorite
                                    )
                                }
                            }
                        }
                    }

                    MarketFilterCategory.ALERTS -> {
                        item(key = "mkt_section_alerts") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Alertas de preço",
                                    trailing = alertsSummary,
                                    actionLabel = "Novo alerta",
                                    onAction = openNewAlertEditor
                                )
                                MarketAlertsSectionCard(
                                    alertRows = alertRows,
                                    hasNotificationPermission = hasNotificationPermission,
                                    onRequestNotificationPermission = requestNotificationPermission,
                                    onCreateAlert = openNewAlertEditor,
                                    onEditAlert = { alert ->
                                        alertEditorState = MarketAlertEditorState(
                                            existingAlert = alert,
                                            initialAssetCode = alert.assetCode,
                                            lockAssetSelection = true
                                        )
                                    },
                                    onToggleAlertActive = { alert, active ->
                                        onToggleAlertActive(alert.id, alert.assetCode, active)
                                    },
                                    onDeleteAlert = { alert -> onDeleteAlert(alert.id) },
                                    onOpenAssetDetail = onOpenAssetDetail
                                )
                            }
                        }
                    }

                    MarketFilterCategory.CURRENCY -> {
                        item(key = "mkt_section_currencies") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Moedas",
                                    trailing = "${overview.currencies.size} ativos · BRL"
                                )
                                MarketAssetGroupCard(
                                    rows = overview.currencies,
                                    isWide = isWide,
                                    onOpenAssetDetail = onOpenAssetDetail,
                                    onToggleFavorite = onToggleFavorite
                                )
                            }
                        }
                    }

                    MarketFilterCategory.CRYPTO -> {
                        item(key = "mkt_section_crypto") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Criptomoedas",
                                    trailing = "${overview.cryptos.size} ativos · 24h"
                                )
                                MarketAssetGroupCard(
                                    rows = overview.cryptos,
                                    isWide = isWide,
                                    onOpenAssetDetail = onOpenAssetDetail,
                                    onToggleFavorite = onToggleFavorite
                                )
                            }
                        }
                    }

                    MarketFilterCategory.INDEX -> {
                        item(key = "mkt_section_indices") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Índices",
                                    trailing = "${overview.indices.size} ativos · B3 e EUA"
                                )
                                MarketAssetGroupCard(
                                    rows = overview.indices,
                                    isWide = isWide,
                                    onOpenAssetDetail = onOpenAssetDetail,
                                    onToggleFavorite = onToggleFavorite
                                )
                            }
                        }
                    }

                    MarketFilterCategory.STOCK -> {
                        item(key = "mkt_section_stocks") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Ações",
                                    trailing = "${overview.stocks.size} ativos · B3 e Nasdaq"
                                )
                                MarketAssetGroupCard(
                                    rows = overview.stocks,
                                    isWide = isWide,
                                    onOpenAssetDetail = onOpenAssetDetail,
                                    onToggleFavorite = onToggleFavorite
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    alertEditorState?.let { editor ->
        MarketAlertEditorSheet(
            editorState = editor,
            quoteStates = quoteStates,
            hasNotificationPermission = hasNotificationPermission,
            onRequestNotificationPermission = requestNotificationPermission,
            onSaveCreate = onCreateAlert,
            onSaveUpdate = onUpdateAlert,
            onDismiss = { alertEditorState = null }
        )
    }
}

@Composable
private fun MarketMetadataStrip(
    overview: MarketOverviewPresentation,
    showSingleRefreshAction: Boolean,
    onRefreshAll: () -> Unit
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildString {
                    append("${overview.loadedAssetCount}/${overview.activeAssetCount} ativos")
                    overview.formattedLastSyncAt?.let { append(" · Coleta $it") }
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (overview.isOffline || overview.staleOrFailedCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (overview.isOffline) Icons.Outlined.CloudOff else Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = palette.warning,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (overview.isOffline) {
                            "Modo offline · exibindo último cache"
                        } else {
                            "${overview.staleOrFailedCount} pendente(s)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warning
                    )
                }
            }
        }
        if (showSingleRefreshAction) {
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                onClick = if (overview.isAnyRefreshing) null else onRefreshAll
            ) {
                if (overview.isAnyRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Atualizando", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Atualizar cotações",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Atualizar", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun MarketCompactShortcutBanner(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val palette = LocalNexusPalette.current
    NexusGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (actionLabel != null && onActionClick != null) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        onClick = onActionClick
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Abrir $title",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
