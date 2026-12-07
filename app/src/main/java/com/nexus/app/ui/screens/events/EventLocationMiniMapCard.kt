package com.nexus.app.ui.screens.events

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.nexus.app.ui.components.AmbientGlowPalette
import com.nexus.app.ui.components.EventAmbientGlowExtractor
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import com.nexus.app.ui.theme.isReducedMotionEnabled
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
internal fun EventLocationMiniMapCard(
    eventName: String,
    locationName: String,
    address: String,
    city: String,
    state: String,
    coverUri: String?,
    isMonochromeCover: Boolean,
    eventGlowBoost: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val fullAddressQuery = remember(locationName, address, city, state) {
        EventMiniMapSupport.buildAddressQuery(locationName, address, city, state)
    }
    if (fullAddressQuery.isBlank()) return

    var resolvedLatLng by remember(fullAddressQuery) { mutableStateOf<Pair<Double, Double>?>(null) }
    var userLatLng by remember { mutableStateOf(readLastKnownUserLocation(context)) }
    var pendingFrameBoth by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tileSizePx = with(density) { 240.dp.toPx() }
    var viewportSizePx by remember { mutableStateOf(IntSize.Zero) }
    val zoomAnim = remember(fullAddressQuery) { Animatable(15f) }
    var camStartLatLng by remember(fullAddressQuery) { mutableStateOf<Pair<Double, Double>?>(null) }
    var camTargetLatLng by remember(fullAddressQuery) { mutableStateOf<Pair<Double, Double>?>(null) }
    val camMoveProgress = remember(fullAddressQuery) { Animatable(1f) }
    var isFramingBoth by remember(fullAddressQuery) { mutableStateOf(false) }
    var tilesReady by remember(fullAddressQuery, palette.isDark) { mutableStateOf(false) }
    var panOffsetPx by remember(fullAddressQuery) { mutableStateOf(Offset.Zero) }

    fun animateCameraTo(targetLatLng: Pair<Double, Double>, targetZoom: Float, durationMs: Int) {
        val currentBase = resolvedLatLng ?: return
        val start = run {
            val s = camStartLatLng ?: currentBase
            val t = camTargetLatLng ?: currentBase
            val p = camMoveProgress.value.toDouble()
            (s.first + (t.first - s.first) * p) to (s.second + (t.second - s.second) * p)
        }
        camStartLatLng = start
        camTargetLatLng = targetLatLng
        panOffsetPx = Offset.Zero
        val safeDuration = if (reducedMotion) 0 else durationMs
        coroutineScope.launch {
            launch {
                camMoveProgress.snapTo(0f)
                camMoveProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = safeDuration, easing = FastOutSlowInEasing)
                )
            }
            launch {
                zoomAnim.animateTo(
                    targetValue = targetZoom.coerceIn(2f, 18f),
                    animationSpec = tween(durationMillis = safeDuration, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    fun triggerFrameBoth(userCoords: Pair<Double, Double>) {
        val destCoords = resolvedLatLng ?: return
        val target = EventMiniMapSupport.computeFramingCamera(
            destLat = destCoords.first,
            destLon = destCoords.second,
            userLat = userCoords.first,
            userLon = userCoords.second,
            viewportWidthPx = viewportSizePx.width.toFloat().coerceAtLeast(tileSizePx),
            viewportHeightPx = viewportSizePx.height.toFloat().coerceAtLeast(tileSizePx * 0.7f),
            tileSizePx = tileSizePx
        )
        isFramingBoth = true
        animateCameraTo(
            targetLatLng = target.latitude to target.longitude,
            targetZoom = target.zoom,
            durationMs = 1050
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val freshUser = readLastKnownUserLocation(context)
        userLatLng = freshUser
        if (pendingFrameBoth) {
            pendingFrameBoth = false
            if (freshUser != null) {
                triggerFrameBoth(freshUser)
            }
        }
    }

    LaunchedEffect(fullAddressQuery, address, city, state) {
        val candidates = listOf(
            fullAddressQuery,
            EventMiniMapSupport.buildAddressQuery("", address, city, state),
            EventMiniMapSupport.buildAddressQuery("", "", city, state)
        ).filter { it.isNotBlank() }.distinct()
        var found: Pair<Double, Double>? = null
        for (candidate in candidates) {
            found = geocodeAddressCoordinates(context, candidate)
            if (found != null) break
        }
        resolvedLatLng = found
    }

    var glowPalette by remember(coverUri, eventName, fullAddressQuery) {
        mutableStateOf(
            if (!coverUri.isNullOrBlank()) {
                EventAmbientGlowExtractor.fallbackPaletteForEvent("$eventName $fullAddressQuery")
            } else {
                AmbientGlowPalette(
                    primary = palette.info,
                    secondary = palette.accentNeon,
                    tertiary = palette.chartSecondary
                )
            }
        )
    }

    LaunchedEffect(coverUri, eventName, fullAddressQuery) {
        if (!coverUri.isNullOrBlank()) {
            glowPalette = EventAmbientGlowExtractor.resolvePalette(
                context = context,
                coverUri = coverUri,
                fallbackTitle = "$eventName $fullAddressQuery"
            )
        }
    }

    val effectiveGlowPalette = remember(
        glowPalette,
        isMonochromeCover,
        visualPrefs.ambientGlowMonochromeForMonoCovers
    ) {
        if (isMonochromeCover && visualPrefs.ambientGlowMonochromeForMonoCovers) {
            AmbientGlowPalette(
                primary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.primary),
                secondary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.secondary),
                tertiary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.tertiary),
                ambientPresence = glowPalette.ambientPresence
            )
        } else {
            glowPalette
        }
    }

    val breathProgress by if (visualPrefs.ambientGlowEnabled && palette.isDark && !reducedMotion && eventGlowBoost > 0.02f) {
        val transition = rememberInfiniteTransition(label = "MiniMapGlowBreath")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "MiniMapGlowPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }

    val cardShape = RoundedCornerShape(22.dp)
    val cardBg = if (palette.isDark) Color(0xFF0B0D11).copy(alpha = 0.88f) else palette.surface.copy(alpha = 0.94f)
    val borderBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.07f),
                    Color.White.copy(alpha = 0.04f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    palette.border.copy(alpha = 0.65f)
                )
            )
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        if (visualPrefs.ambientGlowEnabled && palette.isDark && eventGlowBoost > 0.02f) {
            val subtleInfluence = (
                visualPrefs.ambientGlowScale *
                    eventGlowBoost *
                    effectiveGlowPalette.ambientPresence *
                    0.46f
                ).coerceIn(0.08f, 1.35f)
            MiniMapSubtleGlowCanvas(
                glowPalette = effectiveGlowPalette,
                subtleInfluence = subtleInfluence,
                breathProgress = breathProgress,
                modifier = Modifier.matchParentSize()
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg, cardShape)
                .border(BorderStroke(1.dp, borderBrush), cardShape)
        ) {
            val isTabletWidth = maxWidth >= 520.dp
            val mapHeight = if (isTabletWidth) 216.dp else 176.dp
            val titleText = locationName.trim().ifBlank { address.trim() }.ifBlank { fullAddressQuery }
            val subtitleText = listOf(address, city, state)
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(titleText, ignoreCase = true) }
                .joinToString(" · ")
            val pinColor = palette.danger
            val userPinColor = palette.info

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(mapHeight)
                        .onSizeChanged { viewportSizePx = it }
                ) {
                    VectorMiniMapBackdrop(
                        isDark = palette.isDark,
                        pinColor = pinColor,
                        showCenterPin = !tilesReady,
                        modifier = Modifier.fillMaxSize()
                    )

                    val coords = resolvedLatLng
                    if (coords != null) {
                        val startLatLng = camStartLatLng ?: coords
                        val targetLatLng = camTargetLatLng ?: coords
                        val moveFraction = camMoveProgress.value.toDouble()
                        val cameraLat = startLatLng.first + (targetLatLng.first - startLatLng.first) * moveFraction
                        val cameraLon = startLatLng.second + (targetLatLng.second - startLatLng.second) * moveFraction
                        CartoTileMiniMap(
                            cameraLatitude = cameraLat,
                            cameraLongitude = cameraLon,
                            destLatitude = coords.first,
                            destLongitude = coords.second,
                            userLatitude = userLatLng?.first,
                            userLongitude = userLatLng?.second,
                            zoomFloat = zoomAnim.value,
                            panOffsetPx = panOffsetPx,
                            isDark = palette.isDark,
                            pinColor = pinColor,
                            userPinColor = userPinColor,
                            onPanDelta = { delta ->
                                isFramingBoth = false
                                panOffsetPx = Offset(
                                    x = (panOffsetPx.x + delta.x).coerceIn(-640f, 640f),
                                    y = (panOffsetPx.y + delta.y).coerceIn(-640f, 640f)
                                )
                            },
                            onTilesReady = { tilesReady = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    1.0f to cardBg.copy(alpha = 0.85f)
                                )
                            )
                    )

                    MiniMapTopHud(
                        hasInteractiveMap = coords != null,
                        isFramingBoth = isFramingBoth,
                        onZoomIn = {
                            isFramingBoth = false
                            val nextZoom = (zoomAnim.targetValue + 1f).coerceIn(2f, 18f)
                            if (nextZoom != zoomAnim.targetValue) {
                                panOffsetPx *= 2f
                                coroutineScope.launch {
                                    zoomAnim.animateTo(
                                        targetValue = nextZoom,
                                        animationSpec = tween(
                                            durationMillis = if (reducedMotion) 0 else 280,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                }
                            }
                        },
                        onZoomOut = {
                            isFramingBoth = false
                            val nextZoom = (zoomAnim.targetValue - 1f).coerceIn(2f, 18f)
                            if (nextZoom != zoomAnim.targetValue) {
                                panOffsetPx *= 0.5f
                                coroutineScope.launch {
                                    zoomAnim.animateTo(
                                        targetValue = nextZoom,
                                        animationSpec = tween(
                                            durationMillis = if (reducedMotion) 0 else 280,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                }
                            }
                        },
                        onFrameBoth = {
                            val freshUser = readLastKnownUserLocation(context)
                            if (freshUser != null) {
                                userLatLng = freshUser
                                triggerFrameBoth(freshUser)
                            } else {
                                pendingFrameBoth = true
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        },
                        onRecenter = {
                            isFramingBoth = false
                            coords?.let { dest ->
                                animateCameraTo(dest, 15f, durationMs = 650)
                            }
                            if (userLatLng == null) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            } else {
                                userLatLng = readLastKnownUserLocation(context)
                            }
                        }
                    )
                }

                MiniMapFooter(
                    isTabletWidth = isTabletWidth,
                    titleText = titleText,
                    subtitleText = subtitleText,
                    pinColor = pinColor,
                    onOpenMaps = { openInExternalMap(context, fullAddressQuery, resolvedLatLng) },
                    onOpenRoute = { openRouteInOpenStreetMap(context, fullAddressQuery, resolvedLatLng) }
                )
            }
        }
    }
}

