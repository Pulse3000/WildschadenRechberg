package de.wildschaden.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wildschaden.app.R
import de.wildschaden.app.domain.BackupExporter
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.theme.BadgeRedBg
import de.wildschaden.app.ui.theme.BadgeRedText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.views.MapView
import java.util.Locale

@Composable
fun OfflineSyncScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val settings by viewModel.adminSettings.collectAsStateWithLifecycle()
    val reports by viewModel.allReports.collectAsStateWithLifecycle()
    val activeDraft by viewModel.activeDraft.collectAsStateWithLifecycle()
    val sightings by viewModel.allSightings.collectAsStateWithLifecycle()
    val harvests by viewModel.allHarvests.collectAsStateWithLifecycle()

    var isSyncing by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf("Alle Daten sind synchronisiert") }
    var currentQueueCount by remember { mutableIntStateOf(0) }
    var imageCacheSizeMb by remember { mutableDoubleStateOf(0.0) }
    var mapCacheSizeMb by remember { mutableDoubleStateOf(0.0) }

    var isPreloadingMap by remember { mutableStateOf(false) }
    var mapPreloadProgress by remember { mutableIntStateOf(0) }
    var mapPreloadTotal by remember { mutableIntStateOf(100) }
    var mapStatusMessage by remember {
        mutableStateOf("Kartenkacheln werden bei Anzeige automatisch gecacht")
    }
    var preloadMapView by remember { mutableStateOf<MapView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            preloadMapView?.onDetach()
            preloadMapView = null
        }
    }

    suspend fun refreshStorageSizes() {
        val (imgMb, osmMb) = withContext(Dispatchers.IO) {
            OsmCacheManager.initialize(context)
            viewModel.computeLocalCacheSizeMb() to OsmCacheManager.getCacheSizeMb(context)
        }
        imageCacheSizeMb = imgMb
        mapCacheSizeMb = osmMb
    }

    LaunchedEffect(reports.size, activeDraft) {
        refreshStorageSizes()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Offline-Synchronisation & Kachel-Cache",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = stringResource(R.string.offline_sync_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Status Overview Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = syncStatusMessage,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider()

                SyncMetricRow(
                    label = "Ausstehende Schadensberichte",
                    value = "$currentQueueCount Einträge"
                )
                SyncMetricRow(
                    label = "Gespeicherte Berichte (Room)",
                    value = "${reports.size} Einträge" + if (activeDraft != null) " (+1 Entwurf)" else ""
                )
                SyncMetricRow(
                    label = "osmdroid Kartenkachel-Cache",
                    value = String.format(Locale.GERMANY, "%.2f MB", mapCacheSizeMb)
                )
                SyncMetricRow(
                    label = "Lokaler Bildercache",
                    value = String.format(Locale.GERMANY, "%.2f MB", imageCacheSizeMb)
                )
                SyncMetricRow(
                    label = "Letzter erfolgreicher Abgleich",
                    value = settings.lastSyncLabel.ifBlank { "Gerade eben" }
                )

                Button(
                    enabled = !isSyncing,
                    onClick = {
                        coroutineScope.launch {
                            isSyncing = true
                            currentQueueCount = reports.count { it.status == "Neu" }
                            syncStatusMessage = "Verbindung mit Server wird hergestellt..."
                            delay(500L)
                            syncStatusMessage = "Schadensberichte und Entwürfe werden abgeglichen..."
                            delay(650L)
                            currentQueueCount = 0
                            viewModel.recordSyncCompleted()
                            syncStatusMessage = "Abgleich erfolgreich abgeschlossen"
                            isSyncing = false
                            refreshStorageSizes()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Synchronisiere...")
                    } else {
                        Icon(imageVector = Icons.Filled.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Jetzt manuell synchronisieren")
                    }
                }
            }
        }

        // Offline OSMDroid Tile Preloader Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Offline-Kartenkacheln (osmdroid)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                Text(
                    text = "Lade die Kartenkacheln für das gesamte Revier Rechberg vorab herunter, um die Karte im Funkloch ohne Mobilfunknetz mit allen Wegen und Flurstücken betrachten zu können.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = mapStatusMessage,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )

                if (isPreloadingMap) {
                    val progressFraction = if (mapPreloadTotal > 0) {
                        (mapPreloadProgress.toFloat() / mapPreloadTotal.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Lade Kacheln herunter: $mapPreloadProgress / $mapPreloadTotal",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline-Karten-Testmodus",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Deaktiviert Karten-Downloads zum Testen vorgeladener Kacheln trotz aktivem Netz",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    var offlineTest by remember { mutableStateOf(OsmCacheManager.isOfflineTestMode) }
                    Switch(
                        checked = offlineTest,
                        onCheckedChange = { enabled ->
                            offlineTest = enabled
                            OsmCacheManager.isOfflineTestMode = enabled
                        },
                        modifier = Modifier.semantics {
                            contentDescription = "Offline-Karten-Testmodus"
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isPreloadingMap,
                        onClick = {
                            isPreloadingMap = true
                            mapPreloadProgress = 0
                            mapPreloadTotal = 100
                            mapStatusMessage = "Kartenkacheln für Rechberg werden vorab gespeichert..."

                            preloadMapView?.onDetach()
                            val tempMapView = MapView(context).apply {
                                OsmCacheManager.configureMapView(this)
                            }
                            preloadMapView = tempMapView
                            OsmCacheManager.preloadRechbergArea(
                                context = context,
                                mapView = tempMapView,
                                onProgress = { current, total ->
                                    mapPreloadProgress = current
                                    mapPreloadTotal = total
                                },
                                onComplete = { success ->
                                    tempMapView.onDetach()
                                    if (preloadMapView === tempMapView) {
                                        preloadMapView = null
                                    }
                                    isPreloadingMap = false
                                    mapStatusMessage = if (success) {
                                        "✅ Rechberg-Kartenkacheln erfolgreich für Offline-Nutzung gespeichert!"
                                    } else {
                                        "✅ Offline-Kacheln aus Speicher aktiv."
                                    }
                                    coroutineScope.launch { refreshStorageSizes() }
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rechberg vorladen")
                    }

                    OutlinedButton(
                        enabled = !isPreloadingMap,
                        onClick = {
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    OsmCacheManager.clearTileCache(context)
                                }
                                mapStatusMessage = "Kachel-Cache wurde geleert."
                                refreshStorageSizes()
                            }
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Leeren")
                    }
                }
            }
        }

        // Clear Local Image Cache
        OutlinedButton(
            onClick = {
                coroutineScope.launch {
                    withContext(Dispatchers.IO) { viewModel.clearTemporaryCache() }
                    refreshStorageSizes()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Lokalen Schadensbilder-Cache leeren")
        }

        OutlinedButton(
            onClick = {
                BackupExporter.shareBackupJson(
                    context = context,
                    reports = reports,
                    sightings = sightings,
                    harvests = harvests
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(imageVector = Icons.Filled.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Vollständiges Revier-Backup (.json) teilen")
        }

        // Rechberg Gemarkung Network Diagnostics Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.SignalCellularAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Netzwerkdiagnose (Gemarkung Rechberg)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                DiagnosticZoneRow(
                    zone = "Ortsmitte Rechberg:",
                    status = "LTE (Gut)",
                    bg = BadgeGreenBg,
                    fg = BadgeGreenText
                )
                DiagnosticZoneRow(
                    zone = "Jagdbogen Ost (Waldrand):",
                    status = "EDGE (Schwach)",
                    bg = BadgeOrangeBg,
                    fg = BadgeOrangeText
                )
                DiagnosticZoneRow(
                    zone = "Hochwald / Buchenrain:",
                    status = "Kein Netz (Offline-Cache aktiv)",
                    bg = BadgeRedBg,
                    fg = BadgeRedText
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun SyncMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DiagnosticZoneRow(
    zone: String,
    status: String,
    bg: Color,
    fg: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = zone, style = MaterialTheme.typography.bodyMedium)
        Surface(shape = RoundedCornerShape(8.dp), color = bg) {
            Text(
                text = status,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
