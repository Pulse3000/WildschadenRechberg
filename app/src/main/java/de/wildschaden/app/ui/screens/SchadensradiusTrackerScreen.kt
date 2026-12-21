package de.wildschaden.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.domain.GpxExporter
import de.wildschaden.app.domain.PerimeterGeometry
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.theme.BadgeYellowBg
import de.wildschaden.app.ui.theme.BadgeYellowText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("MissingPermission")
@Composable
fun SchadensradiusTrackerScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission =
            perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val waypoints = remember { mutableStateListOf<GeoPoint>() }
    var isTracking by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var manualPinMode by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var followUser by remember { mutableStateOf(true) }
    var currentLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var gpsAccuracy by remember { mutableStateOf<Float?>(null) }
    var showCompletionDialog by remember { mutableStateOf(false) }
    var mapInstance by remember { mutableStateOf<MapView?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val calculationResult by remember {
        derivedStateOf { PerimeterGeometry.calculateFromGeoPoints(waypoints.toList()) }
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

    LaunchedEffect(Unit) {
        OsmCacheManager.initialize(context)
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Live GPS Location Stream while screen is active
    DisposableEffect(hasLocationPermission, isTracking, isPaused) {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val pt = GeoPoint(loc.latitude, loc.longitude)
                currentLocation = pt
                gpsAccuracy = if (loc.hasAccuracy()) loc.accuracy else null

                if (followUser && !manualPinMode) {
                    mapInstance?.controller?.animateTo(pt)
                }

                if (isTracking && !isPaused && !isSimulating) {
                    val lastPt = waypoints.lastOrNull()
                    if (lastPt == null || lastPt.distanceToAsDouble(pt) >= 2.2) {
                        waypoints.add(pt)
                    }
                }
            }
        }

        if (hasLocationPermission) {
            runCatching {
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
                    .setMinUpdateIntervalMillis(800L)
                    .setMinUpdateDistanceMeters(1.5f)
                    .build()
                fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            }
        }

        onDispose {
            runCatching { fusedClient.removeLocationUpdates(callback) }
        }
    }

    // Update map overlays whenever waypoints or currentLocation change
    LaunchedEffect(waypoints.toList(), currentLocation, manualPinMode) {
        val map = mapInstance ?: return@LaunchedEffect
        map.overlays.clear()

        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                if (p != null && manualPinMode) {
                    waypoints.add(p)
                    Toast.makeText(context, "Eckpunkt manuell hinzugefügt", Toast.LENGTH_SHORT).show()
                    return true
                }
                return false
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null) {
                    waypoints.add(p)
                    Toast.makeText(context, "Wegpunkt per Langklick hinzugefügt", Toast.LENGTH_SHORT).show()
                    return true
                }
                return false
            }
        }
        map.overlays.add(MapEventsOverlay(receiver))

        if (waypoints.size >= 3) {
            val polygon = Polygon().apply {
                points = waypoints.toList() + waypoints.first()
                fillPaint.color = 0x4400805F
                outlinePaint.color = 0xFF00805F.toInt()
                outlinePaint.strokeWidth = 6f
                title = String.format(
                    Locale.GERMANY,
                    "Fläche: %.1f m² • Ø Radius: %.1f m",
                    calculationResult.areaM2,
                    calculationResult.radiusM
                )
            }
            map.overlays.add(polygon)

            val centroidMarker = Marker(map).apply {
                position = GeoPoint(calculationResult.centerLat, calculationResult.centerLon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Zentrum & Radius"
                snippet = String.format(
                    Locale.GERMANY,
                    "%,.1f m² • Ø %.1f m",
                    calculationResult.areaM2,
                    calculationResult.radiusM
                )
            }
            map.overlays.add(centroidMarker)
        } else if (waypoints.size >= 2) {
            val polyline = Polyline().apply {
                setPoints(waypoints.toList())
                outlinePaint.color = 0xFFF47920.toInt()
                outlinePaint.strokeWidth = 6f
            }
            map.overlays.add(polyline)
        }

        waypoints.forEachIndexed { idx, pt ->
            val wpMarker = Marker(map).apply {
                position = pt
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Eckpunkt #${idx + 1}"
            }
            map.overlays.add(wpMarker)
        }

        currentLocation?.let { userPt ->
            val meMarker = Marker(map).apply {
                position = userPt
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = "Mein Standort"
            }
            map.overlays.add(meMarker)
        }

        map.invalidate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Status Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Schadensradius ablaufen",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "GPS Mapping & Perimeter-Vermessung",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val (badgeText, badgeBg, badgeFg) = when {
                isSimulating -> Triple("Demo aktiv", BadgeOrangeBg, BadgeOrangeText)
                isTracking && isPaused -> Triple("Pausiert", BadgeYellowBg, BadgeYellowText)
                isTracking -> Triple("Ablaufen aktiv", BadgeGreenBg, BadgeGreenText)
                else -> Triple("Bereit", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(10.dp), color = badgeBg) {
                Text(
                    text = badgeText,
                    color = badgeFg,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Mode & GPS Toolbar
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = manualPinMode,
                onClick = { manualPinMode = !manualPinMode },
                label = { Text("Manuell tippen") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            FilterChip(
                selected = followUser,
                onClick = {
                    followUser = !followUser
                    currentLocation?.let { mapInstance?.controller?.animateTo(it) }
                },
                label = { Text("Standort folgen") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            OutlinedButton(
                enabled = !isSimulating,
                onClick = {
                    scope.launch {
                        isSimulating = true
                        isTracking = true
                        isPaused = false
                        manualPinMode = false
                        waypoints.clear()
                        Toast.makeText(
                            context,
                            "Starte Simulation: Ablaufen eines 480 m² Wildschadens...",
                            Toast.LENGTH_SHORT
                        ).show()
                        val center = currentLocation ?: GeoPoint(
                            BuildConfig.DEFAULT_LATITUDE,
                            BuildConfig.DEFAULT_LONGITUDE
                        )
                        val demoPts = PerimeterGeometry.buildRechbergDemoPolygon(
                            center.latitude,
                            center.longitude
                        )
                        mapInstance?.controller?.setZoom(18.5)
                        mapInstance?.controller?.animateTo(center)
                        for ((lat, lon) in demoPts) {
                            val gp = GeoPoint(lat, lon)
                            waypoints.add(gp)
                            delay(240L)
                        }
                        isTracking = false
                        isSimulating = false
                        Toast.makeText(
                            context,
                            "Simulation abgeschlossen! Fläche & Radius berechnet.",
                            Toast.LENGTH_SHORT
                        ).show()
                        showCompletionDialog = true
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Demo-Lauf simulieren")
            }
        }

        // Map Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        OsmCacheManager.initialize(ctx)
                        MapView(ctx).apply {
                            OsmCacheManager.configureMapView(this)
                            controller.setZoom(17.5)
                            controller.setCenter(
                                GeoPoint(BuildConfig.DEFAULT_LATITUDE, BuildConfig.DEFAULT_LONGITUDE)
                            )
                            mapInstance = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // GPS Accuracy Badge
                val accText = gpsAccuracy?.let { acc ->
                    val quality = when {
                        acc <= 6f -> "Exzellent"
                        acc <= 15f -> "Gut"
                        else -> "Schwach"
                    }
                    String.format(Locale.GERMANY, "GPS: ±%.1f m (%s)", acc, quality)
                } ?: if (manualPinMode) {
                    "Manueller Pin-Modus: Tippe auf die Karte, um Eckpunkte zu setzen"
                } else {
                    "Warte auf GPS... (oder 'Manuell tippen' / 'Demo-Lauf')"
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = accText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Live KPI Cards (Area + Radius)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Berechnete Schadensfläche",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(Locale.GERMANY, "%,.1f m²", calculationResult.areaM2),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = String.format(
                            Locale.GERMANY,
                            "(%.2f a) • Wegpunkte: %d",
                            calculationResult.areaAr,
                            calculationResult.waypointsCount
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Mittlerer Schadensradius",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (calculationResult.radiusM > 0.0) {
                            String.format(Locale.GERMANY, "Ø %.1f m", calculationResult.radiusM)
                        } else {
                            "-- m"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = String.format(
                            Locale.GERMANY,
                            "Umfang: %.1f m • Max: %.1f m",
                            calculationResult.perimeterM,
                            calculationResult.maxRadiusM
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Tracking Controls
        if (!isTracking) {
            Button(
                onClick = {
                    isTracking = true
                    isPaused = false
                    Toast.makeText(
                        context,
                        "Ablaufen gestartet! Gehe die Außenkante des Schadens ab.",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ablaufen starten (Perimeter erfassen)")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { isPaused = !isPaused },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPaused) "Weiter" else "Pause")
                }

                OutlinedButton(
                    onClick = {
                        val pt = currentLocation ?: mapInstance?.mapCenter?.let {
                            GeoPoint(it.latitude, it.longitude)
                        }
                        if (pt != null) {
                            waypoints.add(pt)
                            Toast.makeText(
                                context,
                                "Eckpunkt #${waypoints.size} erfasst",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(context, "Noch kein GPS-Fix", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Filled.AddLocationAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("+ Eckpunkt")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                enabled = waypoints.isNotEmpty(),
                onClick = {
                    if (waypoints.isNotEmpty()) {
                        waypoints.removeAt(waypoints.lastIndex)
                        Toast.makeText(context, "Letzter Punkt entfernt", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Undo, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Rückgängig")
            }

            Button(
                onClick = {
                    if (waypoints.size < 3) {
                        Toast.makeText(
                            context,
                            "Bitte mindestens 3 Wegpunkte ablaufen, um eine Fläche zu schließen.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        isTracking = false
                        isPaused = false
                        showCompletionDialog = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier.weight(1.4f)
            ) {
                Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Polygon schließen & Berechnen (${waypoints.size} Punkte)")
            }
        }
    }

    if (showCompletionDialog) {
        AlertDialog(
            onDismissRequest = { showCompletionDialog = false },
            title = {
                Text(
                    text = "Schadensradius & Fläche erfasst",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ergebnis des GPS-Perimeter-Laufs im Revier Rechberg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MetricRow(
                        label = "Vermessene Fläche:",
                        value = String.format(
                            Locale.GERMANY,
                            "%,.1f m² (%.2f a)",
                            calculationResult.areaM2,
                            calculationResult.areaAr
                        )
                    )
                    MetricRow(
                        label = "Mittlerer Schadensradius:",
                        value = String.format(Locale.GERMANY, "Ø %.1f Meter", calculationResult.radiusM)
                    )
                    MetricRow(
                        label = "Maximaler Radius:",
                        value = String.format(Locale.GERMANY, "%.1f Meter", calculationResult.maxRadiusM)
                    )
                    MetricRow(
                        label = "Abgelaufener Umfang:",
                        value = String.format(Locale.GERMANY, "%.1f m", calculationResult.perimeterM)
                    )
                    MetricRow(
                        label = "Geodaten (Zentrum):",
                        value = String.format(
                            Locale.US,
                            "%.5f, %.5f",
                            calculationResult.centerLat,
                            calculationResult.centerLon
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            viewModel.setWalkedPerimeter(calculationResult)
                            showCompletionDialog = false
                            navController.navigate("neuer_schaden")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("In neue Schadensmeldung übernehmen")
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.setWalkedPerimeter(calculationResult)
                            showCompletionDialog = false
                            navController.navigate("kalkulator")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Im Wildschaden-Kalkulator berechnen")
                    }

                    OutlinedButton(
                        onClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val protocol = buildString {
                                append("=== GPS-Messprotokoll Wildschaden Rechberg ===\n")
                                append(
                                    String.format(
                                        Locale.GERMANY,
                                        "Fläche: %,.1f m² (%.2f a)\n",
                                        calculationResult.areaM2,
                                        calculationResult.areaAr
                                    )
                                )
                                append(
                                    String.format(
                                        Locale.GERMANY,
                                        "Mittlerer Schadensradius: %.1f m\n",
                                        calculationResult.radiusM
                                    )
                                )
                                append(
                                    String.format(
                                        Locale.GERMANY,
                                        "Maximaler Radius: %.1f m\n",
                                        calculationResult.maxRadiusM
                                    )
                                )
                                append(
                                    String.format(
                                        Locale.GERMANY,
                                        "Umfang: %.1f m\n",
                                        calculationResult.perimeterM
                                    )
                                )
                                append(
                                    String.format(
                                        Locale.GERMANY,
                                        "Schwerpunkt: %.5f° N, %.5f° E\n",
                                        calculationResult.centerLat,
                                        calculationResult.centerLon
                                    )
                                )
                                append("Wegpunkte: ${calculationResult.waypointsCount} Punkte\n")
                                append(
                                    "Erfasst am: ${
                                        de.wildschaden.app.domain.DateFormats.formatDateTimeDe(System.currentTimeMillis())
                                    }"
                                )
                            }
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("Wildschaden Messprotokoll", protocol)
                            )
                            Toast.makeText(
                                context,
                                "Messprotokoll in die Zwischenablage kopiert!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Messprotokoll kopieren")
                    }

                    OutlinedButton(
                        onClick = {
                            GpxExporter.shareGpx(
                                context = context,
                                points = calculationResult.points,
                                areaM2 = calculationResult.areaM2,
                                perimeterM = calculationResult.perimeterM,
                                radiusM = calculationResult.radiusM
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GPX-Track exportieren (.gpx)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCompletionDialog = false }) {
                    Text("Schließen")
                }
            }
        )
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
    }
}