@Composable
private fun CartoTileMiniMap(
    cameraLatitude: Double,
    cameraLongitude: Double,
    destLatitude: Double,
    destLongitude: Double,
    userLatitude: Double?,
    userLongitude: Double?,
    zoomFloat: Float,
    panOffsetPx: Offset,
    isDark: Boolean,
    pinColor: Color,
    userPinColor: Color,
    onPanDelta: (Offset) -> Unit,
    onTilesReady: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val baseZoom = zoomFloat.roundToInt().coerceIn(2, 18)
    val scale = 2.0.pow((zoomFloat - baseZoom).toDouble()).toFloat()
    val tileSizeDp = 240.dp * scale
    val tileSizePx = with(density) { tileSizeDp.toPx() }
    val (cfx, cfy) = remember(cameraLatitude, cameraLongitude, baseZoom) {
        EventMiniMapSupport.latLonToTileFraction(cameraLatitude, cameraLongitude, baseZoom)
    }
    val (dfx, dfy) = remember(destLatitude, destLongitude, baseZoom) {
        EventMiniMapSupport.latLonToTileFraction(destLatitude, destLongitude, baseZoom)
    }
    val centerTileX = floor(cfx).toInt()
    val centerTileY = floor(cfy).toInt()
    val fracX = (cfx - centerTileX).toFloat()
    val fracY = (cfy - centerTileY).toFloat()
    val tileColorFilter = remember(isDark) {
        if (isDark) {
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.30f, -0.59f, -0.11f, 0f, 245f,
                        -0.30f, -0.59f, -0.11f, 0f, 245f,
                        -0.30f, -0.59f, -0.11f, 0f, 245f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        } else {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onPanDelta(dragAmount)
                }
            },
        contentAlignment = Alignment.TopStart
    ) {
        val boxCenterX = constraints.maxWidth / 2f
        val boxCenterY = constraints.maxHeight / 2f
        val originX = boxCenterX - fracX * tileSizePx + panOffsetPx.x
        val originY = boxCenterY - fracY * tileSizePx + panOffsetPx.y

        for (dy in -1..1) {
            for (dx in -2..2) {
                val tx = centerTileX + dx
                val ty = centerTileY + dy
                val tileUrl = EventMiniMapSupport.buildOsmTileUrl(baseZoom, tx, ty)
                if (tileUrl.isNotBlank()) {
                    val ringDelayMs = when {
                        dx == 0 && dy == 0 -> 0L
                        dy == 0 -> 55L
                        else -> 120L + (dx + 1) * 25L
                    }
                    var loadReady by remember(tileUrl) { mutableStateOf(ringDelayMs == 0L) }
                    var retryCount by remember(tileUrl) { mutableIntStateOf(0) }
                    LaunchedEffect(tileUrl) {
                        if (!loadReady && ringDelayMs > 0L) {
                            delay(ringDelayMs)
                            loadReady = true
                        }
                    }
                    if (loadReady) {
                        val requestData = if (retryCount == 0) tileUrl else "$tileUrl?retry=$retryCount"
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(requestData)
                                .crossfade(true)
                                .addHeader("User-Agent", "NEXUS-Android/5.3 (https://github.com/enzonunezmachado/PROJETO-NEXUS-)")
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            colorFilter = tileColorFilter,
                            onSuccess = { onTilesReady() },
                            onError = {
                                if (retryCount < 2) {
                                    retryCount += 1
                                }
                            },
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (originX + dx * tileSizePx).roundToInt(),
                                        y = (originY + dy * tileSizePx).roundToInt()
                                    )
                                }
                                .requiredSize(tileSizeDp)
                        )
                    }
                }
            }
        }

        // Pin azul NEXUS onde o usuário está (se permissão de localização concedida)
        if (userLatitude != null && userLongitude != null) {
            val (ufx, ufy) = remember(userLatitude, userLongitude, baseZoom) {
                EventMiniMapSupport.latLonToTileFraction(userLatitude, userLongitude, baseZoom)
            }
            val userOffsetX = boxCenterX + ((ufx - cfx).toFloat() * tileSizePx) + panOffsetPx.x
            val userOffsetY = boxCenterY + ((ufy - cfy).toFloat() * tileSizePx) + panOffsetPx.y
            val userPinRadiusPx = with(density) { 12.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (userOffsetX - userPinRadiusPx).roundToInt(),
                            y = (userOffsetY - userPinRadiusPx).roundToInt()
                        )
                    }
                    .size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(userPinColor.copy(alpha = 0.28f))
                )
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(userPinColor)
                        .border(2.dp, Color.White, CircleShape)
                )
            }
        }

        // Pin vermelho na coordenada de destino do evento
        val destOffsetX = boxCenterX + ((dfx - cfx).toFloat() * tileSizePx) + panOffsetPx.x
        val destOffsetY = boxCenterY + ((dfy - cfy).toFloat() * tileSizePx) + panOffsetPx.y
        val pinRadiusPx = with(density) { 14.dp.toPx() }
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (destOffsetX - pinRadiusPx).roundToInt(),
                        y = (destOffsetY - pinRadiusPx).roundToInt()
                    )
                }
                .size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(pinColor.copy(alpha = 0.30f))
            )
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(pinColor)
                    .border(2.dp, if (isDark) Color(0xFF0A0C0F) else Color.White, CircleShape)
            )
        }
    }
}

