package com.nexus.app.ui.screens.events

import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.os.Build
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

internal object EventMiniMapSupport {
    const val OSM_TILE_URL = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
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
        val darkCss = if (isDark) {
            """
            .leaflet-tile-pane {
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
                <link rel="stylesheet" href="$LEAFLET_CSS_URL" crossorigin="" />
                <style>
                    html, body, #map {
                        margin: 0;
                        padding: 0;
                        width: 100%;
                        height: 100%;
                        overflow: hidden;
                        background: transparent;
                    }
                    $darkCss
                </style>
            </head>
            <body>
                <div id="map"></div>
                <script src="$LEAFLET_JS_URL" crossorigin=""></script>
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

                            var tiles = L.tileLayer('$OSM_TILE_URL', {
                                maxZoom: 19,
                                attribution: '&copy; OpenStreetMap'
                            }).addTo(map);

                            tiles.on('load', function () {
                                if (window.NexusMapBridge) window.NexusMapBridge.onTilesReady();
                            });

                            var marker = L.marker(center).addTo(map);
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
