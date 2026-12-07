package com.nexus.app.ui.screens.events

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

internal object EventMiniMapSupport {
    const val OSM_TILE_URL = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
    const val CARTO_DARK_TILE_URL =
        "https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png"
    const val CARTO_LIGHT_TILE_URL =
        "https://{s}.basemaps.cartocdn.com/light_all/{z}/{x}/{y}{r}.png"

    fun latLonToTileFraction(
        latitude: Double,
        longitude: Double,
        zoom: Int
    ): Pair<Double, Double> {
        val n = 2.0.pow(zoom.toDouble())
        val fx = (longitude + 180.0) / 360.0 * n
        val clampedLat = latitude.coerceIn(-85.05112878, 85.05112878)
        val latRad = Math.toRadians(clampedLat)
        val fy = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return fx to fy
    }

    fun tileFractionToLatLon(
        fx: Double,
        fy: Double,
        zoom: Int
    ): Pair<Double, Double> {
        val n = 2.0.pow(zoom.toDouble())
        val lon = (fx / n * 360.0 - 180.0).coerceIn(-180.0, 180.0)
        val latRad = atan(sinh(PI * (1.0 - 2.0 * fy / n)))
        val lat = Math.toDegrees(latRad).coerceIn(-85.05112878, 85.05112878)
        return lat to lon
    }

    data class MiniMapCameraTarget(
        val latitude: Double,
        val longitude: Double,
        val zoom: Float
    )

    fun computeFramingCamera(
        destLat: Double,
        destLon: Double,
        userLat: Double,
        userLon: Double,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        tileSizePx: Float
    ): MiniMapCameraTarget {
        val (dfx0, dfy0) = latLonToTileFraction(destLat, destLon, 0)
        val (ufx0, ufy0) = latLonToTileFraction(userLat, userLon, 0)
        val midFx0 = (dfx0 + ufx0) / 2.0
        val midFy0 = (dfy0 + ufy0) / 2.0
        val (midLat, midLon) = tileFractionToLatLon(midFx0, midFy0, 0)

        val deltaX0 = abs(dfx0 - ufx0)
        val deltaY0 = abs(dfy0 - ufy0)
        if (deltaX0 < 1e-7 && deltaY0 < 1e-7) {
            return MiniMapCameraTarget(midLat, midLon, 16f)
        }
        val safeW = max(viewportWidthPx * 0.58f, 1f).toDouble()
        val safeH = max(viewportHeightPx * 0.48f, 1f).toDouble()
        val tilePx = max(tileSizePx, 1f).toDouble()
        val zx = if (deltaX0 > 1e-7) log2(safeW / (deltaX0 * tilePx)) else 16.0
        val zy = if (deltaY0 > 1e-7) log2(safeH / (deltaY0 * tilePx)) else 16.0
        val targetZoom = min(zx, zy).toFloat().coerceIn(2f, 16f)
        return MiniMapCameraTarget(midLat, midLon, targetZoom)
    }

    fun buildCartoTileUrl(
        zoom: Int,
        x: Int,
        y: Int,
        isDark: Boolean
    ): String {
        return buildOsmTileUrl(zoom, x, y)
    }

