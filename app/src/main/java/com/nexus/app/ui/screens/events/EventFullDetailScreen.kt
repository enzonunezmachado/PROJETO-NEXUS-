package com.nexus.app.ui.screens.events

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.nexus.app.ui.components.EventAmbientGlowContainer
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.components.nexusTactileClickable
import com.nexus.app.ui.theme.CoverFraming
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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
                // Hero edge-to-edge (Foto P&B ou Colorida com enquadramento, ou Halftone Orbit)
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

                    // Barra superior flutuante em vidro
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
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Eventos",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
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
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (hasCover) "Capa" else "+ Capa",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                                onClick = { onEdit(ev.id) }
                            ) {
                                Text(
                                    text = "Editar",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Título & Categoria fundidos no gradiente inferior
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

                // Corpo de conteúdo com espaçamento arejado
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Grade de 3 métricas Glass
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

                    // Checklist interativo do evento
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

            // Dock inferior flutuante em vidro adaptativo (Dark/Light) para ações do evento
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventCoverPickerSheet(
    eventId: String,
    initialQuery: String,
    currentCoverUri: String?,
    currentMonochrome: Boolean,
    onDismiss: () -> Unit,
    onApplyCover: (coverUri: String?, monochrome: Boolean) -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf(initialQuery) }
    var monochrome by remember { mutableStateOf(currentMonochrome) }
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val savedFraming = visualPrefs.coverFramings[eventId] ?: CoverFraming()
    var focusY by remember(eventId) { mutableFloatStateOf(savedFraming.focusY) }
    var zoomScale by remember(eventId) { mutableFloatStateOf(savedFraming.scale) }
    var glowBoost by remember(eventId) { mutableFloatStateOf(savedFraming.glowBoost) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchResults by remember { mutableStateOf<List<String>>(emptyList()) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                NexusVisualPreferencesStore.setCoverFraming(eventId, focusY, zoomScale, glowBoost)
                val copiedPath = copyImageToPrivateCovers(context, pickedUri, eventId)
                if (copiedPath != null) {
                    onApplyCover(copiedPath, monochrome)
                } else {
                    onApplyCover(pickedUri.toString(), monochrome)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (palette.isDark) Color(0xFF0E0E10) else palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Capa do Evento",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )

            // Galeria do celular (funciona 100% offline)
            Button(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.highlight,
                    contentColor = palette.background
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Escolher foto da Galeria", fontWeight = FontWeight.SemiBold)
            }

            // Estilo visual da capa: Colorida vs Editorial P&B
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Estilo da fotografia",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
                NexusGlassSegmentedControl(
                    options = listOf(false to "Colorida", true to "Editorial P&B"),
                    selected = monochrome to if (monochrome) "Editorial P&B" else "Colorida",
                    labelOf = { it.second },
                    onSelect = { (mono, _) ->
                        monochrome = mono
                        if (!currentCoverUri.isNullOrBlank()) {
                            onApplyCover(currentCoverUri, mono)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Ajuste manual de posição e zoom quando já existe capa
            if (!currentCoverUri.isNullOrBlank()) {
                val previewModel: Any = remember(currentCoverUri) {
                    if (currentCoverUri.startsWith("/")) File(currentCoverUri) else currentCoverUri
                }
                val previewMonoFilter = remember(monochrome) {
                    if (monochrome) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
                }

                NexusGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevated = true,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Enquadramento manual",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        TextButton(
                            onClick = {
                                focusY = 0f
                                zoomScale = 1f
                                glowBoost = 1f
                                NexusVisualPreferencesStore.resetCoverFraming(eventId)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Resetar", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        }
                    }

                    EventAmbientGlowContainer(
                        coverUri = currentCoverUri,
                        fallbackTitle = initialQuery,
                        isMonochromeCover = monochrome,
                        eventGlowBoost = glowBoost,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(previewModel)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Prévia do enquadramento",
                                contentScale = ContentScale.Crop,
                                alignment = BiasAlignment(0f, focusY),
                                colorFilter = previewMonoFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = zoomScale
                                        scaleY = zoomScale
                                    }
                            )
                        }
                    }

                    val sliderColors = SliderDefaults.colors(
                        thumbColor = palette.highlight,
                        activeTrackColor = palette.highlight,
                        inactiveTrackColor = palette.border
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Posição vertical",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Slider(
                        value = focusY,
                        onValueChange = {
                            focusY = it
                            NexusVisualPreferencesStore.setCoverFraming(eventId, focusY, zoomScale, glowBoost)
                        },
                        valueRange = -1f..1f,
                        colors = sliderColors
                    )

                    Text(
                        text = "Zoom (${String.format("%.1fx", zoomScale)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Slider(
                        value = zoomScale,
                        onValueChange = {
                            zoomScale = it
                            NexusVisualPreferencesStore.setCoverFraming(eventId, focusY, zoomScale, glowBoost)
                        },
                        valueRange = 1f..1.6f,
                        colors = sliderColors
                    )

                    Text(
                        text = "Influência luminosa no ambiente (${(glowBoost * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Slider(
                        value = glowBoost,
                        onValueChange = {
                            glowBoost = it
                            NexusVisualPreferencesStore.setCoverFraming(eventId, focusY, zoomScale, glowBoost)
                        },
                        valueRange = 0f..2.2f,
                        colors = sliderColors
                    )
                }
            }

            // Busca gratuita no Wikimedia Commons (sem chave de API)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    label = { Text("Buscar imagem grátis (Wikimedia)") },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier.weight(1f)
                )
                NexusGlassPill(
                    selected = true,
                    contentPadding = PaddingValues(14.dp),
                    onClick = {
                        if (searchQuery.isNotBlank() && !isSearching) {
                            scope.launch {
                                isSearching = true
                                searchError = null
                                val result = searchFreeWikimediaCovers(searchQuery.trim())
                                isSearching = false
                                result.onSuccess { urls ->
                                    searchResults = urls
                                    if (urls.isEmpty()) {
                                        searchError = "Nenhuma imagem encontrada. Tente em inglês (ex: beach, coffee, gym)."
                                    }
                                }.onFailure {
                                    searchError = "Sem conexão ou limite atingido. Use uma foto da Galeria."
                                }
                            }
                        }
                    }
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.background
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Buscar",
                            tint = palette.background,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!searchError.isNullOrBlank()) {
                Text(
                    text = searchError!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            if (searchResults.isNotEmpty()) {
                val monoFilter = remember(monochrome) {
                    if (monochrome) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    searchResults.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { imgUrl ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .nexusTactileClickable { onApplyCover(imgUrl, monochrome) }
                                        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(imgUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = monoFilter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (!currentCoverUri.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onApplyCover(null, monochrome) },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Remover capa (usar card tipográfico)", color = palette.danger)
                }
            }
        }
    }
}

private suspend fun copyImageToPrivateCovers(
    context: Context,
    sourceUri: Uri,
    eventId: String
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, "event_covers").apply { mkdirs() }
        val target = File(dir, "ev_${eventId}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        target.takeIf { it.exists() && it.length() > 0L }?.absolutePath
    }.getOrNull()
}

private suspend fun searchFreeWikimediaCovers(query: String): Result<List<String>> = withContext(Dispatchers.IO) {
    runCatching {
        val encoded = URLEncoder.encode("$query filetype:bitmap", "UTF-8")
        val endpoint =
            "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=8&prop=imageinfo&iiprop=url|mime&iiurlwidth=900&format=json&origin=*&gsrsearch=$encoded"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "NexusPersonalApp/2.0 (Android)")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val root = Json.parseToJsonElement(body).jsonObject
        val pages = root["query"]?.jsonObject?.get("pages")?.jsonObject ?: return@runCatching emptyList()
        pages.values.mapNotNull { pageEl ->
            val info = pageEl.jsonObject["imageinfo"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@mapNotNull null
            val mime = info["mime"]?.jsonPrimitive?.content.orEmpty()
            if (!mime.startsWith("image/") || mime.contains("svg")) return@mapNotNull null
            info["thumburl"]?.jsonPrimitive?.content ?: info["url"]?.jsonPrimitive?.content
        }.take(6)
    }
}
