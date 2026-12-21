package de.wildschaden.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.wildschaden.app.domain.DamageCalculator
import de.wildschaden.app.domain.RegionalMarketConstants
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DamageCalculatorCard(
    modifier: Modifier = Modifier,
    initialAreaSqm: Double? = null,
    onCalculationChanged: ((Double) -> Unit)? = null
) {
    var selectedCrop by remember { mutableStateOf("Gras / Wiese") }
    var areaInput by remember {
        mutableStateOf(
            initialAreaSqm?.let { String.format(Locale.US, "%.1f", it) } ?: "100"
        )
    }
    var grassSeverity by remember { mutableStateOf("Mittel") }
    var lossIntensity by remember { mutableFloatStateOf(50f) }

    val latestOnCalculationChanged by rememberUpdatedState(onCalculationChanged)

    LaunchedEffect(initialAreaSqm) {
        if (initialAreaSqm != null && initialAreaSqm > 0.0) {
            areaInput = String.format(Locale.US, "%.1f", initialAreaSqm)
        }
    }

    val areaSqm = areaInput.replace(',', '.').toDoubleOrNull() ?: 0.0
    val estimatedLoss = remember(selectedCrop, areaSqm, grassSeverity, lossIntensity) {
        DamageCalculator.calculateEstimatedLoss(
            cropType = selectedCrop,
            areaSqm = areaSqm,
            intensityPercent = lossIntensity,
            grassSeverity = grassSeverity
        )
    }
    val formattedEstimatedLoss = remember(estimatedLoss) {
        String.format(Locale.GERMANY, "%,.2f €", estimatedLoss)
    }

    LaunchedEffect(estimatedLoss) {
        latestOnCalculationChanged?.invoke(estimatedLoss)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calculator_result_card")
                .semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Voraussichtlicher Schadensausgleich",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedEstimatedLoss,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("estimated_loss_result")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Basiert auf regionalen Richtsätzen (Kammer BW)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }

        Text(
            text = "Fruchtart / Schadensbereich wählen",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            var dropdownExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = dropdownExpanded,
                onExpandedChange = { dropdownExpanded = !dropdownExpanded }
            ) {
                OutlinedTextField(
                    value = selectedCrop,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Fruchtart") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("crop_dropdown_trigger")
                )
                ExposedDropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false }
                ) {
                    RegionalMarketConstants.ALL_CALCULATOR_CROPS.forEach { crop ->
                        DropdownMenuItem(
                            text = { Text(crop) },
                            onClick = {
                                selectedCrop = crop
                                dropdownExpanded = false
                            },
                            modifier = Modifier.testTag("crop_option_$crop")
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = areaInput,
            onValueChange = { areaInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
            label = { Text("Beschädigte Fläche (in m²)") },
            placeholder = { Text("Zahl eingeben, z.B. 150") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("damaged_area_input"),
            singleLine = true
        )

        if (DamageCalculator.isGrassCrop(selectedCrop)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Umbruchtiefe & Instandsetzungskosten (Wiese)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Column(Modifier.selectableGroup()) {
                        RegionalMarketConstants.GRASS_SEVERITIES.forEach { level ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = (level == grassSeverity),
                                        onClick = { grassSeverity = level },
                                        role = Role.RadioButton
                                    )
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = (level == grassSeverity),
                                    onClick = null,
                                    modifier = Modifier.testTag("radio_severity_$level")
                                )
                                Text(
                                    text = when (level) {
                                        "Gering" -> "Gering (Einschleppen nötig: ~0,40 €/m²)"
                                        "Mittel" -> "Mittel (Kreiselwalze + Saat: ~0,85 €/m²)"
                                        "Schwer" -> "Schwer (Tiefenfräsen + Qualitätssaat: ~1,50 €/m²)"
                                        else -> level
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ertragsminderung (Ernteverlust)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${lossIntensity.toInt()}%",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = lossIntensity,
                        onValueChange = { lossIntensity = it },
                        valueRange = 10f..100f,
                        steps = 8,
                        modifier = Modifier
                            .testTag("loss_slider")
                            .semantics {
                                contentDescription = "Ertragsminderung ${lossIntensity.toInt()} Prozent"
                            }
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Richtwerte für Feldfrüchte (100% Ausfall):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Mais: ~0,65 €/m²\n" +
                            "• Kartoffeln: ~1,80 €/m²\n" +
                            "• Weizen: ~0,45 €/m²\n" +
                            "• Raps: ~0,55 €/m²\n" +
                            "• Gerste: ~0,40 €/m²\n" +
                            "• Zuckerrüben: ~0,90 €/m²",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
