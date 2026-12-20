package com.nexus.app.ui.screens.events

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.ui.components.AmbientLightSource
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusAmbientBackgroundLayer
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.theme.CoverFraming
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventFullDetailScreen(
    item: EventWithDetails,
    checklistItems: List<ScheduleChecklistItemEntity>,
    onBack: () -> Unit,
    onToggleChecklistItem: (ScheduleChecklistItemEntity) -> Unit,
    onUpdateCover: (eventId: String, coverUri: String?, monochrome: Boolean) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String, RecurringEditScope) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val ev = item.event
    val framing = visualPrefs.coverFramings[ev.id] ?: CoverFraming()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCoverPicker by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val hasCover = !ev.coverUri.isNullOrBlank()
    val monochromeFilter = remember(ev.coverTintMonochrome) {
        if (ev.coverTintMonochrome) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else {
            null
        }
    }
    val coverModel: Any? = remember(ev.coverUri) {
        val raw = ev.coverUri.orEmpty()
        when {
            raw.isBlank() -> null
            raw.startsWith("/") -> File(raw)
            else -> raw
        }
    }

    val dateStr = DateTimeUtils.formatDate(ev.startAt)
    val timeStr = if (ev.isAllDay) {
        "Dia inteiro"
    } else {
        "${DateTimeUtils.formatTime(ev.startAt)}–${DateTimeUtils.formatTime(ev.endAt)}"
    }
    val locationLine = listOf(ev.locationName, ev.address, ev.city, ev.state)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val heroPillTint = if (hasCover || palette.isDark) Color.White else palette.textPrimary
    val ambientSources = remember(
        ev.id,
        ev.coverUri,
        ev.name,
        locationLine,
        ev.coverTintMonochrome,
        framing.glowBoost
    ) {
        val uri = ev.coverUri?.trim().orEmpty()
        if (uri.isEmpty()) {
            emptyList()
        } else {
            listOf(
                AmbientLightSource(
                    id = ev.id,
                    coverUri = uri,
                    fallbackTitle = "${ev.name} $locationLine",
                    isMonochrome = ev.coverTintMonochrome,
                    intensityBoost = framing.glowBoost
                )
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background,
        contentColor = palette.textPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NexusAmbientBackgroundLayer(
                sources = ambientSources,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 112.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasCover) 300.dp else 230.dp)
                        .clip(RoundedCornerShape(0.dp))
                ) {
                    if (hasCover && coverModel != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(coverModel)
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
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0.0f to Color.Black,
                                            0.56f to Color.Black,
                                            0.84f to Color.Black.copy(alpha = 0.36f),
                                            1.0f to Color.Transparent
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.32f),
                                        0.38f to Color.Transparent,
                                        0.62f to Color.Transparent,
                                        0.86f to palette.background.copy(alpha = if (palette.isDark) 0.42f else 0.34f),
                                        1.0f to Color.Transparent
                                    )
                                )
                        )
                    } else {
                        NexusHalftoneSphere(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 40.dp, y = (-10).dp)
                                .size(220.dp),
                            spacingDp = 10.5.dp,
                            maxDotRadiusDp = 3.8.dp,
                            minDotRadiusDp = 0.6.dp,
                            animateBreathing = true
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 840.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                                onClick = onBack
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = heroPillTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Eventos",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = heroPillTint
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NexusGlassPill(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    onClick = { showCoverPicker = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Image,
                                        contentDescription = "Capa",
                                        tint = heroPillTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (hasCover) "Capa" else "+ Capa",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = heroPillTint
                                    )
                                }
                                NexusGlassPill(
                                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                                    onClick = { onEdit(ev.id) }
                                ) {
                                    Text(
                                        text = "Editar",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = heroPillTint
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val kickerParts = buildList {
                                item.category?.let { add(it.name.uppercase()) }
                                add(ev.eventStatus.label.uppercase())
                            }
                            Text(
                                text = kickerParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Text(
                                text = ev.name,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            if (locationLine.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = locationLine,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EventGlassMetricTile(
                            label = "DATA",
                            value = dateStr,
                            modifier = Modifier.weight(1f)
                        )
                        EventGlassMetricTile(
                            label = "HORÁRIO",
                            value = timeStr,
                            modifier = Modifier.weight(1f)
                        )
                        EventGlassMetricTile(
                            label = if (item.estimatedTotalCostCents > 0L) "CUSTO" else "INGRESSO",
                            value = if (item.estimatedTotalCostCents > 0L) {
                                DateTimeUtils.formatBrl(item.estimatedTotalCostCents)
                            } else {
                                ev.ticketStatus.label
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (ev.description.isNotBlank()) {
                        Text(
                            text = ev.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    if (ev.officialLink.isNotBlank() || ev.ticketLink.isNotBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (ev.officialLink.isNotBlank()) {
                                NexusGlassPill(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.officialLink)))
                                        }
                                    }
                                ) {
                                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.textPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Site oficial", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                }
                            }
                            if (ev.ticketLink.isNotBlank()) {
                                NexusGlassPill(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.ticketLink)))
                                        }
                                    }
                                ) {
                                    Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.textPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ingresso", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                }
                            }
                        }
                    }

                    EventBudgetSummaryCard(item = item)

                    if (locationLine.isNotBlank()) {
                        EventLocationMiniMapCard(
                            eventName = ev.name,
                            locationName = ev.locationName,
                            address = ev.address,
                            city = ev.city,
                            state = ev.state,
                            coverUri = ev.coverUri,
                            isMonochromeCover = ev.coverTintMonochrome,
                            eventGlowBoost = framing.glowBoost
                        )
                    }

                    if (checklistItems.isNotEmpty()) {
                        val doneCount = checklistItems.count { it.isCompleted }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Checklist de Preparativos ($doneCount/${checklistItems.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            checklistItems.sortedBy { it.sortOrder }.forEach { checkItem ->
                                NexusGlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    elevated = false,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    onClick = { onToggleChecklistItem(checkItem) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (checkItem.isCompleted) {
                                                Icons.Outlined.CheckCircle
                                            } else {
                                                Icons.Outlined.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (checkItem.isCompleted) palette.highlight else palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = checkItem.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (checkItem.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (checkItem.isCompleted) palette.textSecondary else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (ev.notes.isNotBlank()) {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text("Notas", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(ev.notes, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }
                    }
                }
            }

            EventDetailBottomDock(
                hasCover = hasCover,
                onChangeCover = { showCoverPicker = true },
                onEdit = { onEdit(ev.id) },
                onRequestDelete = { showDeleteConfirm = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showCoverPicker) {
        EventCoverPickerSheet(
            eventId = ev.id,
            initialQuery = ev.name,
            currentCoverUri = ev.coverUri,
            currentMonochrome = ev.coverTintMonochrome,
            onDismiss = { showCoverPicker = false },
            onApplyCover = { newUri, mono ->
                onUpdateCover(ev.id, newUri, mono)
                showCoverPicker = false
            },
            onToggleStyle = { mono ->
                if (!ev.coverUri.isNullOrBlank()) {
                    onUpdateCover(ev.id, ev.coverUri, mono)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Excluir evento?",
            message = "Deseja excluir '${ev.name}'?",
            confirmLabel = "Excluir",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(ev.id, RecurringEditScope.THIS_OCCURRENCE_ONLY)
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
