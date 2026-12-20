package com.nexus.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Classes adaptativas de largura alinhadas ao Material Design 3 e Apple HIG.
 */
enum class NexusWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

/**
 * Métricas puras de responsividade para celulares compactos (<360dp), padrão,
 * paisagem de baixa altura (<480dp), dobráveis e tablets.
 */
@Immutable
data class NexusLayoutMetrics(
    val widthClass: NexusWindowWidthClass,
    val isUltraCompactPhone: Boolean,
    val isLandscape: Boolean,
    val isShortLandscape: Boolean,
    val horizontalPaddingDp: Int,
    val cardGridColumns: Int,
    val listMaxWidthDp: Int,
    val sheetMaxWidthDp: Int,
    val dockBottomClearanceDp: Int,
    val minTouchTargetDp: Int,
    val actionSpacingDp: Int
) {
    val horizontalPadding: Dp get() = horizontalPaddingDp.dp
    val listMaxWidth: Dp get() = listMaxWidthDp.dp
    val sheetMaxWidth: Dp get() = sheetMaxWidthDp.dp
    val dockBottomClearance: Dp get() = dockBottomClearanceDp.dp
    val minTouchTarget: Dp get() = minTouchTargetDp.dp
    val actionSpacing: Dp get() = actionSpacingDp.dp
    val useTwoColumnContent: Boolean get() = cardGridColumns >= 2
}

/**
 * Resolve métricas responsivas a partir das dimensões disponíveis em dp.
 * Mantida pura (sem dependências Android) para cobertura direta em testes unitários.
 */
fun resolveNexusLayoutMetrics(
    widthDp: Int,
    heightDp: Int
): NexusLayoutMetrics {
    val safeWidth = widthDp.coerceAtLeast(1)
    val safeHeight = heightDp.coerceAtLeast(1)

    val widthClass = when {
        safeWidth >= 840 -> NexusWindowWidthClass.EXPANDED
        safeWidth >= 600 -> NexusWindowWidthClass.MEDIUM
        else -> NexusWindowWidthClass.COMPACT
    }
    val isUltraCompactPhone = safeWidth < 360
    val isLandscape = safeWidth > safeHeight
    val isShortLandscape = isLandscape && safeHeight < 480

    val horizontalPaddingDp = when {
        isUltraCompactPhone -> 12
        widthClass == NexusWindowWidthClass.EXPANDED -> 24
        widthClass == NexusWindowWidthClass.MEDIUM -> 20
        else -> 16
    }

    val cardGridColumns = when {
        safeWidth >= 1040 -> 3
        safeWidth >= 680 -> 2
        else -> 1
    }

    val dockBottomClearanceDp = if (isShortLandscape) 86 else 112
    val minTouchTargetDp = if (isUltraCompactPhone) 44 else 48
    val actionSpacingDp = 8

    return NexusLayoutMetrics(
        widthClass = widthClass,
        isUltraCompactPhone = isUltraCompactPhone,
        isLandscape = isLandscape,
        isShortLandscape = isShortLandscape,
        horizontalPaddingDp = horizontalPaddingDp,
        cardGridColumns = cardGridColumns,
        listMaxWidthDp = 1080,
        sheetMaxWidthDp = 640,
        dockBottomClearanceDp = dockBottomClearanceDp,
        minTouchTargetDp = minTouchTargetDp,
        actionSpacingDp = actionSpacingDp
    )
}

@Composable
fun rememberNexusLayoutMetrics(
    maxWidth: Dp? = null,
    maxHeight: Dp? = null
): NexusLayoutMetrics {
    val configuration = LocalConfiguration.current
    val w = maxWidth?.value?.toInt() ?: configuration.screenWidthDp
    val h = maxHeight?.value?.toInt() ?: configuration.screenHeightDp
    return remember(w, h) {
        resolveNexusLayoutMetrics(widthDp = w, heightDp = h)
    }
}

/**
 * Aplica apenas os insets horizontais seguros (recorte de câmera/notch em paisagem
 * e barras laterais de gestos), sem duplicar statusBar/navigationBar verticais.
 */
@Composable
fun Modifier.nexusSafeHorizontalInsets(): Modifier =
    this.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

/**
 * Centraliza conteúdo em telas largas/tablets mantendo largura máxima confortável para leitura.
 */
@Composable
fun NexusAdaptiveContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1080.dp,
    applySafeHorizontalInsets: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applySafeHorizontalInsets) Modifier.nexusSafeHorizontalInsets() else Modifier),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content
        )
    }
}