@Composable
private fun MiniMapSubtleGlowCanvas(
    glowPalette: AmbientGlowPalette,
    subtleInfluence: Float,
    breathProgress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val maxDim = max(w, h)
        val breathAlpha = 0.88f + breathProgress * 0.14f
        val alpha1 = (0.16f * subtleInfluence * breathAlpha).coerceIn(0.03f, 0.26f)
        val alpha2 = (0.13f * subtleInfluence * breathAlpha).coerceIn(0.02f, 0.22f)
        val drift = (breathProgress - 0.5f) * w * 0.04f

        val c1 = Offset(w * 0.28f + drift, h * 0.42f)
        val r1 = maxDim * 0.86f
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to glowPalette.primary.copy(alpha = alpha1),
                0.45f to glowPalette.primary.copy(alpha = alpha1 * 0.42f),
                1.0f to Color.Transparent,
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        val c2 = Offset(w * 0.76f - drift, h * 0.62f)
        val r2 = maxDim * 0.82f
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to glowPalette.secondary.copy(alpha = alpha2),
                0.45f to glowPalette.secondary.copy(alpha = alpha2 * 0.38f),
                1.0f to Color.Transparent,
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )
    }
}

@Composable
private fun MiniMapTopHud(
    hasInteractiveMap: Boolean,
    isFramingBoth: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onFrameBoth: () -> Unit,
    onRecenter: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val badgeTint = if (palette.isDark) Color.White else palette.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexusGlassPill(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
            Icon(
                imageVector = Icons.Outlined.Map,
                contentDescription = null,
                tint = badgeTint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "OpenStreetMap",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = badgeTint
            )
        }

        if (hasInteractiveMap) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    onClick = onZoomOut
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Diminuir zoom",
                        tint = badgeTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    onClick = onZoomIn
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Aumentar zoom",
                        tint = badgeTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    onClick = onFrameBoth
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ZoomOutMap,
                        contentDescription = "Enquadrar minha localização e destino",
                        tint = if (isFramingBoth) palette.info else badgeTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    onClick = onRecenter
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = "Centralizar destino",
                        tint = badgeTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
