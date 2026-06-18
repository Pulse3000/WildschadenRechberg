package com.example

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.*

object RegionalMarketConstants {
    const val MAIZE = 0.65       // Silomais / Körnermais (High silage volume value)
    const val GRASS = 0.85       // Dauergrünland / Wiese (Harrowing + standard seeding)
    const val WHEAT = 0.45       // Weizen (~0.8kg per sqm * market rates + straw)
    const val POTATO = 1.80      // Kartoffeln (High seed cost & crop value)
    const val RAPE = 0.55        // Raps (Oilseed market value)
    const val BARLEY = 0.40      // Gerste
    const val BEET = 0.90        // Zuckerrüben
}

fun calculateEstimatedLoss(
    cropType: String,
    areaSqm: Double,
    intensityPercent: Float = 100f,
    grassSeverity: String = "Mittel"
): Double {
    val basePrice = when (cropType.lowercase(Locale.getDefault())) {
        "mais", "maize" -> RegionalMarketConstants.MAIZE
        "gras", "grass", "wiese", "grünland" -> {
            when (grassSeverity) {
                "Gering" -> 0.40
                "Mittel" -> RegionalMarketConstants.GRASS
                "Schwer" -> 1.50
                else -> RegionalMarketConstants.GRASS
            }
        }
        "weizen", "wheat" -> RegionalMarketConstants.WHEAT
        "kartoffeln", "potato", "potatoes" -> RegionalMarketConstants.POTATO
        "raps", "rape", "rapeseed" -> RegionalMarketConstants.RAPE
        "gerste", "barley" -> RegionalMarketConstants.BARLEY
        "rüben", "beet", "zuckerrüben" -> RegionalMarketConstants.BEET
        else -> 0.50
    }

    return if (cropType.lowercase(Locale.getDefault()) in listOf("gras", "grass", "wiese", "grünland")) {
        areaSqm * basePrice
    } else {
        areaSqm * basePrice * (intensityPercent / 100.0)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DamageCalculatorComponent(
    modifier: Modifier = Modifier,
    onCalculationChanged: ((Double) -> Unit)? = null
) {
    var selectedCrop by remember { mutableStateOf("Mais") }
    var areaInput by remember { mutableStateOf("100") }
    var grassSeverity by remember { mutableStateOf("Mittel") }
    var lossIntensity by remember { mutableStateOf(50f) }

    val areaSqm = areaInput.toDoubleOrNull() ?: 0.0

    val estimatedLoss = remember(selectedCrop, areaInput, grassSeverity, lossIntensity) {
        val calculated = calculateEstimatedLoss(
            cropType = selectedCrop,
            areaSqm = areaSqm,
            intensityPercent = lossIntensity,
            grassSeverity = grassSeverity
        )
        onCalculationChanged?.invoke(calculated)
        calculated
    }

    val cropList = listOf("Mais", "Gras / Wiese", "Weizen", "Kartoffeln", "Raps", "Gerste", "Zuckerrüben")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Main Display Card (Financial Result)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calculator_result_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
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
                        text = String.format(Locale.GERMANY, "%,.2f €", estimatedLoss),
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

        // Selection of Crop Type
        Text(
            text = "Fruchtart / Schadensbereich wählen",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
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
                            .menuAnchor()
                            .testTag("crop_dropdown_trigger")
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        cropList.forEach { crop ->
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
        }

        // Area Size Input (m²)
        OutlinedTextField(
            value = areaInput,
            onValueChange = { areaInput = it.filter { char -> char.isDigit() || char == '.' } },
            label = { Text("Beschädigte Fläche (in m²)") },
            placeholder = { Text("Zahl eingeben, z.B. 150") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("damaged_area_input"),
            singleLine = true
        )

        // Conditional inputs based on Crop Selection
        val isGrass = selectedCrop == "Gras / Wiese"

        if (isGrass) {
            // Grass fields: Grade of severity
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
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
                        listOf("Gering", "Mittel", "Schwer").forEach { level ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .selectable(
                                        selected = (level == grassSeverity),
                                        onClick = { grassSeverity = level },
                                        role = Role.RadioButton
                                    ),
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
            // General Field crops: Loss intensity percentage
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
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
                        modifier = Modifier.testTag("loss_slider")
                    )
                }
            }
        }

        // Informative Rates Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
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
                        text = "• Mais: ~0,65 €/m² (Dichte Erträge)\n" +
                               "• Kartoffeln: ~1,80 €/m² (Sehr wertvoll)\n" +
                               "• Weizen: ~0,45 €/m²\n" +
                               "• Raps: ~0,55 €/m²\n" +
                               "• Zuckerrüben: ~0,90 €/m²",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}
