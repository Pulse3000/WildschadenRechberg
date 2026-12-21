package de.wildschaden.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import com.google.android.gms.location.LocationServices
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.data.local.DamageReportDraft
import de.wildschaden.app.data.local.WildlifeCatalog
import de.wildschaden.app.data.remote.WildlifeAnalysisResult
import de.wildschaden.app.data.remote.WildlifeDamageAnalyzer
import de.wildschaden.app.domain.DamageCalculator
import de.wildschaden.app.domain.RegionalMarketConstants
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.ui.components.CameraXDirectCaptureCard
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MissingPermission")
@Composable
fun NeuerSchadenScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val savedDraft by viewModel.activeDraft.collectAsStateWithLifecycle()
    val pinnedCoord by viewModel.pinnedLocationForNewReport.collectAsStateWithLifecycle()
    val walkedResult by viewModel.walkedPerimeterResult.collectAsStateWithLifecycle()

    var draftDismissed by remember { mutableStateOf(false) }

    var animal by remember { mutableStateOf(WildlifeCatalog.WILDLIFE_SPECIES.first()) }
    var type by remember { mutableStateOf(WildlifeCatalog.DAMAGE_TYPES.first()) }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var showMapPicker by remember { mutableStateOf(false) }

    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var showCameraXViewfinder by remember { mutableStateOf(false) }
    var isAnalyzingPhoto by remember { mutableStateOf(false) }
    var aiAnalysisResult by remember { mutableStateOf<WildlifeAnalysisResult?>(null) }

    var addCalculation by remember { mutableStateOf(true) }
    var damageCategory by remember { mutableStateOf("Wiese") } // "Wiese" or "Acker"
    var inputArea by remember { mutableStateOf("250") }
    var inputSeverity by remember { mutableStateOf("Mittel") }
    var inputCrop by remember { mutableStateOf("Mais") }
    var inputLossIntensity by remember { mutableFloatStateOf(50f) }

    var animalDropdownExpanded by remember { mutableStateOf(false) }
    var typeDropdownExpanded by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    var showSuccessAnimation by remember { mutableStateOf(false) }
    var speechTarget by remember { mutableStateOf("notes") }

    fun runAiAnalysisOnPhoto(uri: Uri) {
        scope.launch {
            isAnalyzingPhoto = true
            val result = WildlifeDamageAnalyzer.analyzeDamagePhoto(context, uri)
            aiAnalysisResult = result
            isAnalyzingPhoto = false

            if (result.animal in WildlifeCatalog.WILDLIFE_SPECIES) {
                animal = result.animal
            }
            if (result.damageType in WildlifeCatalog.DAMAGE_TYPES) {
                type = result.damageType
            }
            inputSeverity = result.severity
            damageCategory = if (result.damageType.contains("Wiesen", ignoreCase = true)) {
                "Wiese"
            } else {
                "Acker"
            }
            Toast.makeText(
                context,
                "✨ KI-Erkennung: ${result.animal} • Schweregrad: ${result.severity}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Apply pinned coordinate from HomeScreen / MapScreen
    LaunchedEffect(pinnedCoord) {
        pinnedCoord?.let { (lat, lon) ->
            latitude = lat
            longitude = lon
            if (location.isBlank()) {
                location = String.format(Locale.US, "Rechberg (%.5f, %.5f)", lat, lon)
            }
        }
    }

    // Apply walked GPS perimeter measurement from SchadensradiusTrackerScreen
    LaunchedEffect(walkedResult) {
        walkedResult?.let { res ->
            latitude = res.centerLat
            longitude = res.centerLon
            addCalculation = true
            inputArea = String.format(Locale.US, "%.1f", res.areaM2)
            if (location.isBlank()) {
                location = String.format(
                    Locale.US,
                    "GPS-Perimeter: %.5f, %.5f (Rechberg)",
                    res.centerLat,
                    res.centerLon
                )
            }
            val gpsTag = String.format(
                Locale.GERMANY,
                "[GPS-Vermessung: Fläche %,.1f m² | Ø Radius %.1f m | Max-Radius %.1f m | Umfang %.1f m | %d Wegpunkte]",
                res.areaM2,
                res.radiusM,
                res.maxRadiusM,
                res.perimeterM,
                res.waypointsCount
            )
            if (!notes.contains("[GPS-Vermessung")) {
                notes = if (notes.isBlank()) gpsTag else "$notes\n$gpsTag"
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            photoUri = uri
            showCameraXViewfinder = false
            runAiAnalysisOnPhoto(uri)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val text = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!text.isNullOrBlank()) {
                if (speechTarget == "location") {
                    location = text
                } else {
                    notes = if (notes.isBlank()) text else "$notes $text"
                }
            }
        }
    }

    fun fetchCurrentGps() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                latitude = loc.latitude
                longitude = loc.longitude
                if (location.isBlank()) {
                    location = String.format(
                        Locale.US,
                        "Koordinaten: %.5f, %.5f (Rechberg)",
                        loc.latitude,
                        loc.longitude
                    )
                }
                Toast.makeText(context, "GPS-Koordinaten erfolgreich erfasst!", Toast.LENGTH_SHORT).show()
            } else {
                latitude = BuildConfig.DEFAULT_LATITUDE
                longitude = BuildConfig.DEFAULT_LONGITUDE
                if (location.isBlank()) {
                    location = String.format(
                        Locale.US,
                        "Rechberg (%.5f, %.5f)",
                        BuildConfig.DEFAULT_LATITUDE,
                        BuildConfig.DEFAULT_LONGITUDE
                    )
                }
            }
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (
            perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            fetchCurrentGps()
        }
    }

    val parsedArea = inputArea.replace(',', '.').toDoubleOrNull() ?: 0.0
    val activeCrop = if (damageCategory == "Wiese") "Gras / Wiese" else inputCrop
    val estimatedValue = remember(addCalculation, damageCategory, parsedArea, inputSeverity, inputCrop, inputLossIntensity) {
        if (!addCalculation) {
            null
        } else {
            DamageCalculator.calculateEstimatedLoss(
                cropType = activeCrop,
                areaSqm = parsedArea,
                intensityPercent = inputLossIntensity,
                grassSeverity = inputSeverity
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Column {
            Text(
                text = "Neuen Wildschaden melden",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Erfasse Schadensart, Tierart und Fundort für Jagdpächter und Gemeinde",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Draft Restore Banner
        val draft = savedDraft
        if (draft != null && !draftDismissed) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("draft_restore_banner"),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Gespeicherter Entwurf vorhanden",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Du hast einen unvollständigen Bericht (Tier: ${draft.animal.ifBlank { "Unbekannt" }}, Ort: ${draft.location.ifBlank { "k.A." }}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (draft.animal.isNotBlank()) animal = draft.animal
                                if (draft.type.isNotBlank()) type = draft.type
                                location = draft.location
                                notes = draft.notes
                                selectedDateMillis = draft.dateMillis
                                photoUri = draft.photoUri?.let { Uri.parse(it) }
                                latitude = draft.latitude
                                longitude = draft.longitude
                                addCalculation = draft.addCalculation
                                damageCategory = draft.damageCategory
                                draft.area?.let { inputArea = it.toString() }
                                draft.severity?.let { inputSeverity = it }
                                draft.cropType?.let {
                                    if (it in RegionalMarketConstants.FIELD_CROPS) inputCrop = it
                                }
                                draft.lossIntensity?.let { inputLossIntensity = it }
                                draftDismissed = true
                                Toast.makeText(
                                    context,
                                    "Entwurf aus lokaler Room-Datenbank geladen.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            Text("Entwurf laden")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.clearDraft()
                                draftDismissed = true
                            }
                        ) {
                            Text("Verwerfen")
                        }
                    }
                }
            }
        }

        // SECTION 1: CameraX & Automatic Gemini AI Photo Recognition
        SectionCard(
            title = "1. Kamera & Automatische KI-Erkennung",
            subtitle = "Schadensfoto direkt per CameraX aufnehmen: Gemini KI erkennt Tierart & Schweregrad automatisch"
        ) {
            if (showCameraXViewfinder) {
                CameraXDirectCaptureCard(
                    onPhotoCaptured = { uri ->
                        photoUri = uri
                        showCameraXViewfinder = false
                        runAiAnalysisOnPhoto(uri)
                    },
                    onDismiss = { showCameraXViewfinder = false }
                )
            } else if (photoUri != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column {
                        Image(
                            painter = rememberAsyncImagePainter(model = photoUri),
                            contentDescription = "Schadensfoto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showCameraXViewfinder = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("retake_camerax_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Neues Foto (CameraX)")
                            }
                            OutlinedButton(
                                onClick = { photoUri?.let { runAiAnalysisOnPhoto(it) } },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Foto mit KI erneut analysieren",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    photoUri = null
                                    aiAnalysisResult = null
                                },
                                modifier = Modifier.testTag("remove_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Foto entfernen",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showCameraXViewfinder = true },
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("camera_capture_button")
                    ) {
                        Icon(imageVector = Icons.Filled.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CameraX Live-Sucher")
                    }
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("gallery_picker_button")
                    ) {
                        Icon(imageVector = Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galerie")
                    }
                }
            }

            if (isAnalyzingPhoto) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Polite
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Gemini KI analysiert Wildschaden...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Erkenne Tierart, Fraß-/Umbruchmuster & Schweregrad",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            aiAnalysisResult?.let { ai ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_analysis_result_card")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    colors = CardDefaults.cardColors(
                        containerColor = if (ai.isFromCloudAi) BadgeGreenBg else BadgeOrangeBg
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (ai.isFromCloudAi) BadgeGreenText else BadgeOrangeText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "KI-Erkennungsergebnis",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ai.isFromCloudAi) BadgeGreenText else BadgeOrangeText
                                )
                            }
                            Text(
                                text = "Konfidenz: ${ai.confidence}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (ai.isFromCloudAi) BadgeGreenText else BadgeOrangeText
                            )
                        }
                        Text(
                            text = "Erkannte Tierart: ${ai.animal} • Schweregrad: ${ai.severity}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = ai.explanation,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // SECTION 2: Species, Damage Type & Description
        SectionCard(title = "2. Kategorisierung & Beschreibung") {
            ExposedDropdownMenuBox(
                expanded = animalDropdownExpanded,
                onExpandedChange = { animalDropdownExpanded = !animalDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = animal,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tierart / Verursacher *") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = animalDropdownExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("animal_selector")
                )
                ExposedDropdownMenu(
                    expanded = animalDropdownExpanded,
                    onDismissRequest = { animalDropdownExpanded = false }
                ) {
                    WildlifeCatalog.WILDLIFE_SPECIES.forEach { sp ->
                        DropdownMenuItem(
                            text = { Text(sp) },
                            onClick = {
                                animal = sp
                                animalDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = typeDropdownExpanded,
                onExpandedChange = { typeDropdownExpanded = !typeDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = type,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kategorie / Schadensart *") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeDropdownExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("damage_type_selector")
                )
                ExposedDropdownMenu(
                    expanded = typeDropdownExpanded,
                    onDismissRequest = { typeDropdownExpanded = false }
                ) {
                    WildlifeCatalog.DAMAGE_TYPES.forEach { dt ->
                        DropdownMenuItem(
                            text = { Text(dt) },
                            onClick = {
                                type = dt
                                typeDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Detaillierte Schadensbeschreibung") },
                placeholder = {
                    Text("Beschreibe Spuren, Fährten, sichtbare Umbrüche, Tiefe der Schäden...")
                },
                minLines = 3,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            speechTarget = "notes"
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                            }
                            runCatching { speechLauncher.launch(intent) }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Spracheingabe Notizen"
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("description_input")
            )
        }

        // SECTION 3: Location, GPS Perimeter & Offline Map Pin
        SectionCard(
            title = "3. Ort & Geodaten (Offline-Karte aktiv)",
            subtitle = "Offline-Kachelcache aktiv • Tippe für Pin-Verschiebung"
        ) {
            OutlinedTextField(
                value = location,
                onValueChange = {
                    location = it
                    showError = false
                },
                isError = showError && location.isBlank(),
                label = { Text("Flurstück / Ortsbezeichnung *") },
                placeholder = { Text("z.B. Rechberg Gewann Buchenrain") },
                trailingIcon = {
                    Row {
                        IconButton(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    fetchCurrentGps()
                                } else {
                                    locationPermLauncher.launch(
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
                                contentDescription = "GPS-Standort abrufen",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                speechTarget = "location"
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                    )
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                                }
                                runCatching { speechLauncher.launch(intent) }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Spracheingabe Ort"
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_input")
            )

            Text(
                text = if (latitude != null && longitude != null) {
                    String.format(Locale.GERMANY, "Pin: %.5f° N, %.5f° E", latitude, longitude)
                } else {
                    "Kein Pin auf Karte markiert"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showMapPicker = !showMapPicker },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showMapPicker) "Karte schließen" else "Pin auf Offline-Karte anpassen")
                }

                OutlinedButton(
                    onClick = { navController.navigate("gps_tracking") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Radius ablaufen")
                }
            }

            if (showMapPicker) {
                val lifecycleOwner = LocalLifecycleOwner.current
                var pickerMapView by remember { mutableStateOf<MapView?>(null) }
                val pickerMarker = remember(pickerMapView) {
                    val map = pickerMapView ?: return@remember null
                    val receiver = object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                latitude = p.latitude
                                longitude = p.longitude
                                if (location.isBlank()) {
                                    location = String.format(
                                        Locale.US,
                                        "Rechberg (%.5f, %.5f)",
                                        p.latitude,
                                        p.longitude
                                    )
                                }
                                return true
                            }
                            return false
                        }

                        override fun longPressHelper(p: GeoPoint?): Boolean = false
                    }
                    map.overlays.clear()
                    map.overlays.add(MapEventsOverlay(receiver))
                    Marker(map).apply {
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = "Fundort"
                    }
                }

                DisposableEffect(lifecycleOwner, pickerMapView) {
                    val map = pickerMapView ?: return@DisposableEffect onDispose {}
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

                LaunchedEffect(pickerMapView, pickerMarker, latitude, longitude) {
                    val map = pickerMapView ?: return@LaunchedEffect
                    val marker = pickerMarker ?: return@LaunchedEffect
                    val lat = latitude
                    val lon = longitude
                    if (lat != null && lon != null) {
                        marker.position = GeoPoint(lat, lon)
                        if (!map.overlays.contains(marker)) {
                            map.overlays.add(marker)
                        }
                    } else {
                        map.overlays.remove(marker)
                    }
                    map.invalidate()
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            OsmCacheManager.initialize(ctx)
                            MapView(ctx).apply {
                                OsmCacheManager.configureMapView(this)
                                val start = GeoPoint(
                                    latitude ?: BuildConfig.DEFAULT_LATITUDE,
                                    longitude ?: BuildConfig.DEFAULT_LONGITUDE
                                )
                                controller.setZoom(16.0)
                                controller.setCenter(start)
                                pickerMapView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Date Picker Button
            val formattedDate = remember(selectedDateMillis) {
                de.wildschaden.app.domain.DateFormats.formatDateDe(selectedDateMillis)
            }
            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            val picked = Calendar.getInstance().apply {
                                set(year, month, day)
                            }
                            selectedDateMillis = picked.timeInMillis
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = "Feststellungsdatum wählen, aktuell $formattedDate"
                    }
            ) {
                Icon(imageVector = Icons.Filled.CalendarMonth, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Feststellungsdatum *: $formattedDate")
            }
        }

        // SECTION 4: Financial Damage Estimation
        SectionCard(
            title = "4. Schadensschätzung & Berechnung",
            subtitle = "Richtwerte für Wiederherstellung nach BJagdG"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kostenschätzung beifügen",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = addCalculation,
                    onCheckedChange = { addCalculation = it },
                    modifier = Modifier
                        .testTag("calculation_switch")
                        .semantics { contentDescription = "Kostenschätzung beifügen" }
                )
            }

            if (addCalculation) {
                walkedResult?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GPS-Schadensradius übernommen",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = String.format(
                                        Locale.GERMANY,
                                        "Fläche: %,.1f m² • Ø Radius: %.1f m • Umfang: %.1f m",
                                        res.areaM2,
                                        res.radiusM,
                                        res.perimeterM
                                    ),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(onClick = { viewModel.clearWalkedPerimeter() }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Übernommenen GPS-Radius entfernen"
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = damageCategory == "Wiese",
                        onClick = { damageCategory = "Wiese" },
                        label = { Text("Grünland / Wiese") }
                    )
                    FilterChip(
                        selected = damageCategory == "Acker",
                        onClick = { damageCategory = "Acker" },
                        label = { Text("Ackerbau / Frucht") }
                    )
                }

                OutlinedTextField(
                    value = inputArea,
                    onValueChange = { inputArea = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text("Geschädigte Fläche (m²)") },
                    placeholder = { Text("z.B. 250") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (damageCategory == "Wiese") {
                    Text(
                        text = "Schweregrad des Umbruchs",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RegionalMarketConstants.GRASS_SEVERITIES.forEach { sev ->
                            FilterChip(
                                selected = inputSeverity == sev,
                                onClick = { inputSeverity = sev },
                                label = { Text(sev) }
                            )
                        }
                    }
                } else {
                    var cropExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = cropExpanded,
                        onExpandedChange = { cropExpanded = !cropExpanded }
                    ) {
                        OutlinedTextField(
                            value = inputCrop,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kulturart") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = cropExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = cropExpanded,
                            onDismissRequest = { cropExpanded = false }
                        ) {
                            RegionalMarketConstants.FIELD_CROPS.forEach { crop ->
                                DropdownMenuItem(
                                    text = { Text(crop) },
                                    onClick = {
                                        inputCrop = crop
                                        cropExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = "Ertragsminderung: ${inputLossIntensity.toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = inputLossIntensity,
                        onValueChange = { inputLossIntensity = it },
                        valueRange = 10f..100f,
                        steps = 8,
                        modifier = Modifier.semantics {
                            contentDescription = "Ertragsminderung ${inputLossIntensity.toInt()} Prozent"
                        }
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Polite
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Geschätzter Wiederherstellungswert",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.GERMANY, "%,.2f €", estimatedValue ?: 0.0),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (showError) {
            Text(
                text = "Bitte fülle alle Pflichtfelder (*) aus (Tierart, Schadensart, Ort).",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        // Action Bar: Save Draft & Submit Report
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val draftToSave = DamageReportDraft(
                        id = 1,
                        updatedAt = System.currentTimeMillis(),
                        type = type,
                        animal = animal,
                        location = location,
                        notes = notes,
                        dateMillis = selectedDateMillis,
                        photoUri = photoUri?.toString(),
                        area = if (addCalculation) parsedArea else null,
                        cropType = if (addCalculation) activeCrop else null,
                        severity = if (addCalculation) inputSeverity else null,
                        lossIntensity = if (addCalculation && damageCategory == "Acker") inputLossIntensity else null,
                        estimatedDamage = estimatedValue,
                        latitude = latitude,
                        longitude = longitude,
                        addCalculation = addCalculation,
                        damageCategory = damageCategory
                    )
                    viewModel.saveDraft(draftToSave)
                    Toast.makeText(
                        context,
                        "Entwurf lokal in der Room-Datenbank gespeichert!",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("save_draft_button")
            ) {
                Icon(imageVector = Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Entwurf")
            }

            Button(
                onClick = {
                    if (animal.isBlank() || type.isBlank() || location.isBlank()) {
                        showError = true
                    } else {
                        showError = false
                        viewModel.addReport(
                            type = type,
                            animal = animal,
                            location = location,
                            notes = notes,
                            timestamp = selectedDateMillis,
                            photoUri = photoUri?.toString(),
                            area = if (addCalculation) parsedArea else null,
                            cropType = if (addCalculation) activeCrop else null,
                            severity = if (addCalculation) inputSeverity else aiAnalysisResult?.severity,
                            lossIntensity = if (addCalculation && damageCategory == "Acker") inputLossIntensity else null,
                            estimatedDamage = estimatedValue,
                            latitude = latitude,
                            longitude = longitude
                        )
                        showSuccessAnimation = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1.5f)
                    .heightIn(min = 48.dp)
                    .testTag("submit_report_button")
            ) {
                Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Schaden melden")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showSuccessAnimation) {
        SuccessFeedbackDialog(
            animal = animal,
            type = type,
            location = location,
            estimatedValue = estimatedValue,
            onDismiss = {
                showSuccessAnimation = false
                navController.navigate("home") {
                    popUpTo("home") { inclusive = false }
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun SuccessFeedbackDialog(
    animal: String,
    type: String,
    location: String,
    estimatedValue: Double?,
    onDismiss: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulseScaleState = transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("success_animation_dialog"),
        icon = {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        val s = pulseScaleState.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(BadgeGreenBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Meldung erfolgreich gespeichert",
                    tint = BadgeGreenText,
                    modifier = Modifier.size(38.dp)
                )
            }
        },
        title = {
            Text(
                text = "Meldung erfolgreich erfasst!",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Der Schadensbericht wurde in der lokalen Datenbank gespeichert und die Revierpächter in Kenntnis gesetzt.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Art: $animal • $type",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Ort: $location",
                    style = MaterialTheme.typography.bodySmall
                )
                estimatedValue?.let { est ->
                    Text(
                        text = String.format(Locale.GERMANY, "Schätzwert: %,.2f €", est),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fertig", fontWeight = FontWeight.Bold)
            }
        }
    )
}
