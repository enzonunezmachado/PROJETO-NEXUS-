package com.nexus.app.ui.screens.events

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.ui.components.AmbientGlowPalette
import com.nexus.app.ui.components.EventAmbientGlowExtractor
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import com.nexus.app.ui.theme.isReducedMotionEnabled
import kotlin.math.max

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
    var leafletReady by remember(fullAddressQuery, palette.isDark) { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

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
            val pinColor = if (palette.isDark) effectiveGlowPalette.primary else palette.accentNeon

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(mapHeight)
                ) {
                    VectorMiniMapBackdrop(
                        isDark = palette.isDark,
                        pinColor = pinColor,
                        showCenterPin = !leafletReady,
                        modifier = Modifier.fillMaxSize()
                    )

                    val coords = resolvedLatLng
                    if (coords != null) {
                        val mapHtml = remember(coords, titleText, subtitleText, palette.isDark) {
                            EventMiniMapSupport.buildLeafletMapHtml(
                                latitude = coords.first,
                                longitude = coords.second,
                                markerTitle = titleText,
                                markerSubtitle = subtitleText,
                                isDark = palette.isDark
                            )
                        }
                        val renderKey = remember(coords, palette.isDark, titleText) {
                            "${coords.first},${coords.second},${palette.isDark},$titleText"
                        }

                        LeafletOsmWebView(
                            mapHtml = mapHtml,
                            renderKey = renderKey,
                            onWebViewReady = { webViewRef = it },
                            onTilesReady = { leafletReady = true },
                            onMapError = { leafletReady = false },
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
                        onZoomIn = {
                            webViewRef?.evaluateJavascript(
                                "window.__nexusZoomIn && window.__nexusZoomIn();",
                                null
                            )
                        },
                        onZoomOut = {
                            webViewRef?.evaluateJavascript(
                                "window.__nexusZoomOut && window.__nexusZoomOut();",
                                null
                            )
                        },
                        onRecenter = {
                            webViewRef?.evaluateJavascript(
                                "window.__nexusRecenter && window.__nexusRecenter();",
                                null
                            )
                        },
                        onOpenExternal = { openInExternalMap(context, fullAddressQuery, coords) }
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

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun LeafletOsmWebView(
    mapHtml: String,
    renderKey: String,
    onWebViewReady: (WebView?) -> Unit,
    onTilesReady: () -> Unit,
    onMapError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeWebView?.let { wv ->
                wv.stopLoading()
                wv.removeJavascriptInterface("NexusMapBridge")
                wv.destroy()
            }
            activeWebView = null
            onWebViewReady(null)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                overScrollMode = View.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.allowFileAccess = false
                settings.allowContentAccess = false

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onTilesReady() {
                            mainHandler.post { onTilesReady() }
                        }

                        @JavascriptInterface
                        fun onMapError() {
                            mainHandler.post { onMapError() }
                        }
                    },
                    "NexusMapBridge"
                )

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url ?: return false
                        if (url.scheme == "https" && url.host?.endsWith("openstreetmap.org") == true) {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, url))
                            }
                            return true
                        }
                        return false
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            mainHandler.post { onMapError() }
                        }
                    }
                }

                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }

                tag = renderKey
                loadDataWithBaseURL("https://localhost/", mapHtml, "text/html", "UTF-8", null)
                activeWebView = this
                onWebViewReady(this)
            }
        },
        update = { webView ->
            if (webView.tag != renderKey) {
                webView.tag = renderKey
                webView.loadDataWithBaseURL("https://localhost/", mapHtml, "text/html", "UTF-8", null)
            }
        }
    )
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
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRecenter: () -> Unit,
    onOpenExternal: () -> Unit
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasInteractiveMap) {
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
                    onClick = onRecenter
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = "Centralizar marcador",
                        tint = badgeTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                onClick = onOpenExternal
            ) {
                Text(
                    text = "Abrir",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (palette.isDark) Color.White.copy(alpha = 0.90f) else palette.textPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = "Abrir mapa externo",
                    tint = if (palette.isDark) Color.White.copy(alpha = 0.90f) else palette.textPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}
