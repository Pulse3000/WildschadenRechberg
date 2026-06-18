package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Dynamically request notification permissions on Android 13+ (Tiramisu API 33)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val permissionCheck = androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionCheck != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        setContent {
            MyApplicationTheme {
                MainScreen(mainViewModel, chatViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(mainViewModel: MainViewModel, chatViewModel: ChatViewModel) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"

    val drawerItems = listOf(
        DrawerItem("home", "Startseite", Icons.Filled.Home),
        DrawerItem("wildschaeden", "Wildschäden", Icons.Filled.List),
        DrawerItem("neuer_schaden", "Neuer Schaden", Icons.Filled.AddCircle),
        DrawerItem("assistent", "KI Assistent", Icons.Filled.Chat),
        DrawerItem("karte", "Karte", Icons.Filled.Map),
        DrawerItem("abschuesse", "Abschüsse", Icons.Filled.Assessment),
        DrawerItem("sichtungen", "Sichtungen", Icons.Filled.Visibility),
        DrawerItem("checklisten", "Checklisten", Icons.Filled.Checklist),
        DrawerItem("kalkulator", "Kalkulator", Icons.Filled.Calculate),
        DrawerItem("statistiken", "Statistiken", Icons.Filled.BarChart),
        DrawerItem("offline_sync", "Offline Sync", Icons.Filled.Sync),
        DrawerItem("paechter", "Pächter Kanban", Icons.Filled.ViewKanban),
        DrawerItem("admin", "Admin", Icons.Filled.Settings)
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Wildschaden App",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                HorizontalDivider()
                drawerItems.forEach { item ->
                    NavigationDrawerItem(
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) },
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo("home")
                                launchSingleTop = true
                            }
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(drawerItems.find { it.route == currentRoute }?.label ?: "Wildschaden") },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menu")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.padding(innerPadding)
            ) {
                composable("home") { HomeScreen(mainViewModel, navController) }
                composable("wildschaeden") { WildschaedenListScreen(mainViewModel, navController) }
                composable("neuer_schaden") { NeuerSchadenScreen(mainViewModel, navController) }
                composable("assistent") { ChatScreen(chatViewModel) }
                composable("karte") { MapScreen(mainViewModel) }
                composable("abschuesse") { AbschuesseScreen(mainViewModel) }
                composable("sichtungen") { SichtungenScreen(mainViewModel) }
                composable("checklisten") { ChecklistenScreen() }
                composable("kalkulator") { KalkulatorScreen() }
                composable("statistiken") { StatistikenScreen(mainViewModel) }
                composable("offline_sync") { OfflineSyncScreen() }
                composable("paechter") { PaechterKanbanScreen(mainViewModel) }
                composable("admin") { AdminEinstellungenScreen(mainViewModel) }
            }
        }
    }
}

data class DrawerItem(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun PlaceholderScreen(title: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Text(text = "Die Seite '$title' ist in Entwicklung.", style = MaterialTheme.typography.titleMedium)
    }
}
