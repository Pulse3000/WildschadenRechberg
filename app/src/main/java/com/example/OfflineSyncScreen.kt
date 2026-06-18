package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OfflineSyncScreen() {
    val coroutineScope = rememberCoroutineScope()
    var isSyncing by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf("Alle Daten sind synchronisiert") }
    var lastSyncTime by remember { mutableStateOf("Gerade eben") }
    var currentQueueCount by remember { mutableStateOf(0) }
    var cacheSizeMB by remember { mutableStateOf(4.2) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Offline-Synchronisation & Cache", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Das Revier Rechberg weist teilweise schwache Netzabdeckung auf. Die App speichert alle Berichte, Sichtungen und Abschlüsse absolut krisensicher lokal im SQLite-Cache ab und lädt diese automatisch hoch, sobald wieder stabiles Internet verfügbar ist.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (currentQueueCount == 0 && !isSyncing) Icons.Default.CloudDone else Icons.Default.Sync,
                            contentDescription = null,
                            tint = if (currentQueueCount == 0 && !isSyncing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(syncStatusMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Ausstehende Warteschlange", style = MaterialTheme.typography.bodyMedium)
                    Text("$currentQueueCount Einträge", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Lokaler Bildercache", style = MaterialTheme.typography.bodyMedium)
                    Text(String.format("%.2f MB", cacheSizeMB), fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Letzter erfolgreicher Abgleich", style = MaterialTheme.typography.bodyMedium)
                    Text(lastSyncTime, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Button(
            onClick = {
                coroutineScope.launch {
                    isSyncing = true
                    syncStatusMessage = "Verbindung mit Server wird hergestellt..."
                    delay(1500)
                    syncStatusMessage = "Fotos werden komprimiert und übertragen..."
                    cacheSizeMB = (cacheSizeMB - 1.2).coerceAtLeast(0.0)
                    delay(1200)
                    syncStatusMessage = "Datenbank-Diff wird abgeglichen..."
                    delay(800)
                    isSyncing = false
                    currentQueueCount = 0
                    syncStatusMessage = "Abgleich erfolgreich abgeschlossen"
                    lastSyncTime = "Vor weniger als einer Minute"
                }
            },
            enabled = !isSyncing,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text("Synchronisiere...")
            } else {
                Icon(Icons.Default.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Jetzt manuell synchronisieren")
            }
        }

        Button(
            onClick = {
                cacheSizeMB = 0.0
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
        ) {
            Icon(Icons.Default.Cached, contentDescription = null)
            Spacer(modifier = Modifier.width(10.dp))
            Text("Lokalen Bildercache leeren")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Netzwerkdiagnose (Gemarkung Rechberg)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ortsmitte / Rathaus:", style = MaterialTheme.typography.bodySmall)
                    Text("LTE (Sehr Gut)", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Jagdbogen Ost (Waldrand):", style = MaterialTheme.typography.bodySmall)
                    Text("EDGE (Schwach)", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Hochwald / Steinkreuz:", style = MaterialTheme.typography.bodySmall)
                    Text("Kein Netz (Offline-Modus aktiv)", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
