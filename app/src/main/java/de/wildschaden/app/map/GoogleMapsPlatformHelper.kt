package de.wildschaden.app.map

import android.content.Context
import com.google.android.gms.maps.MapsApiSettings
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.OnMapsSdkInitializedCallback
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.MapType
import de.wildschaden.app.BuildConfig
import java.util.Locale

/**
 * Available rendering engines for the hunting ground map screen.
 *
 * [OSMDROID_OFFLINE] remains the default engine for forest dead zones around Rechberg using
 * pre-cached OpenStreetMap tiles. [GOOGLE_MAPS] activates live satellite, hybrid, and terrain
 * imagery via the official Maps SDK for Android without caching Google Maps content locally.
 */
enum class MapEngine(val labelDe: String) {
    OSMDROID_OFFLINE("Offline-Revierkarte"),
    GOOGLE_MAPS("Google Maps")
}

/**
 * Supported base map layers for Maps SDK for Android (Maps Compose [MapType]).
 */
enum class GoogleMapLayer(
    val labelDe: String,
    val mapType: MapType
) {
    HYBRID("Hybrid", MapType.HYBRID),
    SATELLITE("Satellit", MapType.SATELLITE),
    TERRAIN("Gelände", MapType.TERRAIN),
    NORMAL("Karte", MapType.NORMAL)
}

/**
 * Reason why a requested [MapEngine.GOOGLE_MAPS] view fell back to [MapEngine.OSMDROID_OFFLINE].
 */
enum class MapFallbackReason {
    API_KEY_NOT_CONFIGURED,
    OFFLINE_MODE_ACTIVE
}

/**
 * Resolved map engine state after checking API key configuration and offline mode.
 */
data class MapModeResolution(
    val activeEngine: MapEngine,
    val fallbackReason: MapFallbackReason? = null
) {
    val isGoogleMapsActive: Boolean
        get() = activeEngine == MapEngine.GOOGLE_MAPS
}

/**
 * Coordinates Google Maps Platform configuration, fallback behavior, and usage attribution
 * for the Maps SDK for Android integration.
 *
 * Documentation:
 * - Maps SDK for Android: https://developers.google.com/maps/documentation/android-sdk/overview?utm_campaign=gmp_git_agentskills_v1
 * - Maps Compose Library: https://developers.google.com/maps/documentation/android-sdk/maps-compose?utm_campaign=gmp_git_agentskills_v1
 */
object GoogleMapsPlatformHelper {
    const val USAGE_ATTRIBUTION_ID: String = "gmp_git_agentskills_v1"

    const val MAPS_DEMO_KEY_URL: String =
        "https://mapsplatform.google.com/maps-demo-key?utm_campaign=gmp_git_agentskills_v1"

    const val CLOUD_CONSOLE_CREDENTIALS_URL: String =
        "https://console.cloud.google.com/google/maps-apis/credentials?utm_campaign=gmp_git_agentskills_v1"

    const val API_KEY_RESTRICTIONS_URL: String =
        "https://docs.cloud.google.com/api-keys/docs/add-restrictions-api-keys?utm_campaign=gmp_git_agentskills_v1"

    const val MAPS_TOS_URL: String =
        "https://cloud.google.com/maps-platform/terms?utm_campaign=gmp_git_agentskills_v1"

    const val MAPS_EEA_TERMS_URL: String =
        "https://cloud.google.com/terms/maps-platform/eea/maps-service-terms?utm_campaign=gmp_git_agentskills_v1"

    private val placeholderValues = setOf(
        "",
        "YOUR_GOOGLE_MAPS_API_KEY",
        "MY_GOOGLE_MAPS_API_KEY",
        "YOUR_MAPS_API_KEY",
        "YOUR_API_KEY",
        "MAPS_API_KEY",
        "PLACEHOLDER",
        "REPLACE_ME",
        "TODO"
    )

    @Volatile
    private var isSdkInitialized: Boolean = false

