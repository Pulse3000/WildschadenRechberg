package de.wildschaden.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker as GoogleMapMarker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.map.GoogleMapLayer
import de.wildschaden.app.map.GoogleMapsPlatformHelper
import de.wildschaden.app.map.MapEngine
import de.wildschaden.app.map.MapFallbackReason
import de.wildschaden.app.map.MapMarkerAnimationHelper
import de.wildschaden.app.map.MarkerImpactRippleOverlay
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker as OsmMarker

@Composable
fun MapScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val reports by viewModel.allReports.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    // Engine-agnostic tapped coordinates (local user input only; never persisted Google Maps API data)
    var pinnedCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    // OSMDroid stays the default offline-first engine for Rechberg forest dead zones
    var requestedEngine by remember { mutableStateOf(GoogleMapsPlatformHelper.defaultEngine()) }
    var selectedGoogleLayer by remember { mutableStateOf(GoogleMapLayer.HYBRID) }
    var showFallbackBanner by remember { mutableStateOf(false) }

    val mapResolution = remember(requestedEngine, OsmCacheManager.isOfflineTestMode) {
        GoogleMapsPlatformHelper.resolveMapMode(
            requestedEngine = requestedEngine,
            isOfflineMode = OsmCacheManager.isOfflineTestMode
        )
    }

    var activePinMarker by remember { mutableStateOf<OsmMarker?>(null) }
    var osmMapInstance by remember { mutableStateOf<MapView?>(null) }
    val rippleOverlay = remember { MarkerImpactRippleOverlay() }

    val rechbergCenter = remember {
        GeoPoint(BuildConfig.DEFAULT_LATITUDE, BuildConfig.DEFAULT_LONGITUDE)
    }
    val rechbergLatLng = remember {
        LatLng(BuildConfig.DEFAULT_LATITUDE, BuildConfig.DEFAULT_LONGITUDE)
    }
    val googleCameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(rechbergLatLng, 14.5f)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val pinnedReportsCount = remember(reports) { reports.count { it.latitude != null } }

    DisposableEffect(Unit) {
        onDispose {
            rippleOverlay.stop()
        }
    }

    DisposableEffect(lifecycleOwner, osmMapInstance, mapResolution.isGoogleMapsActive) {
        if (mapResolution.isGoogleMapsActive) return@DisposableEffect onDispose {}
        val map = osmMapInstance ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            rippleOverlay.stop()
            activePinMarker = null
            osmMapInstance = null
            map.onPause()
            map.onDetach()
        }
    }

    fun placeAnimatedOsmPin(map: MapView, point: GeoPoint) {
        pinnedCoords = point.latitude to point.longitude
        val marker = activePinMarker ?: OsmMarker(map).also {
            activePinMarker = it
            map.overlays.add(it)
        }
        marker.title = "📍 Neuer Schadensort"
        marker.snippet = GoogleMapsPlatformHelper.formatCoordinatesUs(point.latitude, point.longitude)
        MapMarkerAnimationHelper.animateMarkerEntry(
            mapView = map,
            marker = marker,
            targetPoint = point,
            rippleOverlay = rippleOverlay,
            enableContinuousBeacon = true
        )
    }

    LaunchedEffect(reports, osmMapInstance, mapResolution.activeEngine) {
        if (mapResolution.isGoogleMapsActive) return@LaunchedEffect
        val map = osmMapInstance ?: return@LaunchedEffect
        map.overlays.clear()

        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                if (p != null) {
                    placeAnimatedOsmPin(map, p)
                    return true
                }
                return false
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null) {
                    placeAnimatedOsmPin(map, p)
                    return true
                }
                return false
            }
        }
        map.overlays.add(MapEventsOverlay(receiver))
        map.overlays.add(rippleOverlay)

        reports.forEach { report ->
            val lat = report.latitude
            val lon = report.longitude
            if (lat != null && lon != null) {
                val reportMarker = OsmMarker(map).apply {
                    position = GeoPoint(lat, lon)
                    setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_BOTTOM)
                    title = "${report.animal} • ${report.type}"
                    snippet = GoogleMapsPlatformHelper.formatMarkerSnippet(
                        location = report.location,
                        estimatedDamage = report.estimatedDamage,
                        status = report.status
                    )
                }
                map.overlays.add(reportMarker)
            }
        }

        pinnedCoords?.let { (lat, lon) ->
            val marker = OsmMarker(map).apply {
                position = GeoPoint(lat, lon)
                setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_BOTTOM)
                title = "📍 Neuer Schadensort"
                snippet = GoogleMapsPlatformHelper.formatCoordinatesUs(lat, lon)
            }
            activePinMarker = marker
            map.overlays.add(marker)
        }

        map.invalidate()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mapResolution.isGoogleMapsActive) {
            GoogleMapsOverlayCanvas(
                reports = reports,
                pinnedCoords = pinnedCoords,
                selectedLayer = selectedGoogleLayer,
                cameraPositionState = googleCameraState,
                hasPinnedCard = pinnedCoords != null,
                onPinPlaced = { latLng ->
                    pinnedCoords = latLng.latitude to latLng.longitude
                    coroutineScope.launch {
                        try {
                            googleCameraState.animate(
                                update = CameraUpdateFactory.newLatLng(latLng),
                                durationMs = 450
                            )
                        } catch (_: CancellationException) {
                            // Camera animation interrupted by user gesture or subsequent request
                        }
                    }
                },
                onSwitchToOffline = {
                    requestedEngine = MapEngine.OSMDROID_OFFLINE
                    showFallbackBanner = false
                }
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    OsmCacheManager.initialize(ctx)
                    MapView(ctx).apply {
                        OsmCacheManager.configureMapView(this)
                        controller.setZoom(14.5)
                        controller.setCenter(rechbergCenter)
                        osmMapInstance = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top Floating Controls: Status + Center Button + Engine & Layer Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (mapResolution.isGoogleMapsActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        BadgeGreenBg
                    },
                    shadowElevation = 2.dp
                ) {
                    Text(
                        text = if (mapResolution.isGoogleMapsActive) {
                            "Google Maps • ${selectedGoogleLayer.labelDe}"
                        } else if (OsmCacheManager.isOfflineTestMode) {
                            "Offline-Testmodus (Rechberg)"
                        } else {
                            "Offline-Karten aktiv (Rechberg)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (mapResolution.isGoogleMapsActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            BadgeGreenText
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                ExtendedFloatingActionButton(
                    onClick = {
                        if (mapResolution.isGoogleMapsActive) {
                            coroutineScope.launch {
                                try {
                                    googleCameraState.animate(
                                        update = CameraUpdateFactory.newLatLngZoom(rechbergLatLng, 14.8f),
                                        durationMs = 600
                                    )
                                } catch (_: CancellationException) {
                                    // Interrupted by gesture
                                }
                            }
                        } else {
                            osmMapInstance?.controller?.setZoom(14.8)
                            osmMapInstance?.controller?.animateTo(rechbergCenter)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rechberg zentrieren", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Map Engine Switcher (Offline OSMDroid <-> Live Google Maps Satellite/Hybrid/Terrain)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !mapResolution.isGoogleMapsActive,
                    onClick = {
                        requestedEngine = MapEngine.OSMDROID_OFFLINE
                        showFallbackBanner = false
                    },
                    label = { Text("Offline-Revierkarte") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    )
                )

                FilterChip(
                    selected = mapResolution.isGoogleMapsActive,
                    onClick = {
                        requestedEngine = MapEngine.GOOGLE_MAPS
                        val nextResolution = GoogleMapsPlatformHelper.resolveMapMode(
                            requestedEngine = MapEngine.GOOGLE_MAPS,
                            isOfflineMode = OsmCacheManager.isOfflineTestMode
                        )
                        showFallbackBanner = nextResolution.fallbackReason != null
                    },
                    label = { Text("Google Maps (Satellit)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.SatelliteAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    )
                )
            }

            // Layer chips when Google Maps mode is active
            if (mapResolution.isGoogleMapsActive) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GoogleMapsPlatformHelper.availableGoogleLayers().forEach { layer ->
                        FilterChip(
                            selected = selectedGoogleLayer == layer,
                            onClick = { selectedGoogleLayer = layer },
                            label = { Text(layer.labelDe) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            )
                        )
                    }
                }
            }

            // Setup / Maps Demo Key or Offline-Mode Banner when Google Maps cannot activate
            val fallbackReason = mapResolution.fallbackReason
            if (showFallbackBanner && fallbackReason != null) {
                GoogleMapsFallbackBanner(
                    reason = fallbackReason,
                    onOpenDemoKeyGuide = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    GoogleMapsPlatformHelper.MAPS_DEMO_KEY_URL.toUri()
                                )
                            )
                        }
                    },
                    onDismissToOffline = {
                        requestedEngine = MapEngine.OSMDROID_OFFLINE
                        showFallbackBanner = false
                    }
                )
            }
        }

        // Bottom Card: Pinned Location Actions or Quick Guidance
        val currentPin = pinnedCoords
        if (currentPin != null) {
            val (pinLat, pinLon) = currentPin
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .align(Alignment.BottomCenter),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Markierter Standort",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = GoogleMapsPlatformHelper.formatCoordinatesDe(pinLat, pinLon),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                pinnedCoords = null
                                activePinMarker?.let { osmMapInstance?.overlays?.remove(it) }
                                activePinMarker = null
                                rippleOverlay.stop()
                                osmMapInstance?.invalidate()
                            }
                        ) {
                            Icon(imageVector = Icons.Filled.Close, contentDescription = "Pin löschen")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.setPinnedLocation(pinLat, pinLon)
                                navController.navigate("neuer_schaden")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddLocationAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Melden")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.setPinnedLocation(pinLat, pinLon)
                                navController.navigate("gps_tracking")
                            },
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Schadensradius per GPS ablaufen")
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tippe auf die Karte, um einen Schadensort zu markieren",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• $pinnedReportsCount Pins",
                        color = Color(0xFF86EFAC),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun GoogleMapsOverlayCanvas(
    reports: List<DamageReport>,
    pinnedCoords: Pair<Double, Double>?,
    selectedLayer: GoogleMapLayer,
    cameraPositionState: CameraPositionState,
    hasPinnedCard: Boolean,
    onPinPlaced: (LatLng) -> Unit,
    onSwitchToOffline: () -> Unit
) {
    val context = LocalContext.current
    // Register required Google Maps Platform usage attribution before instantiating GoogleMap
    val isSdkReady = remember(context) {
        GoogleMapsPlatformHelper.initializeSdkWithAttribution(context)
    }

    if (!isSdkReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Google Play-Dienste nicht verfügbar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Für die Google Maps Satellitenansicht werden aktuelle Google Play-Dienste benötigt. Die Offline-Revierkarte (OSMDroid) steht weiterhin vollständig bereit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onSwitchToOffline) {
                        Text("Zur Offline-Revierkarte wechseln")
                    }
                }
            }
        }
        return
    }

    var isMapLoaded by remember { mutableStateOf(false) }

    val mapProperties = remember(selectedLayer) {
        MapProperties(
            mapType = selectedLayer.mapType,
            isBuildingEnabled = true
        )
    }

    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            compassEnabled = true,
            mapToolbarEnabled = false,
            zoomGesturesEnabled = true,
            scrollGesturesEnabled = true,
            tiltGesturesEnabled = true,
            rotationGesturesEnabled = true
        )
    }

    // Reserve padding so Google attribution watermark and compass remain unobstructed
    val mapContentPadding = PaddingValues(
        top = 156.dp,
        bottom = if (hasPinnedCard) 176.dp else 72.dp
    )

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = mapProperties,
        uiSettings = mapUiSettings,
        contentPadding = mapContentPadding,
        mapColorScheme = ComposeMapColorScheme.FOLLOW_SYSTEM,
        onMapLoaded = { isMapLoaded = true },
        onMapClick = onPinPlaced,
        onMapLongClick = onPinPlaced
    ) {
        reports.forEach { report ->
            val lat = report.latitude
            val lon = report.longitude
            if (lat != null && lon != null) {
                key(report.id) {
                    val markerState = rememberUpdatedMarkerState(position = LatLng(lat, lon))
                    val markerIcon = remember(isMapLoaded, report.status) {
                        if (isMapLoaded) {
                            runCatching {
                                BitmapDescriptorFactory.defaultMarker(
                                    GoogleMapsPlatformHelper.markerHueForStatus(report.status)
                                )
                            }.getOrNull()
                        } else {
                            null
                        }
                    }
                    GoogleMapMarker(
                        state = markerState,
                        title = "${report.animal} • ${report.type}",
                        snippet = GoogleMapsPlatformHelper.formatMarkerSnippet(
                            location = report.location,
                            estimatedDamage = report.estimatedDamage,
                            status = report.status
                        ),
                        icon = markerIcon
                    )
                }
            }
        }

        pinnedCoords?.let { (lat, lon) ->
            val pinState = rememberUpdatedMarkerState(position = LatLng(lat, lon))
            val pinIcon = remember(isMapLoaded) {
                if (isMapLoaded) {
                    runCatching {
                        BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                    }.getOrNull()
                } else {
                    null
                }
            }
            GoogleMapMarker(
                state = pinState,
                title = "📍 Neuer Schadensort",
                snippet = GoogleMapsPlatformHelper.formatCoordinatesUs(lat, lon),
                icon = pinIcon
            )
        }
    }
}

