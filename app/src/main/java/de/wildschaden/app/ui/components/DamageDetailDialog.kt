package de.wildschaden.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import de.wildschaden.app.R
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.domain.DamageCalculator
import de.wildschaden.app.domain.RegionalMarketConstants
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DamageDetailDialog(
    report: DamageReport,
    onDismiss: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onDeleteReport: () -> Unit,
    onSaveEstimates: (DamageReport) -> Unit
) {
    var showLightbox by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    var localArea by remember(report.id) {
        mutableStateOf(report.area?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "100")
    }
    var localCategory by remember(report.id) {
        mutableStateOf(if (report.cropType == "Wiese" || report.severity != null) "Wiese" else "Feld")
    }
    var localSeverity by remember(report.id) { mutableStateOf(report.severity ?: "Mittel") }
    var localCrop by remember(report.id) {
        mutableStateOf(if (report.cropType != null && report.cropType != "Wiese") report.cropType else "Mais")
    }
    var localIntensity by remember(report.id) { mutableFloatStateOf(report.lossIntensity ?: 50f) }

    val formattedDate = remember(report.timestamp) {
        de.wildschaden.app.domain.DateFormats.formatDateTimeDe(report.timestamp)
    }

    val calculatedEstimate = remember(localArea, localCategory, localSeverity, localCrop, localIntensity) {
        val area = localArea.replace(',', '.').toDoubleOrNull() ?: 0.0
        if (localCategory == "Wiese") {
            DamageCalculator.calculateEstimatedLoss("Wiese", area, 100f, localSeverity)
        } else {
            DamageCalculator.calculateEstimatedLoss(localCrop, area, localIntensity, localSeverity)
        }
    }
    val formattedEstimate = remember(calculatedEstimate) {
        String.format(Locale.GERMANY, "%,.2f €", calculatedEstimate)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("damage_detail_modal_surface"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Schadensdetails schließen",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Schadensdetails",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    IconButton(onClick = onDeleteReport) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Meldung löschen",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(scrollState)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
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
                            Text(text = report.type, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "Gemeldet am $formattedDate Uhr",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Status Auswahl
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Bearbeitungsstatus",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DamageReport.ALL_STATUSES.forEach { statusLabel ->
                                    val isSelected = report.status == statusLabel
                                    Button(
                                        onClick = { onUpdateStatus(statusLabel) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .semantics {
                                                selected = isSelected
                                                stateDescription = if (isSelected) "Aktiv" else "Nicht ausgewählt"
                                            },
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

                    // Wetterkontext
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        )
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

                    // Zusammenfassung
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
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.semantics { heading() }
                            )
                            HorizontalDivider()

                            Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                Text("Verursacher-Wild: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(140.dp))
                                Text(text = report.animal, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                Text("Flurstück/Lage: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(140.dp))
                                Text(text = report.location)
                            }
                            if (report.latitude != null && report.longitude != null) {
                                Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                    Text("GPS-Koordinaten: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(140.dp))
                                    Text(
                                        text = String.format(Locale.GERMANY, "%.5f, %.5f", report.latitude, report.longitude),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            if (report.followUpCount > 0) {
                                Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                    Text("Begutachtungen: ", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(140.dp))
                                    Text(
                                        text = "${report.followUpCount} Mal erhoben",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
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

                    // Topografische Lageplan-Vorschau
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
                                    text = stringResource(R.string.map_preview_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                            Spacer(Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "Lageplan-Vorschau für ${report.location}"
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .drawWithCache {
                                            val gridColor = Color(0x2294A3B8)
                                            val contourColor = Color(0x4422C55E)
                                            val brookColor = Color(0xFF93C5FD)
                                            val treeColor = Color(0x554ADE80)
                                            val contourStroke = Stroke(width = 1.4f)
                                            val brookStroke = Stroke(width = 10f)
                                            val cX = size.width / 2f
                                            val cY = size.height / 2f
                                            val brookPath = Path().apply {
                                                moveTo(0f, cY + 30f)
                                                quadraticTo(cX * 0.5f, cY + 90f, cX, cY + 40f)
                                                quadraticTo(cX * 1.4f, cY - 10f, size.width, cY + 20f)
                                            }
                                            onDrawBehind {
                                                val stepPx = 40
                                                for (x in 0..size.width.toInt() step stepPx) {
                                                    drawLine(gridColor, Offset(x.toFloat(), 0f), Offset(x.toFloat(), size.height))
                                                }
                                                for (y in 0..size.height.toInt() step stepPx) {
                                                    drawLine(gridColor, Offset(0f, y.toFloat()), Offset(size.width, y.toFloat()))
                                                }

                                                drawCircle(contourColor, radius = 150f, center = Offset(cX - 120f, cY + 10f), style = contourStroke)
                                                drawCircle(contourColor, radius = 95f, center = Offset(cX - 120f, cY + 10f), style = contourStroke)
                                                drawCircle(contourColor, radius = 45f, center = Offset(cX - 120f, cY + 10f), style = contourStroke)
                                                drawCircle(contourColor, radius = 185f, center = Offset(cX + 190f, cY - 35f), style = contourStroke)
                                                drawCircle(contourColor, radius = 110f, center = Offset(cX + 190f, cY - 35f), style = contourStroke)

                                                drawPath(brookPath, color = brookColor, style = brookStroke)
                                                drawCircle(treeColor, radius = 28f, center = Offset(cX - 200f, cY - 40f))
                                                drawCircle(treeColor, radius = 22f, center = Offset(cX - 175f, cY - 55f))
                                            }
                                        }
                                )

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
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

                    // Integrierte Nachkalkulation
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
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
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Flächenmaße und Nutzungsart vor Ort anpassen und direkt auf der Meldung sichern.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { localCategory = "Wiese" },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .semantics { selected = localCategory == "Wiese" },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (localCategory == "Wiese") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (localCategory == "Wiese") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                ) {
                                    Text("Grünland/Wiese")
                                }
                                Button(
                                    onClick = { localCategory = "Feld" },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .semantics { selected = localCategory == "Feld" },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (localCategory == "Feld") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (localCategory == "Feld") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                ) {
                                    Text("Acker/Feld")
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            OutlinedTextField(
                                value = localArea,
                                onValueChange = { localArea = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                                label = { Text("Geschädigte Fläche (in m²)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Spacer(Modifier.height(12.dp))

                            if (localCategory == "Wiese") {
                                Text(
                                    "Schweregrad der Verwühlung",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RegionalMarketConstants.GRASS_SEVERITIES.forEach { level ->
                                        FilterChip(
                                            selected = localSeverity == level,
                                            onClick = { localSeverity = level },
                                            label = { Text(level) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    "Angebautes Erntegut",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RegionalMarketConstants.FIELD_CROPS.forEach { crop ->
                                        FilterChip(
                                            selected = localCrop == crop,
                                            onClick = { localCrop = crop },
                                            label = { Text(crop) }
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
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 12.dp)
                                            .semantics {
                                                contentDescription = "Ertragsausfall ${localIntensity.toInt()} Prozent"
                                            }
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.semantics(mergeDescendants = true) {
                                        liveRegion = LiveRegionMode.Polite
                                    }
                                ) {
                                    Text("Richtsatz-Berechnung:", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = formattedEstimate,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Button(
                                    onClick = {
                                        val updatedReport = report.copy(
                                            area = localArea.replace(',', '.').toDoubleOrNull() ?: 100.0,
                                            cropType = if (localCategory == "Wiese") "Wiese" else localCrop,
                                            severity = if (localCategory == "Wiese") localSeverity else null,
                                            lossIntensity = if (localCategory != "Wiese") localIntensity else null,
                                            estimatedDamage = calculatedEstimate
                                        )
                                        onSaveEstimates(updatedReport)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.Save, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Schätzen & Sichern")
                                }
                            }
                        }
                    }

                    // Fotobeweis
                    report.photoUri?.let { path ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Fotobeweis-Aufnahme (Tippen für Großansicht)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Spacer(Modifier.height(8.dp))
                                Image(
                                    painter = rememberAsyncImagePainter(path),
                                    contentDescription = "Fotobeweis für ${report.type}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .background(Color.DarkGray)
                                        .clickable(onClickLabel = "Großansicht öffnen") { showLightbox = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showLightbox && report.photoUri != null) {
            Dialog(
                onDismissRequest = { showLightbox = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(
                            painter = rememberAsyncImagePainter(report.photoUri),
                            contentDescription = "Großansicht Fotobeweis",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = { showLightbox = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(16.dp)
                                .background(Color.Black.copy(alpha = 0.6f), shape = MaterialTheme.shapes.small)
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
