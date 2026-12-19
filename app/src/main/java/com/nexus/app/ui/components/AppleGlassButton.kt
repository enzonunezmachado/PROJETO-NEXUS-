package com.nexus.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.theme.LocalGlassEnabled
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.isReducedMotionEnabled

@Composable
fun AppleGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit
) {
    val isGlassEnabled = LocalGlassEnabled.current
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val haptic = LocalHapticFeedback.current

    if (!isGlassEnabled) {
        val container = if (emphasized) palette.highlight else palette.surfaceElevated
        val contentClr = if (emphasized) {
            if (palette.isDark) palette.background else Color.White
        } else {
            palette.textPrimary
        }
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            modifier = modifier.defaultMinSize(minHeight = 48.dp),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = contentClr,
                disabledContainerColor = container.copy(alpha = 0.35f),
                disabledContentColor = contentClr.copy(alpha = 0.6f)
            ),
            border = if (emphasized) null else BorderStroke(1.dp, palette.border),
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content
        )
        return
    }

    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "AppleGlassButtonScale"
    )
    val pressAlpha = when {
        !enabled -> 0.50f
        isPressed -> 0.84f
        else -> 1f
    }

    val emphasizedBrush = remember(palette.isDark, palette.highlight) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFFE4E7EE).copy(alpha = 0.92f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    palette.highlight.copy(alpha = 0.96f),
                    palette.highlight.copy(alpha = 0.86f)
                )
            )
        }
    }
    val resolvedContentColor = if (emphasized) {
        if (palette.isDark) palette.background else Color.White
    } else {
        palette.textPrimary
    }

    val surfaceMod = if (emphasized) {
        Modifier
            .clip(shape)
            .background(emphasizedBrush, shape)
            .border(
                BorderStroke(
                    1.dp,
                    if (palette.isDark) Color.White else palette.highlight.copy(alpha = 0.9f)
                ),
                shape
            )
    } else {
        Modifier.appleGlassSurface(
            shape = shape,
            isDark = palette.isDark,
            elevated = true
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = pressAlpha
            }
            .then(surfaceMod)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            ProvideTextStyle(value = MaterialTheme.typography.labelLarge) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}
