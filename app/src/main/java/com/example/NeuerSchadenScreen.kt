package com.example

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

@Composable
fun NeuerSchadenScreen(viewModel: MainViewModel, navController: NavController) {
    var type by remember { mutableStateOf("") }
    var animal by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Neuen Wildschaden melden", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = type,
            onValueChange = { type = it },
            label = { Text("Art des Schadens (z.B. Wiesenschaden)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = animal,
            onValueChange = { animal = it },
            label = { Text("Tierart (z.B. Schwarzwild)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text("Ort (Flurstück, Beschreibung)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Zusätzliche Notizen") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )
        
        Spacer(Modifier.height(24.dp))
        
        Button(
            onClick = {
                viewModel.addReport(
                    type = type.ifBlank { "Unbekannt" },
                    animal = animal.ifBlank { "Unbekannt" },
                    location = location.ifBlank { "Unbekannt" },
                    notes = notes
                )
                navController.popBackStack()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Schaden Speichern")
        }
    }
}
