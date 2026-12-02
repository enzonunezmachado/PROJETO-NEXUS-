package com.nexus.app.ui.screens.events

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.ui.components.ConfirmDangerDialog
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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background,
        contentColor = palette.textPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                                }
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.28f),
                                        0.55f to palette.background.copy(alpha = 0.72f),
                                        1.0f to palette.background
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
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

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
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

                Column(
                    modifier = Modifier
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
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
                        onClick = { showCoverPicker = true },
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.highlight,
                            contentColor = primaryButtonContentColor
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasCover) "Trocar Capa" else "Adicionar Capa", fontWeight = FontWeight.SemiBold)
                    }

                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        onClick = { onEdit(ev.id) }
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
                        onClick = { showDeleteConfirm = true },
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

@Composable
private fun EventGlassMetricTile(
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
