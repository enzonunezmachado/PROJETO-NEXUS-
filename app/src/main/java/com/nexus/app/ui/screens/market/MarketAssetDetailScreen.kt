package com.nexus.app.ui.screens.market

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketHistoryCalculations
import com.nexus.app.domain.model.MarketHistoryRange
import com.nexus.app.domain.model.MarketHistoryUiState
import com.nexus.app.domain.model.MarketPriceAlert
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.ui.components.MarketChangeBadge
import com.nexus.app.ui.components.MarketFavoriteStarButton
import com.nexus.app.ui.components.MarketModalityBadge
import com.nexus.app.ui.components.MarketStatusBannerRow
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.charts.MarketHistoryChartCard
import com.nexus.app.ui.market.MarketAssetDetailPresentation
import com.nexus.app.ui.market.MarketPresentationMapper
import com.nexus.app.ui.screens.MarketAlertEditorSheet
import com.nexus.app.ui.screens.MarketAlertEditorState
import com.nexus.app.ui.screens.MarketAssetAlertsCard
import com.nexus.app.ui.screens.more.TopSubScreenBar
import com.nexus.app.ui.screens.rememberMarketNotificationPermissionState
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun MarketAssetDetailScreen(
    assetCode: String,
    quoteStates: Map<String, MarketQuoteUiState>,
    historyStates: Map<MarketHistoryRange, MarketHistoryUiState> = emptyMap(),
    isFavorite: Boolean = false,
    alerts: List<MarketPriceAlert> = emptyList(),
    onRefreshAsset: (String) -> Unit,
    onLoadHistory: (String, MarketHistoryRange, Boolean) -> Unit = { _, _, _ -> },
    onToggleFavorite: (String) -> Unit = {},
    onCreateAlert: (String, MarketAlertCondition, Double, Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateAlert: (String, String, MarketAlertCondition, Double, Boolean) -> Unit = { _, _, _, _, _ -> },
    onToggleAlertActive: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteAlert: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val descriptor = remember(assetCode) {
        MarketAssetCatalog.findByCode(assetCode) ?: MarketAssetCatalog.USD_BRL
    }
    var alertEditorState by remember { mutableStateOf<MarketAlertEditorState?>(null) }
    val (hasNotificationPermission, requestNotificationPermission) =
        rememberMarketNotificationPermissionState()
    val supportedRanges = remember(descriptor.code) {
        MarketHistoryCalculations.supportedRangesFor(descriptor.code)
    }
    var selectedRange by remember(descriptor.code) {
        mutableStateOf(MarketHistoryCalculations.defaultRangeFor(descriptor.code))
    }
    val activeHistoryState = historyStates[selectedRange]

    LaunchedEffect(descriptor.code, selectedRange) {
        onLoadHistory(descriptor.code, selectedRange, false)
    }

    val state = quoteStates[descriptor.code] ?: MarketQuoteUiState(assetCode = descriptor.code)
    val usdBrlState = quoteStates[MarketAssetCatalog.USD_BRL_CODE]
    val detail = remember(descriptor, state, usdBrlState, activeHistoryState, isFavorite) {
        MarketPresentationMapper.buildDetail(
            descriptor = descriptor,
            state = state,
            usdBrlState = usdBrlState,
            historyState = activeHistoryState,
            isFavorite = isFavorite
        )
    }
    val assetAlertRows = remember(alerts, quoteStates, descriptor.code) {
        MarketPresentationMapper.buildAlertRows(
            alerts = alerts.filter { it.assetCode == descriptor.code },
            states = quoteStates
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopSubScreenBar(title = detail.descriptor.displayName, onBack = onBack)

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTwoPane = maxWidth >= 840.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isTwoPane) {
                    item(key = "detail_two_pane") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(0.44f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MarketAssetDetailHeroCard(
                                    detail = detail,
                                    onRefresh = { onRefreshAsset(descriptor.code) },
                                    onToggleFavorite = { onToggleFavorite(descriptor.code) }
                                )
                                MarketAssetDetailMetadataCard(detail = detail)
                            }
                            Column(
                                modifier = Modifier.weight(0.56f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MarketHistoryChartCard(
                                    descriptor = descriptor,
                                    selectedRange = selectedRange,
                                    supportedRanges = supportedRanges,
                                    historyState = activeHistoryState,
                                    onSelectRange = { range -> selectedRange = range },
                                    onRefreshRange = { onLoadHistory(descriptor.code, selectedRange, true) }
                                )
                                MarketAssetAlertsCard(
                                    descriptor = descriptor,
                                    alertRows = assetAlertRows,
                                    hasNotificationPermission = hasNotificationPermission,
                                    onRequestNotificationPermission = requestNotificationPermission,
                                    onCreateAlertForAsset = {
                                        alertEditorState = MarketAlertEditorState(
                                            initialAssetCode = descriptor.code,
                                            lockAssetSelection = true
                                        )
                                    },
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
                                    onDeleteAlert = { alert -> onDeleteAlert(alert.id) }
                                )
                            }
                        }
                    }
                } else {
                    item(key = "detail_hero") {
                        MarketAssetDetailHeroCard(
                            detail = detail,
                            onRefresh = { onRefreshAsset(descriptor.code) },
                            onToggleFavorite = { onToggleFavorite(descriptor.code) }
                        )
                    }

                    item(key = "detail_history_chart") {
                        MarketHistoryChartCard(
                            descriptor = descriptor,
                            selectedRange = selectedRange,
                            supportedRanges = supportedRanges,
                            historyState = activeHistoryState,
                            onSelectRange = { range -> selectedRange = range },
                            onRefreshRange = { onLoadHistory(descriptor.code, selectedRange, true) }
                        )
                    }

                    item(key = "detail_alerts") {
                        MarketAssetAlertsCard(
                            descriptor = descriptor,
                            alertRows = assetAlertRows,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = requestNotificationPermission,
                            onCreateAlertForAsset = {
                                alertEditorState = MarketAlertEditorState(
                                    initialAssetCode = descriptor.code,
                                    lockAssetSelection = true
                                )
                            },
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
                            onDeleteAlert = { alert -> onDeleteAlert(alert.id) }
                        )
                    }

                    item(key = "detail_metadata") {
                        MarketAssetDetailMetadataCard(detail = detail)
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
private fun MarketAssetDetailHeroCard(
    detail: MarketAssetDetailPresentation,
    onRefresh: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val state = detail.uiState

    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = detail.pairLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                if (detail.exchangeLabel != null) {
                    MarketModalityBadge(label = detail.exchangeLabel)
                }
                MarketModalityBadge(label = detail.categoryLabel)
                if (detail.modalityLabel != null) {
                    MarketModalityBadge(label = detail.modalityLabel)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                MarketFavoriteStarButton(
                    isFavorite = detail.isFavorite,
                    assetName = detail.descriptor.displayName,
                    onToggle = onToggleFavorite
                )

                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isRefreshing,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.highlight
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Atualizar ${detail.descriptor.displayName}",
                            tint = palette.highlight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.quote == null && state.isRefreshing) "Consultando..." else detail.formattedPrice,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (state.quote != null) palette.textPrimary else palette.textSecondary
            )

            if (detail.changePercent != null) {
                MarketChangeBadge(
                    changePercent = detail.changePercent,
                    trend = detail.trend,
                    periodLabel = detail.variationPeriodLabel
                )
            } else if (state.quote != null) {
                Text(
                    text = "Variação indisponível",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        if (detail.formattedConvertedBrl != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Conversão aproximada: ${detail.formattedConvertedBrl}",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            detail.convertedBrlDetailNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
        } else if (detail.convertedBrlDetailNote != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail.convertedBrlDetailNote,
                style = MaterialTheme.typography.labelSmall,
                color = palette.warning
            )
        }

        if (detail.delayNotice != null && state.quote != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = detail.delayNotice,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        if (detail.formattedBidPrice != null || detail.formattedAskPrice != null || detail.formattedPreviousClose != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                detail.formattedBidPrice?.let { bid ->
                    DetailMiniMetric(
                        label = "Compra",
                        value = bid,
                        modifier = Modifier.weight(1f)
                    )
                }
                detail.formattedAskPrice?.let { ask ->
                    DetailMiniMetric(
                        label = "Venda",
                        value = ask,
                        modifier = Modifier.weight(1f)
                    )
                }
                detail.formattedPreviousClose?.let { prev ->
                    DetailMiniMetric(
                        label = "Ref. anterior",
                        value = prev,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (state.quote != null) {
            MarketStatusBannerRow(state = state)
        } else if (!state.isRefreshing) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.statusMessage ?: "Sem cotação armazenada para este ativo.",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.isOffline || state.lastRefreshFailed) palette.warning else palette.textSecondary
            )
        }
    }
}

@Composable
private fun DetailMiniMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun MarketAssetDetailMetadataCard(detail: MarketAssetDetailPresentation) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Informações da cotação",
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))
        DetailMetadataRow(label = "Ativo", value = detail.descriptor.displayName)
        DetailMetadataDivider()
        DetailMetadataRow(label = "Ticker / Código", value = detail.ticker)
        if (detail.exchangeLabel != null) {
            DetailMetadataDivider()
            DetailMetadataRow(label = "Bolsa / Mercado", value = detail.exchangeLabel)
        }
        DetailMetadataDivider()
        DetailMetadataRow(label = "Moeda original", value = detail.originalCurrencyLabel)
        if (detail.formattedConvertedBrl != null || detail.convertedBrlDetailNote != null) {
            DetailMetadataDivider()
            DetailMetadataRow(
                label = "Valor em BRL",
                value = detail.formattedConvertedBrl ?: "Indisponível (sem câmbio USD/BRL)"
            )
        }
        DetailMetadataDivider()
        DetailMetadataRow(
            label = "Modalidade",
            value = buildString {
                append(detail.modalityLabel ?: "Não aplicável / Aguardando coleta")
                if (detail.isDelayed && detail.delayNotice != null) {
                    append(" · ${detail.delayNotice}")
                }
            }
        )
        DetailMetadataDivider()
        DetailMetadataRow(
            label = "Variação",
            value = detail.formattedChangeWithPeriod ?: "Indisponível"
        )
        DetailMetadataDivider()
        DetailMetadataRow(label = "Fonte dos dados", value = detail.sourceName ?: "Ainda não consultado")
        DetailMetadataDivider()
        DetailMetadataRow(
            label = "Horário na fonte",
            value = detail.formattedSourceTimestamp ?: "Indisponível"
        )
        DetailMetadataDivider()
        DetailMetadataRow(
            label = "Última coleta local",
            value = detail.formattedFetchedAt ?: "Ainda não armazenado"
        )
        DetailMetadataDivider()
        DetailMetadataRow(label = "Estado do cache", value = detail.cacheStatusLabel)
        DetailMetadataDivider()
        DetailMetadataRow(label = "Conectividade", value = detail.connectivityStatusLabel)
    }
}

@Composable
private fun DetailMetadataRow(label: String, value: String) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            modifier = Modifier.weight(0.45f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun DetailMetadataDivider() {
    HorizontalDivider(color = LocalNexusPalette.current.border)
}
