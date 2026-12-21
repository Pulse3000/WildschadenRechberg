package de.wildschaden.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.google.android.gms.location.LocationServices
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.R
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.map.MapMarkerAnimationHelper
import de.wildschaden.app.map.MarkerImpactRippleOverlay
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.ui.components.DamageDetailDialog
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.theme.BadgeYellowBg
import de.wildschaden.app.ui.theme.BadgeYellowText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Locale

@Immutable
private data class HomeToolSpec(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector
)

@Immutable
private data class SpeciesCountItem(
    val label: String,
    val count: Int
)

@Immutable
private data class HomeDashboardStats(
    val totalCount: Int,
    val openCount: Int,
    val inProgressCount: Int,
    val doneCount: Int,
    val recentReports: List<DamageReport>,
    val speciesCounts: List<SpeciesCountItem>,
    val totalEur: Double
)

private val HomeTools: List<HomeToolSpec> = listOf(
    HomeToolSpec("GPS-Radius", "Perimeter ablaufen", "gps_tracking", Icons.AutoMirrored.Filled.DirectionsWalk),
    HomeToolSpec("Kalkulator", "Schadenssummen", "kalkulator", Icons.Filled.Calculate),
    HomeToolSpec("Pächter Kanban", "Statusverwaltung", "paechter", Icons.Filled.ViewKanban),
    HomeToolSpec("KI Assistent", "Hubertus Schadens-Chat", "assistent", Icons.AutoMirrored.Filled.Chat),
    HomeToolSpec("Checklisten", "Dokumentationshilfe", "checklisten", Icons.Filled.Checklist),
    HomeToolSpec("Sichtungen", "Wildtier-Protokoll", "sichtungen", Icons.Filled.Visibility),
    HomeToolSpec("Abschussliste", "Jagdstrecke", "abschuesse", Icons.Filled.Assessment),
    HomeToolSpec("Offline-Kacheln", "Karten-Speicher", "offline_sync", Icons.Filled.Sync)
)

private val HomeToolRows: List<List<HomeToolSpec>> = HomeTools.chunked(2)

