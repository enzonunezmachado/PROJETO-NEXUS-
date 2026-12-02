package com.nexus.app.ui.screens.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun EventGlassMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun EventDetailBottomDock(
    hasCover: Boolean,
    onChangeCover: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val dockBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF202024).copy(alpha = 0.88f),
                    Color(0xFF0C0C0E).copy(alpha = 0.94f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color(0xFFE3E6EB).copy(alpha = 0.96f)
                )
            )
        }
    }
    val dockBorderBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White,
                    Color(0xFFB0B6BF).copy(alpha = 0.65f)
                )
            )
        }
    }
    val primaryButtonContentColor = if (palette.isDark) palette.background else Color.White
    val pillContentColor = if (palette.isDark) Color.White else palette.textPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(dockBrush, RoundedCornerShape(30.dp))
                .border(BorderStroke(1.dp, dockBorderBrush), RoundedCornerShape(30.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onChangeCover,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.highlight,
                    contentColor = primaryButtonContentColor
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasCover) "Trocar Capa" else "Adicionar Capa", fontWeight = FontWeight.SemiBold)
            }

            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                onClick = onEdit
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = pillContentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Editar", style = MaterialTheme.typography.labelLarge, color = pillContentColor)
            }

            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Excluir evento",
                    tint = palette.danger
                )
            }
        }
    }
}

@Composable
internal fun VectorMiniMapBackdrop(
    isDark: Boolean,
    pinColor: Color,
    showCenterPin: Boolean,
    modifier: Modifier = Modifier
) {
    val bgTop = if (isDark) Color(0xFF101319) else Color(0xFFDCE2EA)
    val bgBottom = if (isDark) Color(0xFF0A0C10) else Color(0xFFCDD5DF)
    val gridColor = if (isDark) Color.White.copy(alpha = 0.055f) else Color(0xFF475569).copy(alpha = 0.12f)
    val arterialColor = if (isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF334155).copy(alpha = 0.22f)

    Canvas(
        modifier = modifier.background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val step = 28.dp.toPx()
        var x = step * 0.5f
        while (x < w) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            x += step
        }
        var y = step * 0.5f
        while (y < h) {
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            y += step
        }

        val road1 = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.30f, h * 0.58f, w * 0.65f, h * 0.44f, w, h * 0.28f)
        }
        val road2 = Path().apply {
            moveTo(w * 0.18f, 0f)
            cubicTo(w * 0.34f, h * 0.36f, w * 0.58f, h * 0.64f, w * 0.78f, h)
        }
        drawPath(road1, arterialColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        drawPath(road2, arterialColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        if (showCenterPin) {
            val center = Offset(w * 0.5f, h * 0.48f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to pinColor.copy(alpha = 0.28f),
                    0.5f to pinColor.copy(alpha = 0.10f),
                    1.0f to Color.Transparent,
                    center = center,
                    radius = 48.dp.toPx()
                ),
                radius = 48.dp.toPx(),
                center = center
            )
            drawCircle(
                color = pinColor.copy(alpha = 0.32f),
                radius = 16.dp.toPx(),
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawCircle(color = pinColor, radius = 6.dp.toPx(), center = center)
            drawCircle(
                color = if (isDark) Color(0xFF0B0D11) else Color.White,
                radius = 2.4.dp.toPx(),
                center = center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MiniMapFooter(
    isTabletWidth: Boolean,
    titleText: String,
    subtitleText: String,
    pinColor: Color,
    onOpenMaps: () -> Unit,
    onOpenRoute: () -> Unit
) {
    if (isTabletWidth) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniMapAddressSummary(
                titleText = titleText,
                subtitleText = subtitleText,
                pinColor = pinColor,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 14.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniMapActionButtons(onOpenMaps = onOpenMaps, onOpenRoute = onOpenRoute)
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniMapAddressSummary(
                titleText = titleText,
                subtitleText = subtitleText,
                pinColor = pinColor,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniMapActionButtons(onOpenMaps = onOpenMaps, onOpenRoute = onOpenRoute)
            }
        }
    }
}

@Composable
private fun MiniMapAddressSummary(
    titleText: String,
    subtitleText: String,
    pinColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(35.dp)
                .clip(CircleShape)
                .background(
                    if (palette.isDark) Color.White.copy(alpha = 0.08f)
                    else palette.surfaceElevated
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = pinColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitleText.isNotBlank()) {
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MiniMapActionButtons(
    onOpenMaps: () -> Unit,
    onOpenRoute: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusGlassPill(
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
        onClick = onOpenMaps
    ) {
        Icon(
            imageVector = Icons.Outlined.OpenInNew,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text("Mapa", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
    }
    NexusGlassPill(
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
        onClick = onOpenRoute
    ) {
        Icon(
            imageVector = Icons.Outlined.Directions,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text("Rota", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
    }
}
