package com.nexus.app

import com.nexus.app.ui.screens.events.EventMiniMapSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventMiniMapUrlTest {

    @Test
    fun buildAddressQuery_deduplicatesCaseInsensitivelyAndSkipsBlanks() {
        val query = EventMiniMapSupport.buildAddressQuery(
            locationName = "Allianz Parque",
            address = "Av. Francisco Matarazzo, 1705",
            city = "São Paulo",
            state = "São Paulo"
        )
        assertEquals(
            "Allianz Parque, Av. Francisco Matarazzo, 1705, São Paulo",
            query
        )
    }

    @Test
    fun buildLeafletMapHtml_includesOpenStreetMapTilesCssMarkerIconsAndControls() {
        val html = EventMiniMapSupport.buildLeafletMapHtml(
            latitude = -23.545235,
            longitude = -46.638615,
            markerTitle = "Teatro Municipal",
            markerSubtitle = "Centro, São Paulo",
            isDark = true,
            zoom = 15
        )

        assertTrue(html.contains(EventMiniMapSupport.CARTO_DARK_TILE_URL))
        assertTrue(html.contains(EventMiniMapSupport.OSM_TILE_URL))
        assertTrue(html.contains("leaflet.css"))
        assertTrue(html.contains("leaflet.js"))
        assertTrue(html.contains("marker-icon-2x.png"))
        assertTrue(html.contains("marker-icon.png"))
        assertTrue(html.contains("marker-shadow.png"))
        assertTrue(html.contains("L.map('map'"))
        assertTrue(html.contains("L.marker(center"))
        assertTrue(html.contains("nexus-pin-core"))
        assertTrue(html.contains("window.__nexusRecenter"))
        assertTrue(html.contains("window.__nexusZoomIn"))
        assertTrue(html.contains("window.__nexusZoomOut"))
        assertTrue(html.contains("invert(100%) hue-rotate(180deg)"))
        assertFalse(html.contains("googleapis.com"))
        assertFalse(html.contains("GOOGLE_MAPS_API_KEY"))
    }

    @Test
    fun buildLeafletMapHtml_escapesPotentialScriptBreakoutsSafely() {
        val html = EventMiniMapSupport.buildLeafletMapHtml(
            latitude = -23.55,
            longitude = -46.63,
            markerTitle = "Show </script><img src=x onerror=alert(1)>",
            markerSubtitle = "Rua 'A' \"B\"",
            isDark = false
        )

        assertFalse(html.contains("</script><img"))
        assertTrue(html.contains("\\u003C\\/script\\u003E"))
        assertTrue(html.contains(EventMiniMapSupport.CARTO_LIGHT_TILE_URL))
        assertFalse(html.contains("invert(100%)"))
    }

    @Test
    fun buildOpenStreetMapUrls_useFreeOsmWithoutGoogleMapsReferences() {
        val viewUrl = EventMiniMapSupport.buildOpenStreetMapViewUrl(
            locationQuery = "Av. Paulista, 1578, São Paulo",
            coords = -23.561414 to -46.655881
        )
        val routeUrl = EventMiniMapSupport.buildOpenStreetMapRouteUrl(
            locationQuery = "Av. Paulista, 1578, São Paulo",
            coords = -23.561414 to -46.655881
        )
        val fallbackSearch = EventMiniMapSupport.buildOpenStreetMapViewUrl(
            locationQuery = "Av. Paulista, 1578",
            coords = null
        )

        assertEquals(
            "https://www.openstreetmap.org/?mlat=-23.561414&mlon=-46.655881#map=15/-23.561414/-46.655881",
            viewUrl
        )
        assertEquals(
            "https://www.openstreetmap.org/directions?route=;-23.561414,-46.655881",
            routeUrl
        )
        assertTrue(fallbackSearch.startsWith("https://www.openstreetmap.org/search?query="))
        assertFalse(viewUrl.contains("google"))
        assertFalse(routeUrl.contains("google"))
    }

    @Test
    fun parseNominatimFirstCoordinate_parsesValidCoordinatesAndRejectsInvalidOnes() {
        val coords = EventMiniMapSupport.parseNominatimFirstCoordinate(
            """[{"lat":"-23.561414","lon":"-46.655881","display_name":"MASP"}]"""
        )
        assertNotNull(coords)
        assertEquals(-23.561414, coords!!.first, 0.000001)
        assertEquals(-46.655881, coords.second, 0.000001)

        assertNull(EventMiniMapSupport.parseNominatimFirstCoordinate("[]"))
        assertNull(EventMiniMapSupport.parseNominatimFirstCoordinate("""[{"lat":"999","lon":"0"}]"""))
        assertNull(EventMiniMapSupport.parseNominatimFirstCoordinate("invalid-json"))
    }

    @Test
    fun cartoTileMath_computesExpectedWebMercatorTileAndUrls() {
        val (fx, fy) = EventMiniMapSupport.latLonToTileFraction(-23.561414, -46.655881, 15)
        assertEquals(12137, fx.toInt())
        assertEquals(18619, fy.toInt())

        val darkUrl = EventMiniMapSupport.buildCartoTileUrl(15, 12137, 18619, isDark = true)
        val lightUrl = EventMiniMapSupport.buildCartoTileUrl(15, 12137, 18619, isDark = false)
        assertTrue(darkUrl.contains("basemaps.cartocdn.com/dark_all/15/12137/18619@2x.png"))
        assertTrue(lightUrl.contains("basemaps.cartocdn.com/light_all/15/12137/18619@2x.png"))
    }
}
