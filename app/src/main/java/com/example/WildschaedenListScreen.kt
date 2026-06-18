package com.example

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import com.example.db.DamageReport
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WildschaedenListScreen(viewModel: MainViewModel, navController: NavController) {
    val reports by viewModel.allReports.collectAsState()
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("Alle") }
    
    // Status filter options
    val filterOptions = listOf("Alle", "Neu", "In Bearbeitung", "Erledigt")

    val filteredReports = if (selectedFilter == "Alle") {
        reports
    } else {
        reports.filter { it.status == selectedFilter }
    }

    // Detail dialog states
    var selectedReportForDetail by remember { mutableStateOf<DamageReport?>(null) }
    var showLightbox by remember { mutableStateOf(false) }

    fun exportCsv() {
        val csv = buildString {
            append("ID,Art,Tier,Ort,Datum,Status,Fläche(qmA),Schadenswert(Eur),Temperatur(C),Wetter,Notizen\n")
            reports.forEach { r ->
                val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(r.timestamp))
                val areaVal = r.area?.toString() ?: ""
                val damVal = r.estimatedDamage?.let { String.format("%.2f", it) } ?: ""
                val tempVal = r.weatherTemperature?.toString() ?: ""
                val wetVal = r.weatherDescription ?: ""
                append("${r.id},\"${r.type}\",\"${r.animal}\",\"${r.location}\",\"$date\",\"${r.status}\",\"$areaVal\",\"$damVal\",\"$tempVal\",\"$wetVal\",\"${r.notes.replace("\n", " ")}\"\n")
            }
        }
        try {
            val file = File(context.cacheDir, "wildschaden_export.csv")
            file.writeText(csv)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "CSV Exportieren"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate("neuer_schaden") },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Neuer Schaden")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    OutlinedButton(onClick = { expanded = true }) {
                        Icon(Icons.Filled.FilterList, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(selectedFilter)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        filterOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    selectedFilter = option
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                
                Button(onClick = { exportCsv() }) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("CSV Export")
                }
            }
            
            if (filteredReports.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Keine Meldungen gefunden.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(filteredReports) { report ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clickable { selectedReportForDetail = report },
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.width(8.dp))
                                    Text(report.type, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Surface(
                                        color = when (report.status) {
                                            "Neu", "Pending" -> MaterialTheme.colorScheme.errorContainer
                                            "In Bearbeitung", "Investigated" -> MaterialTheme.colorScheme.primaryContainer
                                            "Erledigt", "Resolved" -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = report.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Tierart: ${report.animal}", style = MaterialTheme.typography.bodyMedium)
                                Text("Ort: ${report.location}", style = MaterialTheme.typography.bodyMedium)

                                if (report.estimatedDamage != null) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Schadenssumme: ${String.format(Locale.GERMANY, "%,.2f €", report.estimatedDamage)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(report.timestamp))
                                Text("Gemeldet am: $date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    // Comprehensive detail dialog modal trigger using custom DamageDetailModal component
    selectedReportForDetail?.let { report ->
        DamageDetailModal(
            report = report,
            onDismiss = { selectedReportForDetail = null },
            onUpdateStatus = { newStatus ->
                val updated = report.copy(status = newStatus)
                viewModel.updateReport(updated)
                selectedReportForDetail = updated
            },
            onDeleteReport = {
                viewModel.deleteReport(report.id)
                selectedReportForDetail = null
            },
            onSaveEstimates = { updatedReport ->
                viewModel.updateReport(updatedReport)
                selectedReportForDetail = updatedReport
            }
        )
    }
}
