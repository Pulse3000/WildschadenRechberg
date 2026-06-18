package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.db.DamageReport
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DamageDetailModal(
    report: DamageReport,
    onDismiss: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onDeleteReport: () -> Unit,
    onSaveEstimates: (DamageReport) -> Unit
) {
    var showLightbox by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    // Interactive calculator editing states
    var localArea by remember(report.id) { mutableStateOf(report.area?.toInt()?.toString() ?: "100") }
    var localCategory by remember(report.id) { mutableStateOf(if (report.cropType == "Wiese" || report.severity != null) "Wiese" else "Feld") }
    var localSeverity by remember(report.id) { mutableStateOf(report.severity ?: "Mittel") }
    var localCrop by remember(report.id) { mutableStateOf(if (report.cropType != "Wiese") (report.cropType ?: "Mais") else "Mais") }
    var localIntensity by remember(report.id) { mutableStateOf(report.lossIntensity ?: 50f) }

    val formattedDate = remember(report.timestamp) {
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(Date(report.timestamp))
    }

    // Dynamic calculator integration within the detail modal
    val calculatedEstimate = remember(localArea, localCategory, localSeverity, localCrop, localIntensity) {
        val area = localArea.toDoubleOrNull() ?: 0.0
        if (localCategory == "Wiese") {
            val price = when (localSeverity) {
                "Gering" -> 0.40
                "Mittel" -> 0.85
                "Schwer" -> 1.50
                else -> 0.85
            }
            area * price
        } else {
            val price = when (localCrop) {
                "Mais" -> RegionalMarketConstants.MAIZE
                "Kartoffeln" -> RegionalMarketConstants.POTATO
                "Weizen" -> RegionalMarketConstants.WHEAT
                "Raps" -> RegionalMarketConstants.RAPE
                "Gerste" -> RegionalMarketConstants.BARLEY
                "Zuckerrüben" -> RegionalMarketConstants.BEET
                else -> 0.50
            }
            area * price * (localIntensity / 100.0)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("damage_detail_modal_surface"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Modal Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("modal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Schließen",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Schadensdetails",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDeleteReport,
                        modifier = Modifier.testTag("modal_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Meldung löschen",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                HorizontalDivider()

                // Content Section
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Title Header Card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.type,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Gemeldet am $formattedDate Uhr",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Interactive Status Picker Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Bearbeitungsstatus",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Neu", "In Bearbeitung", "Erledigt").forEach { statusLabel ->
                                    val isSelected = report.status == statusLabel
                                    Button(
                                        onClick = { onUpdateStatus(statusLabel) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("status_btn_$statusLabel"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                                    ) {
                                        Text(text = statusLabel, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    // Environmental Weather Conditions Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Umwelt- und Live-Wetterdaten",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val temp = report.weatherTemperature ?: 16.5
                                val desc = report.weatherDescription ?: "Heiter"
                                Text(
                                    text = String.format(Locale.GERMANY, "Temperatur: %.1f °C | Wetter: %s", temp, desc),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    // Core Details Metadata Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Meldungs-Zusammenfassung",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            HorizontalDivider()

                            Row {
                                Text("Verursacher-Wild: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(130.dp))
                                Text(text = report.animal, fontWeight = FontWeight.Bold)
                            }
                            Row {
                                Text("Flurstück/Lage: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(130.dp))
                                Text(text = report.location)
                            }

                            if (report.followUpCount > 0) {
                                Row {
                                    Text("Begutachtungen: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(130.dp))
                                    Text(text = "${report.followUpCount} Mal erhoben", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (report.notes.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Ergänzende Notizen:", fontWeight = FontWeight.SemiBold)
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = report.notes,
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    // MAP PREVIEW WITH THE LOCATION PIN
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Map,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Interaktiver Lageplan (Rechberg)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .testTag("topological_map_preview"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Draw high-fidelity topographic representation
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val gridColor = Color(0x2294A3B8)
                                    val lineSpacing = 40f

                                    // Mapping coordinate grid lines
                                    for (x in 0..size.width.toInt() step lineSpacing.toInt()) {
                                        drawLine(gridColor, start = Offset(x.toFloat(), 0f), end = Offset(x.toFloat(), size.height))
                                    }
                                    for (y in 0..size.height.toInt() step lineSpacing.toInt()) {
                                        drawLine(gridColor, start = Offset(0f, y.toFloat()), end = Offset(size.width, y.toFloat()))
                                    }

                                    // Topographical mountain contour rings (representing regional slopes of Rechberg)
                                    val contourColor = Color(0x4422C55E) // Greenish contour rings for forest grounds
                                    val cX = size.width / 2f
                                    val cY = size.height / 2f

                                    drawCircle(contourColor, radius = 150f, center = Offset(cX - 120f, cY + 10f), style = Stroke(width = 1.2f))
                                    drawCircle(contourColor, radius = 95f, center = Offset(cX - 120f, cY + 10f), style = Stroke(width = 1.2f))
                                    drawCircle(contourColor, radius = 45f, center = Offset(cX - 120f, cY + 10f), style = Stroke(width = 1.2f))

                                    drawCircle(contourColor, radius = 190f, center = Offset(cX + 200f, cY - 40f), style = Stroke(width = 1.2f))
                                    drawCircle(contourColor, radius = 110f, center = Offset(cX + 200f, cY - 40f), style = Stroke(width = 1.2f))

                                    // Draw curved water body (river / brook) dividing parcel sectors
                                    val brookPath = Path().apply {
                                        moveTo(0f, cY + 30f)
                                        quadraticTo(cX * 0.5f, cY + 90f, cX, cY + 40f)
                                        quadraticTo(cX * 1.4f, cY - 10f, size.width, cY + 20f)
                                    }
                                    drawPath(brookPath, color = Color(0xFF93C5FD), style = Stroke(width = 12f))

                                    // Draw decorative forest clusters
                                    drawCircle(Color(0x554ADE80), radius = 30f, center = Offset(cX - 220f, cY - 40f))
                                    drawCircle(Color(0x554ADE80), radius = 25f, center = Offset(cX - 200f, cY - 55f))
                                }

                                // Center overlay red location pin with report's actual label
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.testTag("map_target_marker")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = "Lagedetails",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.extraSmall,
                                        tonalElevation = 2.dp
                                    ) {
                                        Text(
                                            text = report.location,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // INTEGRATED ON-THE-FLY ESTIMATION & CALCULATOR CARD (DOCK)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Calculate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Integrierte Schadensberechnung",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Passen Sie die Flächenmaße und Nutzungsart an, um den Richtwert für diesen Bericht direkt neu abzuschätzen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))

                            // Interactive Toggle row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { localCategory = "Wiese" },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (localCategory == "Wiese") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (localCategory == "Wiese") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                ) {
                                    Text("Grünland/Wiese")
                                }
                                Button(
                                    onClick = { localCategory = "Feld" },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (localCategory == "Feld") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (localCategory == "Feld") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                ) {
                                    Text("Acker/Feld")
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            // Area Input
                            OutlinedTextField(
                                value = localArea,
                                onValueChange = { localArea = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Geschädigte Fläche (in m²)") },
                                placeholder = { Text("Größe eintragen") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("modal_calc_area_input"),
                                singleLine = true
                            )

                            Spacer(Modifier.height(12.dp))

                            // Crop Selection or Grass Severity fields
                            if (localCategory == "Wiese") {
                                Text("Schweregrad der Verwühlung", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Gering", "Mittel", "Schwer").forEach { level ->
                                        FilterChip(
                                            selected = localSeverity == level,
                                            onClick = { localSeverity = level },
                                            label = { Text(level) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            } else {
                                Text("Angebautes Erntegut", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("Mais", "Weizen", "Kartoffeln", "Raps").forEach { crop ->
                                        FilterChip(
                                            selected = localCrop == crop,
                                            onClick = { localCrop = crop },
                                            label = { Text(crop) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Ertragsausfall: ${localIntensity.toInt()}%", style = MaterialTheme.typography.bodySmall)
                                    Slider(
                                        value = localIntensity,
                                        onValueChange = { localIntensity = it },
                                        valueRange = 10f..100f,
                                        steps = 8,
                                        modifier = Modifier.weight(1f).padding(start = 12.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // Final financial Estimation display & Action button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Richtsatz-Berechnung:", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = String.format(Locale.GERMANY, "%,.2f €", calculatedEstimate),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("modal_calc_result_sum")
                                    )
                                }
                                Button(
                                    onClick = {
                                        val updatedReport = report.copy(
                                            area = localArea.toDoubleOrNull() ?: 100.0,
                                            cropType = if (localCategory == "Wiese") "Wiese" else localCrop,
                                            severity = if (localCategory == "Wiese") localSeverity else null,
                                            lossIntensity = if (localCategory != "Wiese") localIntensity else null,
                                            estimatedDamage = calculatedEstimate
                                        )
                                        onSaveEstimates(updatedReport)
                                    },
                                    modifier = Modifier.testTag("modal_save_calculator_button")
                                ) {
                                    Icon(imageVector = Icons.Filled.Save, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Schätzen & Sichern")
                                }
                            }
                        }
                    }

                    // PHOTO LIGHTBOX FOR VIEWING THE ASSOCIATED DAMAGE PHOTO
                    report.photoUri?.let { path ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("modal_photo_container"),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Fotobeweis-Aufnahme (Klicken für Großansicht)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))

                                Image(
                                    painter = rememberAsyncImagePainter(path),
                                    contentDescription = "Beweismittel",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .background(Color.DarkGray)
                                        .clickable { showLightbox = true }
                                        .testTag("detail_photo_thumbnail")
                                )
                            }
                        }
                    }
                }
            }
        }

        // FULL SCREEN DEEP IMMERSIVE LIGHTBOX FOR IMAGE VIEWING
        if (showLightbox && report.photoUri != null) {
            Dialog(
                onDismissRequest = { showLightbox = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("lightbox_surface"),
                    color = Color.Black
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(report.photoUri),
                            contentDescription = "Großansicht Fotobeweis",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("lightbox_image")
                        )

                        // Float buttons inside Lightbox
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopEnd)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = { showLightbox = false },
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.6f), shape = MaterialTheme.shapes.small)
                                    .testTag("lightbox_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Großansicht schließen",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