@Composable
private fun GoogleMapsFallbackBanner(
    reason: MapFallbackReason,
    onOpenDemoKeyGuide: () -> Unit,
    onDismissToOffline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BadgeOrangeBg
                    ) {
                        Icon(
                            imageVector = if (reason == MapFallbackReason.OFFLINE_MODE_ACTIVE) {
                                Icons.Filled.CloudOff
                            } else {
                                Icons.Filled.Key
                            },
                            contentDescription = null,
                            tint = BadgeOrangeText,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                    Text(
                        text = if (reason == MapFallbackReason.OFFLINE_MODE_ACTIVE) {
                            "Offline-Modus aktiv"
                        } else {
                            "Google Maps API-Key einrichten"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismissToOffline,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hinweis schließen",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = if (reason == MapFallbackReason.OFFLINE_MODE_ACTIVE) {
                    "Google Maps (Satellit / Hybrid / Gelände) benötigt eine Online-Verbindung und wird nicht dauerhaft zwischengespeichert. Die Offline-Revierkarte (OSMDroid) bleibt aktiv."
                } else {
                    "Trage GOOGLE_MAPS_API_KEY in local.properties ein, um Google Maps (Satellit, Hybrid & Gelände) freizuschalten. Für Prototyping ohne Cloud-Abrechnung steht der kostenlose Maps Demo Key bereit; für Produktion Key auf Paketname, SHA-1 und Maps SDK for Android einschränken."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (reason == MapFallbackReason.API_KEY_NOT_CONFIGURED) {
                    OutlinedButton(
                        onClick = onOpenDemoKeyGuide,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Maps Demo Key", style = MaterialTheme.typography.labelMedium)
                    }
                }
                TextButton(onClick = onDismissToOffline) {
                    Text("Bei Offline-Karte bleiben", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
