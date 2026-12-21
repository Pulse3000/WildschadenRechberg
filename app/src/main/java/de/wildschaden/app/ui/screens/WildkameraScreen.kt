package de.wildschaden.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.LinkedCamera
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.ui.theme.BadgeGreenBg
import de.wildschaden.app.ui.theme.BadgeGreenText
import de.wildschaden.app.ui.theme.BadgeOrangeBg
import de.wildschaden.app.ui.theme.BadgeOrangeText
import de.wildschaden.app.ui.viewmodel.MainViewModel

private data class WildkameraNode(
    val id: String,
    val name: String,
    val location: String,
    val batteryPercent: Int,
    val signal: String,
    val lastEvent: String,
    val isOnline: Boolean
)

@Composable
fun WildkameraScreen(
    viewModel: MainViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val tuyaConfigured = BuildConfig.TUYA_API_KEY.isNotBlank() &&
        !BuildConfig.TUYA_API_KEY.startsWith("YOUR_")

    val cameras = remember {
        listOf(
                WildkameraNode(
                    id = "cam-01",
                    name = "Wildkamera Kanzel Buchenrain",
                    location = "Rechberg · Buchenrain Nord",
                    batteryPercent = 86,
                    signal = "LTE (Gut)",
                    lastEvent = "Schwarzwild-Rotte (3 Stk.) · Heute 04:12",
                    isOnline = true
                ),
                WildkameraNode(
                    id = "cam-02",
                    name = "Kirrung Talwiese Ost",
                    location = "Rechberg · Jagdbogen Ost",
                    batteryPercent = 62,
                    signal = "EDGE (Mittel)",
                    lastEvent = "Rehwild (2 Stk.) · Gestern 21:40",
                    isOnline = true
                ),
                WildkameraNode(
                    id = "cam-03",
                    name = "Fallenmelder / Sensor Steinkreuz",
                    location = "Rechberg · Steinkreuz",
                    batteryPercent = 94,
                    signal = "Offline-Puffer",
                    lastEvent = "Keine Auslösung",
                    isOnline = false
                )
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Wildkameras & Sensoren",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tuya IoT & Revier-Monitoring Rechberg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (tuyaConfigured) BadgeGreenBg else BadgeOrangeBg
            ) {
                Text(
                    text = if (tuyaConfigured) "Tuya Key aktiv" else "Lokal-Demo",
                    color = if (tuyaConfigured) BadgeGreenText else BadgeOrangeText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        cameras.forEach { cam ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (cam.id == "cam-03") Icons.Filled.Sensors else Icons.Filled.LinkedCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = cam.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = cam.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (cam.isOnline) BadgeGreenBg else BadgeOrangeBg
                        ) {
                            Text(
                                text = if (cam.isOnline) "Online" else "Standby",
                                color = if (cam.isOnline) BadgeGreenText else BadgeOrangeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.BatteryFull,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Akku: ${cam.batteryPercent}%",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = "Netz: ${cam.signal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Letzte Meldung: ${cam.lastEvent}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.addSighting(
                                    animal = if (cam.lastEvent.contains("Reh")) "Rehwild" else "Schwarzwild (Wildschwein)",
                                    count = 1,
                                    location = cam.location,
                                    notes = "Auslösung über ${cam.name}",
                                    timestamp = System.currentTimeMillis()
                                )
                                Toast.makeText(
                                    context,
                                    "Sichtung aus ${cam.name} protokolliert!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Als Sichtung")
                        }

                        Button(
                            onClick = { navController.navigate("neuer_schaden") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Schaden melden")
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
