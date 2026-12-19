package com.nexus.app.ui.screens.events

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.ui.components.AmbientLightSource
import com.nexus.app.ui.components.EventPosterCard
import com.nexus.app.ui.components.NexusAmbientBackgroundLayer
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDialog
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusPageHeader
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.theme.AmbientGlowIntensity
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun EventsScreen(
    events: List<EventWithDetails>,
    virtualRecurringEvents: List<EventWithDetails> = emptyList(),
    onOpenEvent: (String) -> Unit,
    onCreateEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    var filterMode by remember { mutableStateOf("UPCOMING") } // UPCOMING, ALL, PENDING_TICKET
    val todayDate = DateTimeUtils.todayLocalDate()
    val todayStart = DateTimeUtils.localDateToStartOfDayEpoch(todayDate)
    val currentMonth = YearMonth.from(todayDate)

    val eventCostTotals = remember(events, currentMonth, todayDate) {
        val activeEvents = events.filter { it.event.eventStatus != EventLifecycleStatus.CANCELLED }
        val monthEvents = activeEvents.filter {
            YearMonth.from(DateTimeUtils.epochToLocalDate(it.event.startAt)) == currentMonth
        }
        val yearEvents = activeEvents.filter {
            DateTimeUtils.epochToLocalDate(it.event.startAt).year == todayDate.year
        }
        Triple(
            monthEvents.sumOf { it.estimatedTotalCostCents },
            monthEvents.sumOf { it.paidTotalCostCents },
            yearEvents.sumOf { it.estimatedTotalCostCents }
        )
    }

    val filtered = remember(events, virtualRecurringEvents, filterMode, todayStart) {
        val combined = (events + virtualRecurringEvents)
            .distinctBy { it.event.id }
            .sortedBy { it.event.startAt }
        combined.filter { item ->
            val ev = item.event
            val isVirtual = RecurrenceEngine.parseVirtualOccurrenceId(ev.id) != null
            when (filterMode) {
                "UPCOMING" -> ev.endAt >= todayStart && ev.eventStatus != EventLifecycleStatus.CANCELLED
                "PENDING_TICKET" -> !isVirtual &&
                    !ev.ticketStatus.isPaidOrBought &&
                    ev.ticketStatus != TicketStatus.FREE &&
                    ev.ticketStatus != TicketStatus.CANCELLED
                else -> true
            }
        }
    }

    var showGlowDialog by remember { mutableStateOf(false) }
    val glowPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val ambientSources = remember(filtered, glowPrefs.coverFramings) {
        filtered.mapNotNull { item ->
            val uri = item.event.coverUri?.trim().orEmpty()
            if (uri.isEmpty()) {
                null
            } else {
                AmbientLightSource(
                    id = item.event.id,
                    coverUri = uri,
                    fallbackTitle = "${item.event.name} ${item.event.locationName} ${item.event.city}",
                    isMonochrome = item.event.coverTintMonochrome,
                    intensityBoost = glowPrefs.coverFramings[item.event.id]?.glowBoost ?: 1f
                )
            }
        }
    }

    if (showGlowDialog) {
        NexusDialog(
            title = "Iluminação ambiente",
            subtitle = "Difusão luminosa das capas integrada ao fundo escuro",
            onDismiss = { showGlowDialog = false },
            dismissLabel = null,
            confirmLabel = "Concluir",
            onConfirm = { showGlowDialog = false }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ativar brilho", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                NexusSwitch(
                    checked = glowPrefs.ambientGlowEnabled,
                    onCheckedChange = NexusVisualPreferencesStore::setAmbientGlowEnabled
                )
            }
            if (glowPrefs.ambientGlowEnabled) {
                NexusGlassSegmentedControl(
                    options = AmbientGlowIntensity.entries.toList(),
                    selected = glowPrefs.ambientGlowIntensity,
                    labelOf = { it.label },
                    onSelect = NexusVisualPreferencesStore::setAmbientGlowIntensity,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
                Text(
                    text = "Influência no ambiente: ${(glowPrefs.ambientGlowScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Slider(
                    value = glowPrefs.ambientGlowScale,
                    onValueChange = NexusVisualPreferencesStore::setAmbientGlowScale,
                    valueRange = 0.4f..2.2f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.highlight,
                        activeTrackColor = palette.highlight,
                        inactiveTrackColor = palette.border
                    )
                )
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NexusAmbientBackgroundLayer(
            sources = ambientSources,
            modifier = Modifier.fillMaxSize()
        )

        val headerMetrics = rememberNexusLayoutMetrics()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nexusSafeHorizontalInsets(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NexusPageHeader(
                title = "Eventos",
                modifier = Modifier.widthIn(max = headerMetrics.listMaxWidth)
            ) {
                if (palette.isDark) {
                    IconButton(
                        onClick = { showGlowDialog = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LightMode,
                            contentDescription = "Ajustar iluminação ambiente",
                            tint = if (glowPrefs.ambientGlowEnabled) palette.textPrimary else palette.textSecondary
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val fadeHeightPx = 14.dp.toPx()
                        if (size.height > fadeHeightPx) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black),
                                    startY = 0f,
                                    endY = fadeHeightPx
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                val metrics = rememberNexusLayoutMetrics(maxWidth, maxHeight)
                val columnCount = metrics.cardGridColumns

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = metrics.listMaxWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = metrics.horizontalPadding,
                        end = metrics.horizontalPadding,
                        top = 8.dp,
                        bottom = metrics.dockBottomClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "UPCOMING" to "Próximos",
                                "PENDING_TICKET" to "Ingresso pendente",
                                "ALL" to "Todos"
                            ).forEach { (mode, label) ->
                                val isSelected = filterMode == mode
                                NexusGlassPill(
                                    selected = isSelected,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    onClick = { filterMode = mode }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) palette.background else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (eventCostTotals.first > 0L || eventCostTotals.third > 0L) {
                        item {
                            NexusCard(
                                modifier = Modifier.fillMaxWidth(),
                                elevated = false
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Gasto em eventos (${DateTimeUtils.formatMonthYear(todayDate)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = DateTimeUtils.formatBrl(eventCostTotals.first),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = palette.textPrimary
                                        )
                                        if (eventCostTotals.second > 0L) {
                                            Text(
                                                text = "Pago: ${DateTimeUtils.formatBrl(eventCostTotals.second)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = palette.positive
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Acumulado em ${todayDate.year}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = DateTimeUtils.formatBrl(eventCostTotals.third),
                                            style = MaterialTheme.typography.titleMedium.copy(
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

                    if (filtered.isEmpty()) {
                        item {
                            NexusEmptyState(
                                icon = Icons.Outlined.Event,
                                title = "Nenhum evento encontrado",
                                subtitle = "Cadastre congressos, palestras, workshops ou encontros para acompanhar ingressos, custos e agenda.",
                                actionLabel = "Novo evento",
                                onAction = onCreateEvent
                            )
                        }
                    } else if (columnCount == 1) {
                        items(filtered, key = { it.event.id }) { ew ->
                            EventPosterCard(
                                item = ew,
                                onClick = { onOpenEvent(ew.event.id) }
                            )
                        }
                    } else {
                        items(
                            items = filtered.chunked(columnCount),
                            key = { row -> "ev_row_${row.first().event.id}" }
                        ) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                for (col in 0 until columnCount) {
                                    val item = rowItems.getOrNull(col)
                                    if (item != null) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            EventPosterCard(
                                                item = item,
                                                onClick = { onOpenEvent(item.event.id) }
                                            )
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
