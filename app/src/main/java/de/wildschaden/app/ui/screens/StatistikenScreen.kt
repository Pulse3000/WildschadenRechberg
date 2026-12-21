package de.wildschaden.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.wildschaden.app.R
import de.wildschaden.app.ui.viewmodel.MainViewModel
import java.util.Locale

@Composable
fun StatistikenScreen(viewModel: MainViewModel) {
    val reports by viewModel.allReports.collectAsState()
    val sightings by viewModel.allSightings.collectAsState()
    val harvests by viewModel.allHarvests.collectAsState()

    val scrollState = rememberScrollState()

    val stats = remember(reports) {
        val total = reports.size
        val wiese = reports.count { it.type.lowercase(Locale.GERMAN).contains("wiese") }
        val feld = total - wiese
        val black = reports.count {
            val a = it.animal.lowercase(Locale.GERMAN)
            a.contains("schwarzwild") || a.contains("sau")
        }
        val reh = reports.count { it.animal.lowercase(Locale.GERMAN).contains("reh") }
        val other = (total - black - reh).coerceAtLeast(0)
        listOf(total, wiese, feld, black, reh, other)
    }
    val totalCount = stats[0]
    val wiesenschaedenCount = stats[1]
    val feldschaedenCount = stats[2]
    val blackWildCount = stats[3]
    val rehWildCount = stats[4]
    val otherWildCount = stats[5]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            stringResource(R.string.stats_title),
            style = MaterialTheme.typography.titleLarge
        )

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
                StatNumberColumn("Wildschäden", totalCount.toString(), Modifier.weight(1f))
                VerticalDivider(
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                    modifier = Modifier.height(48.dp)
                )
                StatNumberColumn("Sichtungen", sightings.size.toString(), Modifier.weight(1f))
                VerticalDivider(
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                    modifier = Modifier.height(48.dp)
                )
                StatNumberColumn("Abschüsse", harvests.size.toString(), Modifier.weight(1f))
            }
        }

        Text("Schadensverteilung nach Typ", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (totalCount == 0) {
                    Text(
                        "Keine Daten vorhanden. Trage zuerst Berichte in der Schadensliste ein.",
                        style = MaterialTheme.typography.bodyMedium
                    )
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
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                            )
                        }
                        if (feldschaedenCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(feldRatio)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(4.dp))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Wiese: $wiesenschaedenCount (${(wieseRatio * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Feld: $feldschaedenCount (${(feldRatio * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        Text("Schadensursache nach Wildart", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (totalCount == 0) {
                    Text(
                        "Keine Schadensmeldungen zur Tierartenbewertung vorhanden.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    ProgressBarStatRow("Schwarzwild (Sau)", blackWildCount, totalCount, MaterialTheme.colorScheme.error)
                    ProgressBarStatRow("Rehwild", rehWildCount, totalCount, MaterialTheme.colorScheme.primary)
                    ProgressBarStatRow("Sonstige (Rotwild, Dachs, o.ä.)", otherWildCount, totalCount, MaterialTheme.colorScheme.secondary)
                }
            }
        }

        Text("Abschussplan-Erfüllung", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val quotaTarget = 30
                val quotaCurrent = harvests.size
                val progressPercent = (quotaCurrent.toFloat() / quotaTarget.toFloat()).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier.size(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val animatedProgress by animateFloatAsState(targetValue = progressPercent, label = "quota_progress")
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
                        Icon(
                            Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Streckenplan", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "$quotaCurrent von $quotaTarget Erlegungen erfasst.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Abgleich mit dem forstlichen Gutachten für den Hegebezirk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatNumberColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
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
private fun ProgressBarStatRow(label: String, count: Int, total: Int, barColor: Color) {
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
