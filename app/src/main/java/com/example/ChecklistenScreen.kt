package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ChecklistenScreen() {
    val scrollState = rememberScrollState()

    var check1 by remember { mutableStateOf(false) }
    var check2 by remember { mutableStateOf(false) }
    var check3 by remember { mutableStateOf(false) }
    var check4 by remember { mutableStateOf(false) }
    var check5 by remember { mutableStateOf(false) }
    var check6 by remember { mutableStateOf(false) }
    var check7 by remember { mutableStateOf(false) }
    var check8 by remember { mutableStateOf(false) }
    var check9 by remember { mutableStateOf(false) }

    val checkedCount = listOf(check1, check2, check3, check4, check5, check6, check7, check8, check9).count { it }
    val totalCount = 9
    val progress = checkedCount.toFloat() / totalCount.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Verfahrens-Checklisten",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Rechtliche Pflichten und behördliche Schritte präzise abarbeiten, um Fristsäumnisse beim Wildschadenersatz zu vermeiden.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Progress bar
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Fortschritt",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "$checkedCount von $totalCount erledigt",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                )
            }
        }

        // Section A
        Text("1. Fristen & Anmeldung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(8.dp)) {
                CheckItem(
                    title = "Wochenfrist einhalten",
                    description = "Wildschäden auf landwirtschaftlichen Kulturen müssen innerhalb einer Woche nach Bekanntwerden bei der Ortspolizeibehörde (Gemeinde-/Stadtverwaltung) angemeldet werden.",
                    checked = check1,
                    onCheckedChange = { check1 = it }
                )
                CheckItem(
                    title = "Eigentümernachweis & Flurstücke",
                    description = "Angabe der geschädigten Flurstücksnummern (Katasteramt) sowie Name des Pächters und Eigentümers bereitlegen.",
                    checked = check2,
                    onCheckedChange = { check2 = it }
                )
                CheckItem(
                    title = "Schadens-Zustand dokumentieren",
                    description = "Festhalten, ob es sich um einen Erstschaden, Folgeschaden oder Dauerschaden handelt.",
                    checked = check3,
                    onCheckedChange = { check3 = it }
                )
            }
        }

        // Section B
        Text("2. Beweissicherung vor Ort", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(8.dp)) {
                CheckItem(
                    title = "Fotos & Maßstab",
                    description = "Erstellen von Übersichtaufnahmen des Schadensfeldes & Nahaufnahmen (z.B. mit Zollstock zur Tiefenbestimmung von Wühlstellen).",
                    checked = check4,
                    onCheckedChange = { check4 = it }
                )
                CheckItem(
                    title = "Trittsiegel/Fährten sichern",
                    description = "Sind Trittsiegel von Schwarzwild (Schalenabdruck) oder Rotwild sichtbar? Eventuell Kot/Losung sichern/fotografieren.",
                    checked = check5,
                    onCheckedChange = { check5 = it }
                )
                CheckItem(
                    title = "Prüfung der Wildschadensverhütung",
                    description = "Sind vorhandene Schutzvorrichtungen (Elektrozäune, Flatterbänder) unbeschädigt und funktional? Wurde die Zaunspannung gemessen?",
                    checked = check6,
                    onCheckedChange = { check6 = it }
                )
            }
        }

        // Section C
        Text("3. Güteverhandlung & Einigung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(8.dp)) {
                CheckItem(
                    title = "Begehungstermin vereinbaren",
                    description = "Gütliche Einigung vor Ort mit dem geschädigten Landwirt und dem Jagdpächter anstreben.",
                    checked = check7,
                    onCheckedChange = { check7 = it }
                )
                CheckItem(
                    title = "Wildschadensschätzer laden",
                    description = "Scheitert ein gütlicher Vergleich, ist über die Gemeinde ein amtlich bestellter Schadensschätzer hinzuzuziehen.",
                    checked = check8,
                    onCheckedChange = { check8 = it }
                )
                CheckItem(
                    title = "Abnahmeprotokoll unterzeichnen",
                    description = "Unterzeichnung des Protokolls. Bei gütlicher Einigung ist dies für beide Parteien sofort rechtsverbindlich.",
                    checked = check9,
                    onCheckedChange = { check9 = it }
                )
            }
        }
    }
}

@Composable
fun CheckItem(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
