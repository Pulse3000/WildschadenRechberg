package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.db.Harvest
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbschuesseScreen(viewModel: MainViewModel) {
    val harvests by viewModel.allHarvests.collectAsState()
    var isFormVisible by remember { mutableStateOf(false) }

    // Form states
    var species by remember { mutableStateOf("Schwarzwild") }
    var gender by remember { mutableStateOf("Männlich") }
    var ageClass by remember { mutableStateOf("Frischling") }
    var weightText by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    
    var showError by remember { mutableStateOf(false) }

    val speciesOptions = listOf("Schwarzwild", "Rehwild", "Rotwild", "Raubwild")
    val genderOptions = listOf("Männlich", "Weiblich")

    Scaffold(
        floatingActionButton = {
            if (!isFormVisible) {
                ExtendedFloatingActionButton(
                    text = { Text("Abschuss eintragen") },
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
                "Digitaler Abschussliste & Streckenliste",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Erfasse und verwalte die Erreichung deiner Abschusspläne in Rechberg.",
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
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
                            Text("Abschuss hinzufügen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { isFormVisible = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Schließen")
                            }
                        }

                        // Species selector
                        Text("Tierart", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            speciesOptions.forEach { opt ->
                                FilterChip(
                                    selected = species == opt,
                                    onClick = { species = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }

                        // Gender selection
                        Text("Geschlecht", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            genderOptions.forEach { opt ->
                                FilterChip(
                                    selected = gender == opt,
                                    onClick = { gender = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ageClass,
                            onValueChange = { ageClass = it },
                            label = { Text("Altersklasse (z.B. Jährling, 2-jährig)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Gewicht (in kg, aufgebrochen)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text("Erlegungsort (Flurstück/Revierteil) *") },
                            modifier = Modifier.fillMaxWidth(),
                            isError = showError && location.isBlank()
                        )

                        if (showError) {
                            Text(
                                "Bitte gib einen Erlegungsort an.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = {
                                if (location.isBlank()) {
                                    showError = true
                                } else {
                                    showError = false
                                    val weightVal = weightText.toDoubleOrNull() ?: 0.0
                                    viewModel.addHarvest(
                                        species = species,
                                        gender = gender,
                                        ageClass = ageClass,
                                        weight = weightVal,
                                        location = location,
                                        timestamp = System.currentTimeMillis()
                                    )
                                    // Reset and Close
                                    weightText = ""
                                    location = ""
                                    isFormVisible = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Eintrag Speichern")
                        }
                    }
                }
            }

            if (harvests.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Keine Abschüsse registriert.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(harvests) { harvest ->
                        HarvestListItem(
                            harvest = harvest,
                            onDelete = { viewModel.deleteHarvest(harvest.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HarvestListItem(harvest: Harvest, onDelete: () -> Unit) {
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
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Eco,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column {
                    Text(
                        text = "${harvest.species} (${harvest.gender})",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${harvest.ageClass} • ${harvest.weight} kg • ${harvest.location}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(harvest.timestamp))
                    Text(
                        text = "Erlegt am: $dateStr",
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
