package de.wildschaden.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.wildschaden.app.ui.viewmodel.MainViewModel

private data class ChecklistEntry(
    val id: String,
    val title: String,
    val description: String
)

private data class ChecklistSection(
    val heading: String,
    val items: List<ChecklistEntry>
)

private val checklistSections = listOf(
    ChecklistSection(
        heading = "1. Fristen & Anmeldung",
        items = listOf(
            ChecklistEntry(
                id = "c1",
                title = "Wochenfrist einhalten",
                description = "Wildschäden auf landwirtschaftlichen Kulturen müssen innerhalb einer Woche nach Bekanntwerden bei der zuständigen Gemeinde-/Stadtverwaltung angemeldet werden."
            ),
            ChecklistEntry(
                id = "c2",
                title = "Eigentümernachweis & Flurstücke",
                description = "Geschädigte Flurstücksnummern (Katasteramt) sowie Namen des Bewirtschafters und Jagdpächters bereitlegen."
            ),
            ChecklistEntry(
                id = "c3",
                title = "Schadens-Zustand dokumentieren",
                description = "Festhalten, ob es sich um einen Erstschaden, Folgeschaden oder Dauerschaden handelt."
            )
        )
    ),
    ChecklistSection(
        heading = "2. Beweissicherung vor Ort",
        items = listOf(
            ChecklistEntry(
                id = "c4",
                title = "Fotos & Maßstab",
                description = "Übersichtsaufnahmen des Schadensfeldes und Nahaufnahmen (z.B. mit Zollstock zur Tiefenbestimmung von Wühlstellen) anfertigen."
            ),
            ChecklistEntry(
                id = "c5",
                title = "Trittsiegel/Fährten sichern",
                description = "Trittsiegel von Schwarzwild (Schalenabdruck) oder Rotwild sowie Losung fotografisch sichern."
            ),
            ChecklistEntry(
                id = "c6",
                title = "Prüfung der Wildschadensverhütung",
                description = "Vorhandene Schutzvorrichtungen (Elektrozäune, Flatterbänder) und Zaunspannung prüfen und protokollieren."
            )
        )
    ),
    ChecklistSection(
        heading = "3. Güteverhandlung & Einigung",
        items = listOf(
            ChecklistEntry(
                id = "c7",
                title = "Begehungstermin vereinbaren",
                description = "Gütliche Einigung vor Ort zwischen geschädigtem Landwirt und Jagdpächter anstreben."
            ),
            ChecklistEntry(
                id = "c8",
                title = "Wildschadensschätzer laden",
                description = "Scheitert ein gütlicher Vergleich, über die Gemeinde einen amtlich bestellten Wildschadensschätzer hinzuziehen."
            ),
            ChecklistEntry(
                id = "c9",
                title = "Abnahmeprotokoll unterzeichnen",
                description = "Unterzeichnung des Einigungs- bzw. Schätzprotokolls durch die beteiligten Parteien."
            )
        )
    )
)

@Composable
fun ChecklistenScreen(viewModel: MainViewModel) {
    val scrollState = rememberScrollState()
    val checkedIds by viewModel.checkedChecklistIds.collectAsState()

    val totalCount = remember { checklistSections.sumOf { it.items.size } }
    val checkedCount = remember(checkedIds) {
        checklistSections.sumOf { sec -> sec.items.count { it.id in checkedIds } }
    }
    val progress = remember(checkedCount, totalCount) {
        if (totalCount > 0) checkedCount.toFloat() / totalCount.toFloat() else 0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Verfahrens-Checklisten", style = MaterialTheme.typography.titleLarge)
        Text(
            "Rechtliche Pflichten und behördliche Schritte strukturiert abarbeiten, um Fristversäumnisse beim Wildschadensersatz zu vermeiden.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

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

        checklistSections.forEach { section ->
            Text(section.heading, style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp)) {
                    section.items.forEach { entry ->
                        val isChecked = entry.id in checkedIds
                        ChecklistRow(
                            title = entry.title,
                            description = entry.description,
                            checked = isChecked,
                            onCheckedChange = { viewModel.toggleChecklistItem(entry.id, it) }
                        )
                    }
                }
            }
        }

        if (checkedCount > 0) {
            OutlinedButton(
                onClick = { viewModel.resetChecklist() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Checkliste zurücksetzen")
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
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
