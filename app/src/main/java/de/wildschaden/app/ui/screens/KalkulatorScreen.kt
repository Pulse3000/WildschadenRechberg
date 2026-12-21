package de.wildschaden.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.wildschaden.app.ui.components.DamageCalculatorCard
import de.wildschaden.app.ui.viewmodel.MainViewModel
import java.util.Locale

@Composable
fun KalkulatorScreen(
    viewModel: MainViewModel? = null,
    navController: NavController? = null
) {
    val scrollState = rememberScrollState()
    val walkedResult = viewModel?.walkedPerimeterResult?.collectAsState()?.value

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Interaktiver Wildschaden-Kalkulator",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Ermitteln Sie die geschätzten Kostenbasen für Flurschäden an Wiesen und Agrarflächen im Revier Rechberg.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (walkedResult != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "GPS-Schadensradius übernommen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = String.format(
                                    Locale.GERMANY,
                                    "Fläche: %,.1f m² • Ø Radius: %.1f m • Umfang: %.1f m",
                                    walkedResult.areaM2,
                                    walkedResult.radiusM,
                                    walkedResult.perimeterM
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.clearWalkedPerimeter() }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "GPS-Messung entfernen"
                        )
                    }
                }
            }
        } else if (navController != null) {
            OutlinedButton(
                onClick = { navController.navigate("gps_tracking") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Schadensradius per GPS ablaufen")
            }
        }

        DamageCalculatorCard(initialAreaSqm = walkedResult?.areaM2)

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Rechtliche Hinweise zur Schadenserstattung (§ 29 BJagdG)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Die berechneten Werte basieren auf durchschnittlichen Richtsätzen der Landwirtschaftskammern in Baden-Württemberg. Die tatsächliche Regulierung kann durch herangezogene Sachverständige oder Wildschadensschätzer abweichen. Ersatzpflichtige Schäden am landwirtschaftlich genutzten Boden sind innerhalb der gesetzlichen 7-Tage-Wochenfrist bei der Gemeinde anzumelden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
