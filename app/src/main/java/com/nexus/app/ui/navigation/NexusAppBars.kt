package com.nexus.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.domain.attention.AttentionSignal
import com.nexus.app.ui.components.AnimatedMoreDots
import com.nexus.app.ui.components.FloatingDockTabItem
import com.nexus.app.ui.components.HeaderMarketTicker
import com.nexus.app.ui.components.MarketPulseItem
import com.nexus.app.ui.components.NexusFloatingGlassDock
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusWordmark
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

/**
 * Header minimalista do NOTYR:
 * - Esquerda: wordmark NOTYR.
 * - Centro: Ticker de mercado flutuante (sem card/borda, fade nas pontas), exclusivo na aba Início.
 * - Direita: botão `•••` com alvo de toque seguro >= 48dp e onda horizontal semântica quando há sinal.
 */
@Composable
internal fun NexusMainTopBar(
    showTicker: Boolean,
    tickerItems: List<MarketPulseItem>,
    tickerMarqueeEnabled: Boolean,
    tickerVelocityDpPerSec: Float,
    moreButtonSeverity: AttentionSeverity,
    onOpenMarket: () -> Unit,
    onOpenMarketTickerConfig: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    isMoreMenuOpen: Boolean = false
) {
    val palette = LocalNexusPalette.current
    val metrics = rememberNexusLayoutMetrics()
    val horizontalPad = metrics.horizontalPadding
    val verticalPad = if (metrics.isShortLandscape) 4.dp else 8.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.background.copy(alpha = 0.92f),
                        palette.background.copy(alpha = 0.62f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .nexusSafeHorizontalInsets(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = metrics.listMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexusWordmark(
                height = if (metrics.isUltraCompactPhone) 15.dp else 17.dp,
                color = palette.highlight,
                modifier = Modifier.padding(vertical = 2.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            if (showTicker && tickerItems.isNotEmpty()) {
                HeaderMarketTicker(
                    items = tickerItems,
                    onClick = onOpenMarket,
                    onLongClick = onOpenMarketTickerConfig,
                    marqueeEnabled = tickerMarqueeEnabled,
                    velocityDpPerSec = tickerVelocityDpPerSec,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.width(8.dp))

            NexusGlassPill(
                selected = isMoreMenuOpen,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                onClick = onOpenMoreMenu,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                AnimatedMoreDots(
                    severity = moreButtonSeverity,
                    isOpen = isMoreMenuOpen,
                    palette = palette
                )
            }
        }
    }
}

@Composable
internal fun NexusMainFloatingDock(
    currentTab: MainTab,
    tabSignals: Map<MainTab, AttentionSignal> = emptyMap(),
    onSelectTab: (MainTab) -> Unit,
    onQuickAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexusFloatingGlassDock(
        tabs = BOTTOM_NAV_TAB_ORDER.map { tab ->
            val (icon, selectedIcon) = when (tab) {
                MainTab.TASKS -> Icons.Outlined.TaskAlt to Icons.Filled.TaskAlt
                MainTab.AGENDA -> Icons.Outlined.CalendarMonth to Icons.Filled.CalendarMonth
                MainTab.HOME -> Icons.Outlined.Home to Icons.Filled.Home
                MainTab.FINANCE -> Icons.Outlined.AccountBalanceWallet to Icons.Filled.AccountBalanceWallet
                MainTab.EVENTS -> Icons.Outlined.ConfirmationNumber to Icons.Filled.ConfirmationNumber
            }
            val severity = if (tab == MainTab.HOME) {
                AttentionSeverity.NONE
            } else {
                tabSignals[tab]?.severity ?: AttentionSeverity.NONE
            }
            FloatingDockTabItem(
                id = tab,
                label = tab.label,
                icon = icon,
                selectedIcon = selectedIcon,
                attentionSeverity = severity
            )
        },
        selectedTab = currentTab,
        onSelectTab = onSelectTab,
        onQuickAction = onQuickAction,
        modifier = modifier
    )
}
