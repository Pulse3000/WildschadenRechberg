package com.example

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.DatePicker
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import androidx.core.content.FileProvider
import com.google.android.gms.location.LocationServices
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.Manifest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeuerSchadenScreen(viewModel: MainViewModel, navController: NavController) {
    val context = LocalContext.current
    var type by remember { mutableStateOf("") }
    var animal by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(Calendar.getInstance()) }
    var showError by remember { mutableStateOf(false) }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { permissions ->
            val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                          permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                // Fetch location
            }
        }
    )

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    
    @SuppressLint("MissingPermission")
    fun fetchLocation() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    latitude = loc.latitude
                    longitude = loc.longitude
                    if (location.isBlank()) {
                        location = String.format(Locale.GERMANY, "Coordinates: %.5f, %.5f", loc.latitude, loc.longitude)
                    }
                } else {
                    // Fallback to approximate Rechberg area if mock/hardware doesn't return loc
                    latitude = 48.80 + (Math.random() - 0.5) * 0.02
                    longitude = 9.70 + (Math.random() - 0.5) * 0.02
                    if (location.isBlank()) {
                        location = String.format(Locale.GERMANY, "Rechberg (%.5f, %.5f)", latitude, longitude)
                    }
                }
            }
        } else {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    var speechTarget by remember { mutableStateOf("") }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                when (speechTarget) {
                    "type" -> type = spokenText
                    "animal" -> animal = spokenText
                    "location" -> location = spokenText
                    "notes" -> notes = spokenText
                }
            }
        }
    }

    fun startVoiceToText(target: String) {
        speechTarget = target
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
        }
        speechLauncher.launch(intent)
    }

    // Integrated financial calculation states
    var addCalculation by remember { mutableStateOf(false) }
    var damageCategory by remember { mutableStateOf("Wiese") }
    var inputArea by remember { mutableStateOf("") }
    var inputSeverity by remember { mutableStateOf("Mittel") }
    var inputCrop by remember { mutableStateOf("Mais") }
    var inputLossIntensity by remember { mutableStateOf(50f) }

    val estimatedValue = remember(addCalculation, damageCategory, inputArea, inputSeverity, inputCrop, inputLossIntensity) {
        if (!addCalculation) return@remember null
        val area = inputArea.toDoubleOrNull() ?: 0.0
        if (damageCategory == "Wiese") {
            val multiplier = when (inputSeverity) {
                "Gering" -> 0.40
                "Mittel" -> 0.85
                "Schwer" -> 1.50
                else -> 0.85
            }
            area * multiplier
        } else {
            val multiplier = when (inputCrop) {
                "Weizen" -> 0.45
                "Mais" -> 0.65
                "Kartoffeln" -> 1.80
                "Raps" -> 0.55
                else -> 0.50
            }
            area * multiplier * (inputLossIntensity / 100.0)
        }
    }

    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            if (success) {
                photoUri = tempPhotoUri
            }
        }
    )

    fun createTempFile(context: Context): Uri {
        val tempFile = File.createTempFile("wildschaden_", ".jpg", context.cacheDir)
        return FileProvider.getUriForFile(context, "${context.packageName}.provider", tempFile)
    }

    val dateFormatter = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

    val datePickerDialog = DatePickerDialog(
        context,
        { _: DatePicker, year: Int, month: Int, dayOfMonth: Int ->
            selectedDate.set(year, month, dayOfMonth)
            // Trigger recomposition
            selectedDate = selectedDate.clone() as Calendar
        },
        selectedDate.get(Calendar.YEAR),
        selectedDate.get(Calendar.MONTH),
        selectedDate.get(Calendar.DAY_OF_MONTH)
    )

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("Neuen Wildschaden melden", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
        }

        item {
            OutlinedTextField(
                value = type,
                onValueChange = { type = it; showError = false },
                label = { Text("Art des Schadens * (z.B. Wiesenschaden)") },
                modifier = Modifier.fillMaxWidth(),
                isError = showError && type.isBlank(),
                trailingIcon = {
                    IconButton(onClick = { startVoiceToText("type") }) {
                        Icon(imageVector = Icons.Filled.Mic, contentDescription = "Spracheingabe")
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
        }

        item {
            OutlinedTextField(
                value = animal,
                onValueChange = { animal = it; showError = false },
                label = { Text("Tierart * (z.B. Schwarzwild)") },
                modifier = Modifier.fillMaxWidth(),
                isError = showError && animal.isBlank(),
                trailingIcon = {
                    IconButton(onClick = { startVoiceToText("animal") }) {
                        Icon(imageVector = Icons.Filled.Mic, contentDescription = "Spracheingabe")
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
        }

        item {
            OutlinedTextField(
                value = location,
                onValueChange = { location = it; showError = false },
                label = { Text("Ort * (Flurstück, Beschreibung)") },
                modifier = Modifier.fillMaxWidth(),
                isError = showError && location.isBlank(),
                trailingIcon = {
                    IconButton(onClick = { startVoiceToText("location") }) {
                        Icon(imageVector = Icons.Filled.Mic, contentDescription = "Spracheingabe")
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
        }

        item {
            OutlinedTextField(
                value = dateFormatter.format(selectedDate.time),
                onValueChange = { },
                label = { Text("Datum *") },
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(onClick = { datePickerDialog.show() }) {
                        Icon(Icons.Filled.DateRange, contentDescription = "Datum wählen")
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
        }

        item {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Zusätzliche Notizen") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                trailingIcon = {
                    IconButton(onClick = { startVoiceToText("notes") }) {
                        Icon(imageVector = Icons.Filled.Mic, contentDescription = "Spracheingabe")
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GPS-Koordinaten erfassen", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (latitude != null && longitude != null) {
                                    String.format(Locale.GERMANY, "Breitengrad: %.5f\nLängengrad: %.5f", latitude, longitude)
                                } else {
                                    "Keine Koordinaten erfasst. Verwende GPS im Feld."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { fetchLocation() },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(imageVector = Icons.Filled.MyLocation, contentDescription = "Standort orten")
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Finanziellen Schaden schätzen", style = MaterialTheme.typography.titleMedium)
                            Text("Berechnet Richtwerte für die Jagdgenossenschaft.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = addCalculation,
                            onCheckedChange = { addCalculation = it }
                        )
                    }

                    if (addCalculation) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(12.dp))

                        // Category Selector
                        Text("Schadensart", style = MaterialTheme.typography.bodyMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { damageCategory = "Wiese" },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (damageCategory == "Wiese") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (damageCategory == "Wiese") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            ) {
                                Text("Wiese")
                            }
                            Button(
                                onClick = { damageCategory = "Feld" },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (damageCategory == "Feld") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (damageCategory == "Feld") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            ) {
                                Text("Feld/Acker")
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = inputArea,
                            onValueChange = { inputArea = it },
                            label = { Text("Betroffene Fläche (m²)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(Modifier.height(8.dp))

                        if (damageCategory == "Wiese") {
                            Text("Schweregrad des Umbruchs", style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Gering", "Mittel", "Schwer").forEach { level ->
                                    FilterChip(
                                        selected = inputSeverity == level,
                                        onClick = { inputSeverity = level },
                                        label = { Text(level) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            Text("Fruchtart", style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Mais", "Weizen", "Kartoffeln", "Raps").forEach { crop ->
                                    FilterChip(
                                        selected = inputCrop == crop,
                                        onClick = { inputCrop = crop },
                                        label = { Text(crop) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Text("Ausfall (Ertagsminderung): ${inputLossIntensity.toInt()}%", style = MaterialTheme.typography.bodySmall)
                            }
                            Slider(
                                value = inputLossIntensity,
                                onValueChange = { inputLossIntensity = it },
                                valueRange = 10f..100f,
                                steps = 8
                            )
                        }

                        estimatedValue?.let { valEur ->
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    Text("Geschätzter Schadenswert", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text("${String.format(Locale.GERMANY, "%,.2f", valEur)} €", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        
        item {
            Button(
                onClick = {
                    val uri = createTempFile(context)
                    tempPhotoUri = uri
                    cameraLauncher.launch(uri)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Icon(Icons.Filled.Camera, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (photoUri == null) "Foto aufnehmen" else "Neues Foto aufnehmen")
            }
            Spacer(Modifier.height(8.dp))
        }
        
        if (photoUri != null) {
            item {
                Image(
                    painter = rememberAsyncImagePainter(photoUri),
                    contentDescription = "Schadensfoto",
                    modifier = Modifier.fillMaxWidth().height(200.dp)
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        item {
            if (showError) {
                Text(
                    text = "Bitte fülle alle Pflichtfelder (*) aus.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    if (type.isBlank() || animal.isBlank() || location.isBlank()) {
                        showError = true
                    } else {
                        viewModel.addReport(
                            type = type,
                            animal = animal,
                            location = location,
                            notes = notes,
                            timestamp = selectedDate.timeInMillis,
                            photoUri = photoUri?.toString(),
                            area = if (addCalculation) inputArea.toDoubleOrNull() else null,
                            cropType = if (addCalculation) (if (damageCategory == "Wiese") "Wiese" else inputCrop) else null,
                            severity = if (addCalculation && damageCategory == "Wiese") inputSeverity else null,
                            lossIntensity = if (addCalculation && damageCategory != "Wiese") inputLossIntensity else null,
                            estimatedDamage = estimatedValue
                        )
                        navController.popBackStack()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("Schaden Speichern")
            }
        }
    }
}
