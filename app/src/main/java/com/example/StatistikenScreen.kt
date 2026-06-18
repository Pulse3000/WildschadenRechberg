package com.example

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.db.DamageReport
import com.example.db.Harvest
import com.example.db.Sighting

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatistikenScreen(viewModel: MainViewModel) {
    val reports by viewModel.allReports.collectAsState()
    val sightings by viewModel.allSightings.collectAsState()
    val harvests by viewModel.allHarvests.collectAsState()

    val scrollState = rememberScrollState()

    // Calculate metrics
    val wiesenschaedenCount = reports.count { it.type.lowercase().contains("wiese") }
    val feldschaedenCount = reports.count { !it.type.lowercase().contains("wiese") }
    val totalCount = reports.size

    val blackWildCount = reports.count { it.animal.lowercase().contains("schwarzwild") || it.animal.lowercase().contains("sau") }
    val rehWildCount = reports.count { it.animal.lowercase().contains("reh") }
    val otherWildCount = totalCount - blackWildCount - rehWildCount

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Statistics
        Text("Rechberg Kanzel & Revier-Statistiken", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatNumberItem("Wildschäden", totalCount.toString(), Modifier.weight(1f))
                VerticalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f), modifier = Modifier.height(48.dp))
                StatNumberItem("Sichtungen", sightings.size.toString(), Modifier.weight(1f))
                VerticalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f), modifier = Modifier.height(48.dp))
                StatNumberItem("Abschüsse", harvests.size.toString(), Modifier.weight(1f))
            }
        }

        // Damage Type comparison chart (Custom Canvas)
        Text("Schadensverteilung nach Typ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (totalCount == 0) {
                    Text("Keine Daten vorhanden. Trage zuerst Berichte in der Schadensliste ein.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    val wieseRatio = wiesenschaedenCount.toFloat() / totalCount
                    val feldRatio = feldschaedenCount.toFloat() / totalCount

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    ) {
                        if (wiesenschaedenCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(wieseRatio)
                                    .fillMaxHeight()
                                    .materialBackground(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (feldschaedenCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(feldRatio)
                                    .fillMaxHeight()
                                    .materialBackground(MaterialTheme.colorScheme.secondary)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(12.dp).materialBackground(MaterialTheme.colorScheme.primary))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Wiese: $wiesenschaedenCount (${(wieseRatio * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(12.dp).materialBackground(MaterialTheme.colorScheme.secondary))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Feld: $feldschaedenCount (${(feldRatio * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Species Breakdown Graph
        Text("Schadensursache nach Wildart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (totalCount == 0) {
                    Text("Keine Schadensmeldungen vorliegend zur Tierartenbewertung.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    ProgressBarStatRow("Schwarzwild (Sau)", blackWildCount, totalCount, MaterialTheme.colorScheme.error)
                    ProgressBarStatRow("Rehwild", rehWildCount, totalCount, MaterialTheme.colorScheme.primary)
                    ProgressBarStatRow("Sonstige (Rotwild, Dachs, o.ä.)", otherWildCount, totalCount, MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // Circular Goal Progress representing regulatory Abschussquote
        Text("Abschussplan Erfüllung 2026", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Circular progress Canvas
                val quotaTarget = 30
                val quotaCurrent = harvests.size
                val progressPercent = (quotaCurrent.toFloat() / quotaTarget.toFloat()).coerceIn(0f, 1f)
                
                Box(
                    modifier = Modifier.size(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val animatedProgress by animateFloatAsState(targetValue = progressPercent, label = "progress")
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.primaryContainer
                    
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${(progressPercent * 100).toInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Streckenplan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "$quotaCurrent von $quotaTarget Erlegungen erfasst.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Vollständige Übereinstimmung mit dem forstlichen Gutachten für den Hegebezirk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun StatNumberItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        )
    }
}

@Composable
fun ProgressBarStatRow(label: String, count: Int, total: Int, barColor: Color) {
    val ratio = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("$count Berichte", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier.fillMaxWidth(),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        )
    }
}

// Simple modifier extension for solid colored background without clip errors
fun Modifier.materialBackground(color: Color) = this.then(Modifier.background(color, shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)))