    fun defaultEngine(): MapEngine = MapEngine.OSMDROID_OFFLINE

    fun availableGoogleLayers(): List<GoogleMapLayer> = listOf(
        GoogleMapLayer.HYBRID,
        GoogleMapLayer.SATELLITE,
        GoogleMapLayer.TERRAIN,
        GoogleMapLayer.NORMAL
    )

    /**
     * Returns true if a non-blank, non-placeholder Maps SDK for Android API key is available.
     */
    fun isApiKeyConfigured(apiKey: String = BuildConfig.GOOGLE_MAPS_API_KEY): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return false
        val normalized = trimmed.uppercase(Locale.US)
        if (normalized in placeholderValues) return false
        if (normalized.startsWith("YOUR_") || normalized.startsWith("MY_")) return false
        return true
    }

    /**
     * Resolves which map engine should render given the user's selection, key availability,
     * and offline-test toggle. Never falls through to Google Maps when offline or unconfigured.
     */
    fun resolveMapMode(
        requestedEngine: MapEngine,
        apiKey: String = BuildConfig.GOOGLE_MAPS_API_KEY,
        isOfflineMode: Boolean = OsmCacheManager.isOfflineTestMode
    ): MapModeResolution {
        if (requestedEngine == MapEngine.OSMDROID_OFFLINE) {
            return MapModeResolution(activeEngine = MapEngine.OSMDROID_OFFLINE)
        }
        if (isOfflineMode) {
            return MapModeResolution(
                activeEngine = MapEngine.OSMDROID_OFFLINE,
                fallbackReason = MapFallbackReason.OFFLINE_MODE_ACTIVE
            )
        }
        if (!isApiKeyConfigured(apiKey)) {
            return MapModeResolution(
                activeEngine = MapEngine.OSMDROID_OFFLINE,
                fallbackReason = MapFallbackReason.API_KEY_NOT_CONFIGURED
            )
        }
        return MapModeResolution(activeEngine = MapEngine.GOOGLE_MAPS)
    }

    /**
     * Initializes Maps SDK for Android with the latest renderer and registers the required
     * Google Maps Platform usage attribution ID before rendering a map.
     */
    fun initializeSdkWithAttribution(context: Context): Boolean {
        if (isSdkInitialized) return true
        return synchronized(this) {
            if (isSdkInitialized) return@synchronized true
            runCatching {
                val appContext = context.applicationContext
                val status = MapsInitializer.initialize(
                    appContext,
                    MapsInitializer.Renderer.LATEST,
                    OnMapsSdkInitializedCallback { _ -> }
                )
                MapsApiSettings.addInternalUsageAttributionId(appContext, USAGE_ATTRIBUTION_ID)
                val ready = status == 0
                isSdkInitialized = ready
                ready
            }.getOrDefault(false)
        }
    }

    /**
     * Formats local user-owned damage report metadata for map marker info windows.
     */
    fun formatMarkerSnippet(
        location: String,
        estimatedDamage: Double?,
        status: String
    ): String {
        val damageStr = estimatedDamage?.let {
            String.format(Locale.GERMANY, "\nSchaden: %.0f €", it)
        }.orEmpty()
        return "$location$damageStr\nStatus: $status"
    }

    fun formatCoordinatesDe(latitude: Double, longitude: Double): String {
        return String.format(Locale.GERMANY, "%.5f° N, %.5f° E", latitude, longitude)
    }

    fun formatCoordinatesUs(latitude: Double, longitude: Double): String {
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }

    fun markerHueForStatus(status: String): Float = when (status.trim().lowercase(Locale.GERMANY)) {
        "erledigt", "abgeschlossen" -> BitmapDescriptorFactory.HUE_GREEN
        "in bearbeitung" -> BitmapDescriptorFactory.HUE_ORANGE
        else -> BitmapDescriptorFactory.HUE_RED
    }
}
