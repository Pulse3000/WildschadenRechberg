package de.wildschaden.app

import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.MapType
import de.wildschaden.app.map.GoogleMapLayer
import de.wildschaden.app.map.GoogleMapsPlatformHelper
import de.wildschaden.app.map.MapEngine
import de.wildschaden.app.map.MapFallbackReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleMapsPlatformTest {

    @Test
    fun `isApiKeyConfigured rejects blank and placeholder values and accepts real keys`() {
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured(""))
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured("   "))
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured("YOUR_GOOGLE_MAPS_API_KEY"))
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured("MY_GOOGLE_MAPS_API_KEY"))
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured("YOUR_API_KEY"))
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured("your_custom_placeholder"))
        assertFalse(GoogleMapsPlatformHelper.isApiKeyConfigured("PLACEHOLDER"))

        assertTrue(GoogleMapsPlatformHelper.isApiKeyConfigured("configured-maps-sdk-token-98765"))
        assertTrue(GoogleMapsPlatformHelper.isApiKeyConfigured("  configured-maps-sdk-token-98765  "))
    }

    @Test
    fun `default engine is offline OSMDroid and Google Maps falls back cleanly when unconfigured or offline`() {
        assertEquals(MapEngine.OSMDROID_OFFLINE, GoogleMapsPlatformHelper.defaultEngine())

        val offlineRequested = GoogleMapsPlatformHelper.resolveMapMode(
            requestedEngine = MapEngine.OSMDROID_OFFLINE,
            apiKey = "",
            isOfflineMode = false
        )
        assertEquals(MapEngine.OSMDROID_OFFLINE, offlineRequested.activeEngine)
        assertFalse(offlineRequested.isGoogleMapsActive)
        assertNull(offlineRequested.fallbackReason)

        val missingKeyFallback = GoogleMapsPlatformHelper.resolveMapMode(
            requestedEngine = MapEngine.GOOGLE_MAPS,
            apiKey = "YOUR_GOOGLE_MAPS_API_KEY",
            isOfflineMode = false
        )
        assertEquals(MapEngine.OSMDROID_OFFLINE, missingKeyFallback.activeEngine)
        assertFalse(missingKeyFallback.isGoogleMapsActive)
        assertEquals(MapFallbackReason.API_KEY_NOT_CONFIGURED, missingKeyFallback.fallbackReason)

        val offlineModeFallback = GoogleMapsPlatformHelper.resolveMapMode(
            requestedEngine = MapEngine.GOOGLE_MAPS,
            apiKey = "configured-maps-sdk-token-98765",
            isOfflineMode = true
        )
        assertEquals(MapEngine.OSMDROID_OFFLINE, offlineModeFallback.activeEngine)
        assertFalse(offlineModeFallback.isGoogleMapsActive)
        assertEquals(MapFallbackReason.OFFLINE_MODE_ACTIVE, offlineModeFallback.fallbackReason)

        val activeGoogleMaps = GoogleMapsPlatformHelper.resolveMapMode(
            requestedEngine = MapEngine.GOOGLE_MAPS,
            apiKey = "configured-maps-sdk-token-98765",
            isOfflineMode = false
        )
        assertEquals(MapEngine.GOOGLE_MAPS, activeGoogleMaps.activeEngine)
        assertTrue(activeGoogleMaps.isGoogleMapsActive)
        assertNull(activeGoogleMaps.fallbackReason)
    }

    @Test
    fun `usage attribution id and documentation links match GMP agent skills requirements`() {
        assertEquals("gmp_git_agentskills_v1", GoogleMapsPlatformHelper.USAGE_ATTRIBUTION_ID)

        val urls = listOf(
            GoogleMapsPlatformHelper.MAPS_DEMO_KEY_URL,
            GoogleMapsPlatformHelper.CLOUD_CONSOLE_CREDENTIALS_URL,
            GoogleMapsPlatformHelper.API_KEY_RESTRICTIONS_URL,
            GoogleMapsPlatformHelper.MAPS_TOS_URL,
            GoogleMapsPlatformHelper.MAPS_EEA_TERMS_URL
        )
        urls.forEach { url ->
            assertTrue(
                "Expected utm_campaign=gmp_git_agentskills_v1 in $url",
                url.contains("utm_campaign=gmp_git_agentskills_v1")
            )
        }
    }

    @Test
    fun `available Google map layers expose hybrid satellite terrain and normal map types`() {
        val layers = GoogleMapsPlatformHelper.availableGoogleLayers()
        assertEquals(
            listOf(
                GoogleMapLayer.HYBRID,
                GoogleMapLayer.SATELLITE,
                GoogleMapLayer.TERRAIN,
                GoogleMapLayer.NORMAL
            ),
            layers
        )
        assertEquals(MapType.HYBRID, GoogleMapLayer.HYBRID.mapType)
        assertEquals(MapType.SATELLITE, GoogleMapLayer.SATELLITE.mapType)
        assertEquals(MapType.TERRAIN, GoogleMapLayer.TERRAIN.mapType)
        assertEquals(MapType.NORMAL, GoogleMapLayer.NORMAL.mapType)
    }

    @Test
    fun `marker snippet and status hue helpers format local report metadata accurately`() {
        val snippetWithDamage = GoogleMapsPlatformHelper.formatMarkerSnippet(
            location = "Flur Steinkreuz",
            estimatedDamage = 240.0,
            status = "In Bearbeitung"
        )
        assertTrue(snippetWithDamage.contains("Flur Steinkreuz"))
        assertTrue(snippetWithDamage.contains("240 €"))
        assertTrue(snippetWithDamage.contains("Status: In Bearbeitung"))

        val snippetWithoutDamage = GoogleMapsPlatformHelper.formatMarkerSnippet(
            location = "Hochwald Nord",
            estimatedDamage = null,
            status = "Neu"
        )
        assertFalse(snippetWithoutDamage.contains("Schaden:"))
        assertTrue(snippetWithoutDamage.contains("Status: Neu"))

        assertEquals(
            BitmapDescriptorFactory.HUE_GREEN,
            GoogleMapsPlatformHelper.markerHueForStatus("Erledigt"),
            0.001f
        )
        assertEquals(
            BitmapDescriptorFactory.HUE_ORANGE,
            GoogleMapsPlatformHelper.markerHueForStatus("In Bearbeitung"),
            0.001f
        )
        assertEquals(
            BitmapDescriptorFactory.HUE_RED,
            GoogleMapsPlatformHelper.markerHueForStatus("Neu"),
            0.001f
        )
    }
}
