package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.db.Sighting
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SichtungenScreen(viewModel: MainViewModel) {
    val sightings by viewModel.allSightings.collectAsState()
    var isFormVisible by remember { mutableStateOf(false) }

    // Form state
    var animal by remember { mutableStateOf("Schwarzwild") }
    var countText by remember { mutableStateOf("1") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val animalOptions = listOf("Schwarzwild", "Rehwild", "Rotwild", "Fuchs", "Fasan")

    Scaffold(
        floatingActionButton = {
            if (!isFormVisible) {
                ExtendedFloatingActionButton(
                    text = { Text("Sichtung eintragen") },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    onClick = { isFormVisible = true }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Text(
                "Lebendbeobachtungen & Fährten",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Trage Rehkittelsichtungen, Schwarzwildrotten oder Wechsel im Jagdbogen Rechberg ein.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = isFormVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Neue Sichtung erfassen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { isFormVisible = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Schließen")
                            }
                        }

                        Text("Wildart", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            animalOptions.forEach { opt ->
                                FilterChip(
                                    selected = animal == opt,
                                    onClick = { animal = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = countText,
                            onValueChange = { countText = it },
                            label = { Text("Anzahl der Tiere *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            isError = showError && countText.toIntOrNull() == null
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text("Ort (z.B. Salzlecke, Hochsitz 4) *") },
                            modifier = Modifier.fillMaxWidth(),
                            isError = showError && location.isBlank()
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Besondere Merkmale / Notizen") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (showError) {
                            Text(
                                "Bitte fülle alle Pflichtfelder (*) korrekt aus.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = {
                                val countVal = countText.toIntOrNull()
                                if (countVal == null || location.isBlank()) {
                                    showError = true
                                } else {
                                    showError = false
                                    viewModel.addSighting(
                                        animal = animal,
                                        count = countVal,
                                        location = location,
                                        notes = notes,
                                        timestamp = System.currentTimeMillis()
                                    )
                                    // Reset & Collapsing
                                    countText = "1"
                                    location = ""
                                    notes = ""
                                    isFormVisible = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("Sichtung eintragen")
                        }
                    }
                }
            }

            if (sightings.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Keine Wildbeobachtungen aufgezeichnet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sightings) { sighting ->
                        SightingListItem(
                            sighting = sighting,
                            onDelete = { viewModel.deleteSighting(sighting.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SightingListItem(sighting: Sighting, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Column {
                    Text(
                        text = "${sighting.animal} (${sighting.count}x)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gesehen bei: ${sighting.location}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (sighting.notes.isNotBlank()) {
                         Text(
                             text = sighting.notes,
                             style = MaterialTheme.typography.bodySmall,
                             color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                         )
                    }
                    val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(sighting.timestamp))
                    Text(
                        text = "Beobachtet: $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Eintrag löschen",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
