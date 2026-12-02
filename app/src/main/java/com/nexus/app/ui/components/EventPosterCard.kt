package com.nexus.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.ui.theme.CoverFraming
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import java.io.File

@Composable
fun EventPosterCard(
    item: EventWithDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val ev = item.event
    val hasCover = !ev.coverUri.isNullOrBlank()
    val framing = visualPrefs.coverFramings[ev.id] ?: CoverFraming()
    val isRecurring = ev.recurrenceId != null || RecurrenceEngine.parseVirtualOccurrenceId(ev.id) != null
    val showTicketBadge = ev.ticketStatus != TicketStatus.FREE || item.estimatedTotalCostCents > 0L

    val dateLabel = if (ev.isAllDay) {
        "${DateTimeUtils.formatDate(ev.startAt)} · Dia inteiro"
    } else {
        "${DateTimeUtils.formatDate(ev.startAt)} · ${DateTimeUtils.formatTime(ev.startAt)}–${DateTimeUtils.formatTime(ev.endAt)}"
    }
    val placeText = listOf(ev.locationName, ev.city).filter { it.isNotBlank() }.joinToString(", ")

    val ticketAccent = when (ev.ticketStatus) {
        TicketStatus.PAID, TicketStatus.BOUGHT, TicketStatus.FREE -> palette.positive
        TicketStatus.PENDING, TicketStatus.PARTIALLY_PAID, TicketStatus.NOT_BOUGHT -> palette.warning
        TicketStatus.CANCELLED -> palette.danger
    }

    if (hasCover) {
        val shape = RoundedCornerShape(26.dp)
        val monochromeFilter = remember(ev.coverTintMonochrome) {
            if (ev.coverTintMonochrome) {
                ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            } else {
                null
            }
        }
        val modelData: Any = remember(ev.coverUri) {
            val raw = ev.coverUri.orEmpty()
            if (raw.startsWith("/")) File(raw) else raw
        }

        EventAmbientGlowContainer(
            coverUri = ev.coverUri,
            fallbackTitle = "${ev.name} ${ev.locationName} ${ev.city}",
            isMonochromeCover = ev.coverTintMonochrome,
            eventGlowBoost = framing.glowBoost,
            modifier = modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .nexusTactileClickable(onClick = onClick)
                    .background(if (palette.isDark) Color(0xFF0A0A0C) else palette.surface, shape)
                    .border(
                        BorderStroke(
                            1.dp,
                            if (palette.isDark) Color.White.copy(alpha = 0.20f) else palette.border
                        ),
                        shape
                    )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(188.dp)
                            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(modelData)
                                .crossfade(true)
                                .build(),
                            contentDescription = ev.name,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, framing.focusY),
                            colorFilter = monochromeFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = framing.scale
                                    scaleY = framing.scale
                                }
                        )

                        // Gradientes suaves nas bordas e base para integrar imagem, texto e superfície do tema
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                                        0.38f to Color.Transparent,
                                        0.68f to if (palette.isDark) {
                                            Color(0xFF0A0A0C).copy(alpha = 0.72f)
                                        } else {
                                            palette.surface.copy(alpha = 0.78f)
                                        },
                                        1.0f to if (palette.isDark) Color(0xFF0A0A0C) else palette.surface
                                    )
                                )
                        )

                        val topPillTextColor = if (palette.isDark) Color.White else palette.textPrimary

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = topPillTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (showTicketBadge) {
                                NexusGlassPill(
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = ev.ticketStatus.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (ev.ticketStatus == TicketStatus.FREE) topPillTextColor else ticketAccent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = ev.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (palette.isDark) Color.White else palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (placeText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = if (palette.isDark) Color.White.copy(alpha = 0.76f) else palette.textSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = placeText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (palette.isDark) Color.White.copy(alpha = 0.76f) else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Metadados inferiores compactos (custo, categoria, tarefas vinculadas)
                    val hasFooterMeta = item.category != null || item.estimatedTotalCostCents > 0L || item.linkedTasks.isNotEmpty() || isRecurring
                    if (hasFooterMeta) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                item.category?.let { cat ->
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isRecurring) {
                                    Icon(
                                        imageVector = Icons.Outlined.Repeat,
                                        contentDescription = "Recorrente",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (item.linkedTasks.isNotEmpty()) {
                                    val done = item.linkedTasks.count { it.task.status.isTerminal }
                                    Text(
                                        text = "$done/${item.linkedTasks.size} tarefas",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                }
                                if (item.checklistTotalCount > 0) {
                                    Text(
                                        text = "${item.checklistDoneCount}/${item.checklistTotalCount} itens",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            if (item.estimatedTotalCostCents > 0L) {
                                Text(
                                    text = DateTimeUtils.formatBrl(item.estimatedTotalCostCents),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.highlight
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Card Tipográfico Glass limpo para eventos sem capa (ex: Corridinha de Quinta recorrente)
        NexusGlassSurface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            elevated = true,
            contentPadding = PaddingValues(0.dp),
            onClick = onClick
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                NexusHalftoneSphere(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 26.dp, y = (-26).dp)
                        .size(92.dp),
                    spacingDp = 9.dp,
                    maxDotRadiusDp = 2.6.dp,
                    minDotRadiusDp = 0.5.dp,
                    animateBreathing = false
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isRecurring) {
                                Icon(
                                    imageVector = Icons.Outlined.Repeat,
                                    contentDescription = "Recorrente",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }

                        Text(
                            text = ev.ticketStatus.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ticketAccent
                        )
                    }

                    Text(
                        text = ev.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (placeText.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = placeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val footerParts = buildList {
                        item.category?.let { add(it.name) }
                        if (item.estimatedTotalCostCents > 0L) {
                            add("Custo: ${DateTimeUtils.formatBrl(item.estimatedTotalCostCents)}")
                        }
                        if (item.linkedTasks.isNotEmpty()) {
                            val done = item.linkedTasks.count { it.task.status.isTerminal }
                            add("$done/${item.linkedTasks.size} tarefas")
                        }
                        if (item.checklistTotalCount > 0) {
                            add("${item.checklistDoneCount}/${item.checklistTotalCount} itens")
                        }
                    }
                    if (footerParts.isNotEmpty()) {
                        Text(
                            text = footerParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}
