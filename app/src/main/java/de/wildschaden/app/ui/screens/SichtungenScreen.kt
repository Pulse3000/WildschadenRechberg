package de.wildschaden.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.wildschaden.app.R
import de.wildschaden.app.data.local.Sighting
import de.wildschaden.app.ui.viewmodel.MainViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SichtungenScreen(viewModel: MainViewModel) {
    val sightings by viewModel.allSightings.collectAsState()
    var isFormVisible by remember { mutableStateOf(false) }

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
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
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
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                stringResource(R.string.sighting_subtitle),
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
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    )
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
                            Text("Neue Sichtung erfassen", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { isFormVisible = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Schließen")
                            }
                        }

                        Text("Wildart", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            onValueChange = {
                                countText = it.filter { ch -> ch.isDigit() }
                                showError = false
                            },
                            label = { Text("Anzahl der Tiere *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            isError = showError && (countText.toIntOrNull() ?: 0) <= 0,
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = {
                                location = it
                                showError = false
                            },
                            label = { Text("Ort (z.B. Salzlecke, Hochsitz 4) *") },
                            modifier = Modifier.fillMaxWidth(),
                            isError = showError && location.isBlank(),
                            singleLine = true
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
                                if (countVal == null || countVal <= 0 || location.isBlank()) {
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
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Keine Wildbeobachtungen aufgezeichnet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sightings, key = { it.id }) { sighting ->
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
private fun SightingListItem(sighting: Sighting, onDelete: () -> Unit) {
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
                modifier = Modifier.weight(1f),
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
                            Icons.Filled.Visibility,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val dateStr = remember(sighting.timestamp) {
                        de.wildschaden.app.domain.DateFormats.formatDateTimeDe(sighting.timestamp)
                    }
                    Text(
                        text = "Beobachtet: $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Eintrag löschen",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