    fun buildOsmTileUrl(
        zoom: Int,
        x: Int,
        y: Int
    ): String {
        val maxIndex = (1 shl zoom) - 1
        if (y !in 0..maxIndex) return ""
        val wrappedX = ((x % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1)
        return "https://tile.openstreetmap.org/$zoom/$wrappedX/$y.png"
    }

    fun buildOsmTileFallbackUrl(
        zoom: Int,
        x: Int,
        y: Int
    ): String = buildOsmTileUrl(zoom, x, y)
    const val LEAFLET_CSS_URL = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
    const val LEAFLET_JS_URL = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"
    const val LEAFLET_MARKER_ICON_2X_URL =
        "https://unpkg.com/leaflet@1.9.4/dist/images/marker-icon-2x.png"
    const val LEAFLET_MARKER_ICON_URL =
        "https://unpkg.com/leaflet@1.9.4/dist/images/marker-icon.png"
    const val LEAFLET_MARKER_SHADOW_URL =
        "https://unpkg.com/leaflet@1.9.4/dist/images/marker-shadow.png"

    fun buildAddressQuery(
        locationName: String,
        address: String,
        city: String,
        state: String
    ): String {
        val parts = listOf(locationName, address, city, state)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val distinct = mutableListOf<String>()
        parts.forEach { part ->
            if (distinct.none { it.equals(part, ignoreCase = true) }) {
                distinct.add(part)
            }
        }
        return distinct.joinToString(", ")
    }

    fun buildOpenStreetMapViewUrl(
        locationQuery: String,
        coords: Pair<Double, Double>?,
        zoom: Int = 15
    ): String {
        if (coords != null) {
            val lat = String.format(Locale.US, "%.6f", coords.first)
            val lon = String.format(Locale.US, "%.6f", coords.second)
            return "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=$zoom/$lat/$lon"
        }
        return "https://www.openstreetmap.org/search?query=${encodeParam(locationQuery.trim())}"
    }

    fun buildOpenStreetMapRouteUrl(
        locationQuery: String,
        coords: Pair<Double, Double>?
    ): String {
        if (coords != null) {
            val lat = String.format(Locale.US, "%.6f", coords.first)
            val lon = String.format(Locale.US, "%.6f", coords.second)
            return "https://www.openstreetmap.org/directions?route=;$lat,$lon"
        }
        return "https://www.openstreetmap.org/search?query=${encodeParam(locationQuery.trim())}"
    }

    fun buildLeafletMapHtml(
        latitude: Double,
        longitude: Double,
        markerTitle: String,
        markerSubtitle: String,
        isDark: Boolean,
        zoom: Int = 15
    ): String {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lngStr = String.format(Locale.US, "%.6f", longitude)
        val safeTitle = escapeJsString(markerTitle.trim())
        val safeSubtitle = escapeJsString(markerSubtitle.trim())
        val primaryTileUrl = if (isDark) CARTO_DARK_TILE_URL else CARTO_LIGHT_TILE_URL
        val darkCss = if (isDark) {
            """
            .osm-fallback-dark .leaflet-tile-pane {
                filter: invert(100%) hue-rotate(180deg) brightness(92%) contrast(90%) grayscale(20%);
            }
            .leaflet-control-attribution {
                background: rgba(11, 13, 17, 0.72) !important;
                color: rgba(255, 255, 255, 0.68) !important;
                font-size: 9px !important;
                border-top-left-radius: 8px;
            }
            .leaflet-control-attribution a {
                color: rgba(124, 255, 178, 0.88) !important;
            }
            """.trimIndent()
        } else {
            """
            .leaflet-control-attribution {
                background: rgba(255, 255, 255, 0.80) !important;
                font-size: 9px !important;
                border-top-left-radius: 8px;
            }
            """.trimIndent()
        }

        return """
            <!doctype html>
            <html lang="pt-BR">
            <head>
                <meta charset="utf-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                <link rel="stylesheet" href="$LEAFLET_CSS_URL" />
                <style>
                    html, body, #map {
                        margin: 0;
                        padding: 0;
                        width: 100%;
                        height: 100%;
                        overflow: hidden;
                        background: transparent;
                    }
                    .nexus-pin-wrap {
                        position: relative;
                        width: 24px;
                        height: 24px;
                    }
                    .nexus-pin-halo {
                        position: absolute;
                        inset: 0;
                        border-radius: 999px;
                        background: rgba(124, 255, 178, 0.28);
                    }
                    .nexus-pin-core {
                        position: absolute;
                        left: 6px;
                        top: 6px;
                        width: 12px;
                        height: 12px;
                        border-radius: 999px;
                        background: #7CFFB2;
                        border: 2px solid #090B0E;
                        box-shadow: 0 2px 8px rgba(0,0,0,0.45);
                    }
                    $darkCss
                </style>
            </head>
            <body>
                <div id="map"></div>
                <script src="$LEAFLET_JS_URL"></script>
                <script>
                    (function () {
                        if (typeof L === 'undefined') {
                            if (window.NexusMapBridge) window.NexusMapBridge.onMapError();
                            return;
                        }
                        try {
                            delete L.Icon.Default.prototype._getIconUrl;
                            L.Icon.Default.mergeOptions({
                                iconRetinaUrl: '$LEAFLET_MARKER_ICON_2X_URL',
                                iconUrl: '$LEAFLET_MARKER_ICON_URL',
                                shadowUrl: '$LEAFLET_MARKER_SHADOW_URL'
                            });

                            var center = [$latStr, $lngStr];
                            var defaultZoom = $zoom;
                            var map = L.map('map', {
                                center: center,
                                zoom: defaultZoom,
                                minZoom: 3,
                                maxZoom: 19,
                                zoomControl: false,
                                attributionControl: true,
                                scrollWheelZoom: false
                            });

                            var switchedToFallback = false;
                            var tiles = L.tileLayer('$primaryTileUrl', {
                                subdomains: 'abcd',
                                maxZoom: 19,
                                attribution: '&copy; OpenStreetMap &copy; CARTO'
                            }).addTo(map);

                            tiles.on('tileerror', function () {
                                if (!switchedToFallback) {
                                    switchedToFallback = true;
                                    document.getElementById('map').classList.add('osm-fallback-dark');
                                    tiles.setUrl('$OSM_TILE_URL');
                                }
                            });

                            tiles.on('load', function () {
                                if (window.NexusMapBridge) window.NexusMapBridge.onTilesReady();
                            });

                            var nexusPinIcon = L.divIcon({
                                className: '',
                                html: '<div class="nexus-pin-wrap"><div class="nexus-pin-halo"></div><div class="nexus-pin-core"></div></div>',
                                iconSize: [24, 24],
                                iconAnchor: [12, 12],
                                popupAnchor: [0, -12]
                            });
                            var marker = L.marker(center, { icon: nexusPinIcon }).addTo(map);
                            var titleText = '$safeTitle';
                            var subtitleText = '$safeSubtitle';
                            if (titleText || subtitleText) {
                                var popupBox = document.createElement('div');
                                popupBox.style.fontFamily = 'sans-serif';
                                popupBox.style.fontSize = '12px';
                                if (titleText) {
                                    var titleEl = document.createElement('strong');
                                    titleEl.textContent = titleText;
                                    popupBox.appendChild(titleEl);
                                }
                                if (subtitleText) {
                                    var subEl = document.createElement('div');
                                    subEl.style.marginTop = '2px';
                                    subEl.style.opacity = '0.78';
                                    subEl.textContent = subtitleText;
                                    popupBox.appendChild(subEl);
                                }
                                marker.bindPopup(popupBox);
                            }

                            window.__nexusRecenter = function () {
                                map.setView(center, defaultZoom, { animate: true });
                            };
                            window.__nexusZoomIn = function () {
                                map.zoomIn();
                            };
                            window.__nexusZoomOut = function () {
                                map.zoomOut();
                            };

                            map.whenReady(function () {
                                if (window.NexusMapBridge) window.NexusMapBridge.onTilesReady();
                            });
                        } catch (e) {
                            if (window.NexusMapBridge) window.NexusMapBridge.onMapError();
                        }
                    })();
                </script>
            </body>
            </html>
        """.trimIndent()
    }

    fun parseNominatimFirstCoordinate(jsonText: String): Pair<Double, Double>? = runCatching {
        val array = Json.parseToJsonElement(jsonText).jsonArray
        val first = array.firstOrNull()?.jsonObject ?: return@runCatching null
        val lat = first["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@runCatching null
        val lon = first["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@runCatching null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@runCatching null
        lat to lon
    }.getOrNull()

    private fun escapeJsString(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '\'' -> append("\\'")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '<' -> append("\\u003C")
                '>' -> append("\\u003E")
                '/' -> append("\\/")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                else -> append(ch)
            }
        }
    }

    private fun encodeParam(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}

internal suspend fun geocodeAddressCoordinates(
    context: Context,
    query: String
): Pair<Double, Double>? = withContext(Dispatchers.IO) {
    if (query.isBlank()) return@withContext null
    val androidResult = if (Geocoder.isPresent()) {
        runCatching {
            val geocoder = Geocoder(context, Locale("pt", "BR"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(query, 1) { addresses ->
                        val first = addresses.firstOrNull()
                        if (cont.isActive) {
                            cont.resume(first?.let { it.latitude to it.longitude })
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val first = geocoder.getFromLocationName(query, 1)?.firstOrNull()
                first?.let { it.latitude to it.longitude }
            }
        }.getOrNull()
    } else {
        null
    }
    androidResult ?: fetchNominatimCoordinates(query)
}

private fun fetchNominatimCoordinates(query: String): Pair<Double, Double>? = runCatching {
    val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
    val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
    val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 6000
        readTimeout = 6000
        setRequestProperty("User-Agent", "NEXUS-Android/5.3")
        setRequestProperty("Accept", "application/json")
    }
    try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        EventMiniMapSupport.parseNominatimFirstCoordinate(body)
    } finally {
        conn.disconnect()
    }
}.getOrNull()

internal fun openInExternalMap(
    context: Context,
    query: String,
    coords: Pair<Double, Double>?
) {
    runCatching {
        val geoUri = if (coords != null) {
            Uri.parse("geo:${coords.first},${coords.second}?q=${Uri.encode(query)}")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
    }.onFailure {
        runCatching {
            val osmUrl = EventMiniMapSupport.buildOpenStreetMapViewUrl(query, coords)
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(osmUrl)))
        }
    }
}

internal fun readLastKnownUserLocation(context: Context): Pair<Double, Double>? {
    val hasFine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) return null

    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@runCatching null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        providers.firstNotNullOfOrNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }?.let { loc -> loc.latitude to loc.longitude }
    }.getOrNull()
}

internal fun openRouteInOpenStreetMap(
    context: Context,
    query: String,
    coords: Pair<Double, Double>?
) {
    runCatching {
        val url = EventMiniMapSupport.buildOpenStreetMapRouteUrl(query, coords)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
