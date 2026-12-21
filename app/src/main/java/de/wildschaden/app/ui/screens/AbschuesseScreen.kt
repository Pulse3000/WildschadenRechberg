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
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Button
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
import de.wildschaden.app.data.local.Harvest
import de.wildschaden.app.ui.viewmodel.MainViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AbschuesseScreen(viewModel: MainViewModel) {
    val harvests by viewModel.allHarvests.collectAsState()
    var isFormVisible by remember { mutableStateOf(false) }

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
                "Digitale Abschussliste & Streckenliste",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                stringResource(R.string.harvest_subtitle),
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
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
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
                            Text("Abschuss hinzufügen", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { isFormVisible = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Schließen")
                            }
                        }

                        Text("Tierart", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            speciesOptions.forEach { opt ->
                                FilterChip(
                                    selected = species == opt,
                                    onClick = { species = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }

                        Text("Geschlecht", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            label = { Text("Gewicht (in kg, aufgebrochen)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = {
                                location = it
                                showError = false
                            },
                            label = { Text("Erlegungsort (Flurstück/Revierteil) *") },
                            modifier = Modifier.fillMaxWidth(),
                            isError = showError && location.isBlank(),
                            singleLine = true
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
                                    val weightVal = weightText.replace(',', '.').toDoubleOrNull() ?: 0.0
                                    viewModel.addHarvest(
                                        species = species,
                                        gender = gender,
                                        ageClass = ageClass,
                                        weight = weightVal,
                                        location = location,
                                        timestamp = System.currentTimeMillis()
                                    )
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
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Keine Abschüsse registriert.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(harvests, key = { it.id }) { harvest ->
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
private fun HarvestListItem(harvest: Harvest, onDelete: () -> Unit) {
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
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Eco,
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
                    val dateStr = remember(harvest.timestamp) {
                        de.wildschaden.app.domain.DateFormats.formatDateTimeDe(harvest.timestamp)
                    }
                    Text(
                        text = "Erlegt am: $dateStr",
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
