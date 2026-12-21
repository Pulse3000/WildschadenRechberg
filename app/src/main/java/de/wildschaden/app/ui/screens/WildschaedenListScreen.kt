package de.wildschaden.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.domain.CsvExporter
import de.wildschaden.app.ui.components.DamageDetailDialog
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.theme.BadgeRedBg
import de.wildschaden.app.ui.theme.BadgeRedText
import de.wildschaden.app.ui.theme.BadgeYellowBg
import de.wildschaden.app.ui.theme.BadgeYellowText
import de.wildschaden.app.ui.viewmodel.MainViewModel
import java.util.Locale

@Composable
fun WildschaedenListScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val reports by viewModel.allReports.collectAsState()
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Alle") }

    val filterOptions = remember { listOf("Alle", "Offen", "In Bearbeitung", "Erledigt") }

    val filteredReports = remember(reports, selectedFilter, searchQuery) {
        reports.filter { report ->
            val matchesFilter = when (selectedFilter) {
                "Alle" -> true
                "Offen" -> report.status == "Neu" || report.status == "Offen"
                "In Bearbeitung" -> report.status == "In Bearbeitung"
                "Erledigt" -> report.status == "Erledigt" || report.status == "Abgeschlossen"
                else -> report.status == selectedFilter
            }
            val q = searchQuery.trim().lowercase(Locale.GERMAN)
            val matchesQuery = q.isEmpty() ||
                report.animal.lowercase(Locale.GERMAN).contains(q) ||
                report.type.lowercase(Locale.GERMAN).contains(q) ||
                report.location.lowercase(Locale.GERMAN).contains(q) ||
                report.notes.lowercase(Locale.GERMAN).contains(q)
            matchesFilter && matchesQuery
        }
    }

    var selectedReportForDetail by remember { mutableStateOf<DamageReport?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate("neuer_schaden") },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Melden",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wildschäden",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (filteredReports.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    "Keine Meldungen zum Exportieren vorhanden.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                CsvExporter.shareCsv(context, filteredReports)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "CSV Exportieren",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export")
                    }

                    Button(onClick = { navController.navigate("neuer_schaden") }) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Melden")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Suchen (Wildart, Gewann, Notiz)...") },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = "Suchen")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Filled.Clear, contentDescription = "Löschen")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterOptions.forEach { option ->
                    FilterChip(
                        selected = selectedFilter == option,
                        onClick = { selectedFilter = option },
                        label = { Text(option) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredReports.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Keine Meldungen gefunden.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredReports, key = { it.id }) { report ->
                        DamageListCard(
                            report = report,
                            onClick = { selectedReportForDetail = report }
                        )
                    }
                }
            }
        }
    }

    selectedReportForDetail?.let { active ->
        val latestReport = reports.find { it.id == active.id } ?: active
        DamageDetailDialog(
            report = latestReport,
            onDismiss = { selectedReportForDetail = null },
            onUpdateStatus = { newStatus ->
                viewModel.updateReportStatus(latestReport, newStatus)
            },
            onDeleteReport = {
                viewModel.deleteReport(latestReport.id)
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
private fun DamageListCard(
    report: DamageReport,
    onClick: () -> Unit
) {
    val dateStr = remember(report.timestamp) {
        de.wildschaden.app.domain.DateFormats.formatDateDe(report.timestamp)
    }

    val (statusBg, statusFg) = when (report.status) {
        "Erledigt", "Abgeschlossen" -> BadgeGreenBg to BadgeGreenText
        "In Bearbeitung" -> BadgeYellowBg to BadgeYellowText
        else -> BadgeOrangeBg to BadgeOrangeText
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${report.animal} — ${report.type}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = report.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "${report.location} · $dateStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (report.notes.isNotBlank()) {
                Text(
                    text = report.notes,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.severity?.let { sev ->
                        val (sevBg, sevFg) = when (sev) {
                            "Schwer" -> BadgeRedBg to BadgeRedText
                            "Gering", "Leicht" -> BadgeGreenBg to BadgeGreenText
                            else -> BadgeOrangeBg to BadgeOrangeText
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = sevBg) {
                            Text(
                                text = sev,
                                style = MaterialTheme.typography.labelSmall,
                                color = sevFg,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    report.area?.let { area ->
                        Text(
                            text = String.format(Locale.GERMANY, "%,.0f m²", area),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (report.status != "Erledigt" && report.status != "Abgeschlossen") {
                        val deadline = remember(report.timestamp) {
                            de.wildschaden.app.domain.DeadlineHelper.calculateBJagdGDeadline(report.timestamp)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (deadline.isUrgent) BadgeRedBg else BadgeYellowBg
                        ) {
                            Text(
                                text = deadline.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (deadline.isUrgent) BadgeRedText else BadgeYellowText,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.estimatedDamage?.let { est ->
                        Text(
                            text = String.format(Locale.GERMANY, "%,.2f €", est),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val ctx = LocalContext.current
                    OutlinedButton(
                        onClick = { de.wildschaden.app.domain.PdfReportExporter.shareReportAsPdf(ctx, report) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("PDF", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
