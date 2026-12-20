package com.nexus.app.ui.navigation

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.FloatingDockTabItem
import com.nexus.app.ui.components.NexusFloatingGlassDock
import com.nexus.app.ui.components.NexusGeminiSparkleIcon
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusWordmark
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.isReducedMotionEnabled
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics

@Composable
internal fun NexusMainTopBar(
    hasRoutineAttention: Boolean,
    onOpenSmartInput: () -> Unit,
    onOpenRoutineAssistant: () -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    isMoreMenuOpen: Boolean = false
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val bellRotation = if (hasRoutineAttention && !reducedMotion) {
        val bellTransition = rememberInfiniteTransition(label = "RoutineBell")
        val angle by bellTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 3600
                    0f at 0
                    -12f at 140
                    12f at 280
                    -9f at 420
                    9f at 560
                    -4f at 700
                    0f at 840
                    0f at 3600
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "BellSwing"
        )
        angle
    } else {
        0f
    }

    val metrics = rememberNexusLayoutMetrics()
    val horizontalPad = metrics.horizontalPadding
    val verticalPad = if (metrics.isShortLandscape) 6.dp else 10.dp
    val actionGap = if (metrics.isUltraCompactPhone) 6.dp else 8.dp
    val iconPadding = if (metrics.isUltraCompactPhone) 10.dp else 12.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.background.copy(alpha = 0.82f),
                        palette.background.copy(alpha = 0.40f),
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexusWordmark(
                height = if (metrics.isUltraCompactPhone) 15.dp else 17.dp,
                color = palette.highlight,
                modifier = Modifier.padding(vertical = 2.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(actionGap)
            ) {
                NexusGlassPill(
                    contentPadding = PaddingValues(
                        horizontal = if (metrics.isUltraCompactPhone) 10.dp else 13.dp,
                        vertical = 10.dp
                    ),
                    onClick = onOpenSmartInput
                ) {
                    NexusGeminiSparkleIcon(size = 14.dp, tint = palette.highlight)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "IA",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(iconPadding),
                    onClick = onOpenRoutineAssistant
                ) {
                    Box {
                        Icon(
                            imageVector = if (hasRoutineAttention) {
                                Icons.Outlined.NotificationsActive
                            } else {
                                Icons.Outlined.Notifications
                            },
                            contentDescription = "Assistente de Rotina",
                            tint = if (hasRoutineAttention) palette.highlight else palette.textPrimary,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer {
                                    rotationZ = bellRotation
                                    transformOrigin = TransformOrigin(0.5f, 0.15f)
                                }
                        )
                        if (hasRoutineAttention) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-1).dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.warning)
                            )
                        }
                    }
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(iconPadding),
                    onClick = onOpenGlobalSearch
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Pesquisa global",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                NexusGlassPill(
                    selected = isMoreMenuOpen,
                    contentPadding = PaddingValues(iconPadding),
                    onClick = onOpenMoreMenu
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "Mais opções",
                        tint = if (isMoreMenuOpen) palette.background else palette.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun NexusMainFloatingDock(
    currentTab: MainTab,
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
            FloatingDockTabItem(
                id = tab,
                label = tab.label,
                icon = icon,
                selectedIcon = selectedIcon
            )
        },
        selectedTab = currentTab,
        onSelectTab = onSelectTab,
        onQuickAction = onQuickAction,
        modifier = modifier
    )
}
