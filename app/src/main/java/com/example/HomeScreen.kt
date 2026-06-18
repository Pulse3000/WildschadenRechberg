package com.example

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

@Composable
fun HomeScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Willkommen!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Die Wildschaden App für Rechberg & Umgebung",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(Modifier.height(24.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth().height(180.dp),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(Modifier.fillMaxSize()) {
               Image(
                   painter = painterResource(id = R.drawable.forest_hero_1781741451186),
                   contentDescription = "Wald in Rechberg",
                   contentScale = ContentScale.Crop,
                   modifier = Modifier.fillMaxSize()
               )
               Box(
                   modifier = Modifier
                       .fillMaxSize()
                       .background(Color.Black.copy(alpha = 0.3f))
               )
               Text(
                   "Rechberg", 
                   color = Color.White, 
                   modifier = Modifier.padding(16.dp).align(androidx.compose.ui.Alignment.BottomStart), 
                   style = MaterialTheme.typography.headlineSmall,
                   fontWeight = FontWeight.Bold
               )
            }
        }
        
        Spacer(Modifier.height(32.dp))
        Text("Schnellzugriff", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DashboardButton(
                icon = Icons.Filled.Add,
                label = "Neuer Schaden",
                modifier = Modifier.weight(1f)
            ) { navController.navigate("neuer_schaden") }
            Spacer(Modifier.width(16.dp))
            DashboardButton(
                icon = Icons.Filled.List,
                label = "Meldungen",
                modifier = Modifier.weight(1f)
            ) { navController.navigate("wildschaeden") }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
             DashboardButton(
                icon = Icons.Filled.Chat,
                label = "KI Assistent",
                modifier = Modifier.weight(1f)
            ) { navController.navigate("assistent") }
            Spacer(Modifier.width(16.dp))
            Spacer(Modifier.weight(1f)) // empty space to align
        }
    }
}

@Composable
fun DashboardButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier
            .height(100.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}
