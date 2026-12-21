package de.wildschaden.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.map.MapMarkerAnimationHelper
import de.wildschaden.app.map.MarkerImpactRippleOverlay
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Locale

@Composable
fun MapScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val reports by viewModel.allReports.collectAsState()

    var pinnedPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var activePinMarker by remember { mutableStateOf<Marker?>(null) }
    var mapInstance by remember { mutableStateOf<MapView?>(null) }
    val rippleOverlay = remember { MarkerImpactRippleOverlay() }

    val rechbergCenter = remember {
        GeoPoint(BuildConfig.DEFAULT_LATITUDE, BuildConfig.DEFAULT_LONGITUDE)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val pinnedReportsCount = remember(reports) { reports.count { it.latitude != null } }

    DisposableEffect(Unit) {
        onDispose {
            rippleOverlay.stop()
        }
    }

    DisposableEffect(lifecycleOwner, mapInstance) {
        val map = mapInstance ?: return@DisposableEffect onDispose {}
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
            map.onPause()
            map.onDetach()
        }
    }

    fun placeAnimatedPin(map: MapView, point: GeoPoint) {
        pinnedPoint = point
        val marker = activePinMarker ?: Marker(map).also {
            activePinMarker = it
            map.overlays.add(it)
        }
        marker.title = "📍 Neuer Schadensort"
        marker.snippet = String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude)
        MapMarkerAnimationHelper.animateMarkerEntry(
            mapView = map,
            marker = marker,
            targetPoint = point,
            rippleOverlay = rippleOverlay,
            enableContinuousBeacon = true
        )
    }

    LaunchedEffect(reports, mapInstance) {
        val map = mapInstance ?: return@LaunchedEffect
        map.overlays.clear()

        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                if (p != null) {
                    placeAnimatedPin(map, p)
                    return true
                }
                return false
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null) {
                    placeAnimatedPin(map, p)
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
                val reportMarker = Marker(map).apply {
                    position = GeoPoint(lat, lon)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = "${report.animal} • ${report.type}"
                    val damageStr = report.estimatedDamage?.let {
                        String.format(Locale.GERMANY, "\nSchaden: %.0f €", it)
                    }.orEmpty()
                    snippet = "${report.location}$damageStr\nStatus: ${report.status}"
                }
                map.overlays.add(reportMarker)
            }
        }

        pinnedPoint?.let { pt ->
            val marker = Marker(map).apply {
                position = pt
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "📍 Neuer Schadensort"
                snippet = String.format(Locale.US, "%.5f, %.5f", pt.latitude, pt.longitude)
            }
            activePinMarker = marker
            map.overlays.add(marker)
        }

        map.invalidate()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                OsmCacheManager.initialize(ctx)
                MapView(ctx).apply {
                    OsmCacheManager.configureMapView(this)
                    controller.setZoom(14.5)
                    controller.setCenter(rechbergCenter)
                    mapInstance = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Floating Status + Center Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BadgeGreenBg,
                shadowElevation = 2.dp
            ) {
                Text(
                    text = "Offline-Karten aktiv (Rechberg)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BadgeGreenText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            ExtendedFloatingActionButton(
                onClick = {
                    mapInstance?.controller?.setZoom(14.8)
                    mapInstance?.controller?.animateTo(rechbergCenter)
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

        // Bottom Card: Pinned Location Actions or Quick Guidance
        val currentPin = pinnedPoint
        if (currentPin != null) {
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
                                text = String.format(
                                    Locale.GERMANY,
                                    "%.5f° N, %.5f° E",
                                    currentPin.latitude,
                                    currentPin.longitude
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                pinnedPoint = null
                                activePinMarker?.let { mapInstance?.overlays?.remove(it) }
                                activePinMarker = null
                                rippleOverlay.stop()
                                mapInstance?.invalidate()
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
                                viewModel.setPinnedLocation(
                                    currentPin.latitude,
                                    currentPin.longitude
                                )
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
                                viewModel.setPinnedLocation(
                                    currentPin.latitude,
                                    currentPin.longitude
                                )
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