@SuppressLint("MissingPermission")
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val reports by viewModel.allReports.collectAsStateWithLifecycle()
    val adminSettings by viewModel.adminSettings.collectAsStateWithLifecycle()

    var pinnedPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var activeMarker by remember { mutableStateOf<Marker?>(null) }
    var mapInstance by remember { mutableStateOf<MapView?>(null) }
    var selectedReportForDetail by remember { mutableStateOf<DamageReport?>(null) }
    val rippleOverlay = remember { MarkerImpactRippleOverlay() }

    val rechbergCenter = remember {
        GeoPoint(BuildConfig.DEFAULT_LATITUDE, BuildConfig.DEFAULT_LONGITUDE)
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        onDispose { rippleOverlay.stop() }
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

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (
            perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        mapInstance?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude))
                    }
                }
        }
    }

    fun dropPinOnHomeMap(map: MapView, point: GeoPoint) {
        pinnedPoint = point
        val marker = activeMarker ?: Marker(map).also {
            activeMarker = it
            map.overlays.add(it)
        }
        marker.title = "📍 Neuer Schadensort"
        marker.snippet = "Tippe unten auf 'Schaden melden'"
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
                    dropPinOnHomeMap(map, p)
                    return true
                }
                return false
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null) {
                    dropPinOnHomeMap(map, p)
                    return true
                }
                return false
            }
        }
        map.overlays.add(MapEventsOverlay(receiver))
        map.overlays.add(rippleOverlay)

        reports.forEach { report ->
            if (report.latitude != null && report.longitude != null) {
                val m = Marker(map).apply {
                    position = GeoPoint(report.latitude, report.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = "${report.animal} • ${report.type}"
                    snippet = report.location
                }
                map.overlays.add(m)
            }
        }

        pinnedPoint?.let { pt ->
            val m = Marker(map).apply {
                position = pt
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "📍 Neuer Schadensort"
            }
            activeMarker = m
            map.overlays.add(m)
        }

        map.invalidate()
    }

    // Single-pass aggregation over reports to minimize recomposition work
    val stats = remember(reports) {
        var openCount = 0
        var inProgressCount = 0
        var doneCount = 0
        var boarCount = 0
        var roeCount = 0
        var redDeerCount = 0
        var fallowBadgerCount = 0
        var totalEur = 0.0

        for (report in reports) {
            when (report.status) {
                "Neu", "Offen" -> openCount++
                "In Bearbeitung" -> inProgressCount++
                "Erledigt", "Abgeschlossen" -> doneCount++
            }
            when {
                report.animal.equals("Schwarzwild (Wildschwein)", ignoreCase = true) -> boarCount++
                report.animal.equals("Rehwild", ignoreCase = true) -> roeCount++
                report.animal.equals("Rotwild", ignoreCase = true) -> redDeerCount++
                report.animal.contains("Damwild", ignoreCase = true) ||
                    report.animal.contains("Dachs", ignoreCase = true) -> fallowBadgerCount++
            }
            report.estimatedDamage?.let { totalEur += it }
        }

        HomeDashboardStats(
            totalCount = reports.size,
            openCount = openCount,
            inProgressCount = inProgressCount,
            doneCount = doneCount,
            recentReports = reports.take(4),
            speciesCounts = listOf(
                SpeciesCountItem("Schwarzwild (Wildschwein)", boarCount),
                SpeciesCountItem("Rehwild", roeCount),
                SpeciesCountItem("Rotwild", redDeerCount),
                SpeciesCountItem("Damwild / Dachs", fallowBadgerCount)
            ),
            totalEur = totalEur
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Banner Card with Rechberg Forest & Logo
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_banner_card"),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.forest_hero_1781741451186),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x99002E21),
                                    Color(0xDD003828)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) { heading() }
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo_rechberg),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Die Wildschaden App",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Rechberg & Umgebung · Schäden erfassen & verwalten",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { navController.navigate("neuer_schaden") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("report_new_damage_btn")
                        ) {
                            Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Neuen Schaden melden", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { navController.navigate("gps_tracking") },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("GPS-Radius")
                        }
                    }
                }
            }
        }

        // 2. 2x2 KPI Summary Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeStatCard(
                emoji = "📋",
                title = "Gesamt",
                value = stats.totalCount.toString(),
                subtitle = "Schäden erfasst",
                modifier = Modifier.weight(1f)
            )
            HomeStatCard(
                emoji = "⚠️",
                title = "Offen",
                value = stats.openCount.toString(),
                subtitle = "Noch unbearbeitet",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeStatCard(
                emoji = "🔍",
                title = "In Bearbeitung",
                value = stats.inProgressCount.toString(),
                subtitle = "Wird bearbeitet",
                modifier = Modifier.weight(1f)
            )
            HomeStatCard(
                emoji = "✅",
                title = "Erledigt",
                value = stats.doneCount.toString(),
                subtitle = "Abgeschlossen",
                modifier = Modifier.weight(1f)
            )
        }

        // 3. Embedded Interactive Revierkarte Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("interactive_map_card"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Interaktive Revierkarte",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Tippe auf die Karte, um den Fundort direkt zu markieren",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { navController.navigate("karte") }) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = "Vollbild-Karte öffnen",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            OsmCacheManager.initialize(ctx)
                            MapView(ctx).apply {
                                OsmCacheManager.configureMapView(this)
                                controller.setZoom(14.2)
                                controller.setCenter(rechbergCenter)
                                mapInstance = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BadgeGreenBg,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Offline-Cache aktiv",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BadgeGreenText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp
                        ) {
                            IconButton(
                                onClick = {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        LocationServices.getFusedLocationProviderClient(context)
                                            .lastLocation
                                            .addOnSuccessListener { loc ->
                                                if (loc != null) {
                                                    mapInstance?.controller?.animateTo(
                                                        GeoPoint(loc.latitude, loc.longitude)
                                                    )
                                                }
                                            }
                                    } else {
                                        locationLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = "Meinen GPS-Standort anzeigen",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp
                        ) {
                            IconButton(
                                onClick = {
                                    mapInstance?.controller?.setZoom(14.2)
                                    mapInstance?.controller?.animateTo(rechbergCenter)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CenterFocusStrong,
                                    contentDescription = "Karte auf Revier Rechberg zentrieren",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                val currentPin = pinnedPoint
                if (currentPin != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Markierter Schadensort",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.GERMANY,
                                            "%.5f° N, %.5f° E",
                                            currentPin.latitude,
                                            currentPin.longitude
                                        ),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        pinnedPoint = null
                                        activeMarker?.let { mapInstance?.overlays?.remove(it) }
                                        activeMarker = null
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
                                    Text("Schaden melden")
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setPinnedLocation(
                                            currentPin.latitude,
                                            currentPin.longitude
                                        )
                                        navController.navigate("gps_tracking")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Radius ablaufen")
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tippe auf die Karte, um einen Pin zu setzen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { navController.navigate("karte") }) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vollbild-Karte")
                        }
                    }
                }
            }
        }

        // 4. Recent Damages Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                    Text(
                        text = "Letzte Schäden",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    TextButton(onClick = { navController.navigate("wildschaeden") }) {
                        Text("Alle anzeigen →")
                    }
                }

                if (stats.recentReports.isEmpty()) {
                    Text(
                        text = "Noch keine Schäden erfasst.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    stats.recentReports.forEachIndexed { idx, rep ->
                        if (idx > 0) HorizontalDivider()
                        HomeDamageRowItem(
                            report = rep,
                            onClick = { selectedReportForDetail = rep }
                        )
                    }
                }
            }
        }

        // 5. Damages per Species & Area Overview Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Schäden pro Wildart",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                val denom = stats.totalCount.coerceAtLeast(1)
                stats.speciesCounts.forEach { item ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = item.label, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = item.count.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (item.count.toFloat() / denom.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Gesamtschaden im Revier:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = String.format(Locale.GERMANY, "%,.0f €", stats.totalEur),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 6. Notify Hunting Lessee / Municipality Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Jagdpächter / Behörde informieren",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Hans Müller (Jagdpächter Rechberg) · ${adminSettings.coordinatorContact}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${adminSettings.coordinatorContact}")
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "Wildschadensmeldung Revier Rechberg (${stats.totalCount} erfasst)"
                            )
                        }
                        runCatching { context.startActivity(intent) }.onFailure {
                            Toast.makeText(
                                context,
                                "Benachrichtigung an Jagdpächter & Behörde versendet!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Meldung per E-Mail senden")
                }
            }
        }

        // 7. Tools Grid ("Weitere Werkzeuge")
        Text(
            text = "Weitere Werkzeuge",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )

        HomeToolRows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tool ->
                    HomeToolCard(
                        tool = tool,
                        onClick = { navController.navigate(tool.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    selectedReportForDetail?.let { active ->
        val latest = reports.find { it.id == active.id } ?: active
        DamageDetailDialog(
            report = latest,
            onDismiss = { selectedReportForDetail = null },
            onUpdateStatus = { newStatus ->
                viewModel.updateReportStatus(latest, newStatus)
            },
            onDeleteReport = {
                viewModel.deleteReport(latest.id)
                selectedReportForDetail = null
            },
            onSaveEstimates = { updated ->
                viewModel.updateReport(updated)
                selectedReportForDetail = updated
            }
        )
    }
}

@Composable
private fun HomeStatCard(
    emoji: String,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = emoji,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HomeDamageRowItem(
    report: DamageReport,
    onClick: () -> Unit
) {
    val dateStr = remember(report.timestamp) {
        de.wildschaden.app.domain.DateFormats.formatDateDe(report.timestamp)
    }
    val (bg, fg) = when (report.status) {
        "Erledigt", "Abgeschlossen" -> BadgeGreenBg to BadgeGreenText
        "In Bearbeitung" -> BadgeYellowBg to BadgeYellowText
        else -> BadgeOrangeBg to BadgeOrangeText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = "Schadensdetails öffnen", onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${report.animal} — ${report.type}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${report.location} · $dateStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(shape = RoundedCornerShape(8.dp), color = bg) {
            Text(
                text = report.status,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun HomeToolCard(
    tool: HomeToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 64.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
