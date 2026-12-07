package com.nexus.app.ui.screens.events

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexus.app.ui.components.EventAmbientGlowContainer
import com.nexus.app.ui.components.NexusFormSheet
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSegmentedControl
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusPrimaryButton
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.nexusTactileClickable
import com.nexus.app.ui.theme.CoverFraming
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EventCoverPickerSheet(
    eventId: String,
    initialQuery: String,
    currentCoverUri: String?,
    currentMonochrome: Boolean,
    onDismiss: () -> Unit,
    onApplyCover: (coverUri: String?, monochrome: Boolean) -> Unit,
    onToggleStyle: (monochrome: Boolean) -> Unit = { mono ->
        if (!currentCoverUri.isNullOrBlank()) {
            onApplyCover(currentCoverUri, mono)
        }
    }
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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

    NexusFormSheet(
        title = "Capa do Evento",
        onDismiss = onDismiss
    ) {
        NexusPrimaryButton(
            text = "Escolher foto da Galeria",
            leadingIcon = Icons.Outlined.PhotoLibrary,
            onClick = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )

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
                        onToggleStyle(mono)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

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
                        modifier = Modifier.heightIn(min = 48.dp)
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexusTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Buscar imagem grátis (Wikimedia)",
                singleLine = true,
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
                val pillIconTint = if (palette.isDark) palette.background else Color.White
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = pillIconTint
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Buscar",
                        tint = pillIconTint,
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Remover capa (usar card tipográfico)", color = palette.danger)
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
