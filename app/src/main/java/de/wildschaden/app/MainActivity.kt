package de.wildschaden.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.wildschaden.app.map.OsmCacheManager
import de.wildschaden.app.notification.DamageNotificationService
import de.wildschaden.app.ui.screens.AbschuesseScreen
import de.wildschaden.app.ui.screens.AdminEinstellungenScreen
import de.wildschaden.app.ui.screens.ChatScreen
import de.wildschaden.app.ui.screens.ChecklistenScreen
import de.wildschaden.app.ui.screens.HomeScreen
import de.wildschaden.app.ui.screens.KalkulatorScreen
import de.wildschaden.app.ui.screens.MapScreen
import de.wildschaden.app.ui.screens.NeuerSchadenScreen
import de.wildschaden.app.ui.screens.OfflineSyncScreen
import de.wildschaden.app.ui.screens.PaechterKanbanScreen
import de.wildschaden.app.ui.screens.SchadensradiusTrackerScreen
import de.wildschaden.app.ui.screens.SichtungenScreen
import de.wildschaden.app.ui.screens.StatistikenScreen
import de.wildschaden.app.ui.screens.WildschaedenListScreen
import de.wildschaden.app.ui.theme.WildschadenTheme
import de.wildschaden.app.ui.viewmodel.ChatViewModel
import de.wildschaden.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Immutable
data class DrawerItem(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

@Immutable
private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val AppDrawerItems: List<DrawerItem> = listOf(
    DrawerItem("home", R.string.nav_home, Icons.Filled.Home),
    DrawerItem("gps_tracking", R.string.nav_gps_tracking, Icons.AutoMirrored.Filled.DirectionsWalk),
    DrawerItem("wildschaeden", R.string.nav_damages, Icons.AutoMirrored.Filled.List),
    DrawerItem("neuer_schaden", R.string.nav_new_damage, Icons.Filled.AddCircle),
    DrawerItem("karte", R.string.nav_map, Icons.Filled.Map),
    DrawerItem("paechter", R.string.nav_kanban, Icons.Filled.ViewKanban),
    DrawerItem("kalkulator", R.string.nav_calculator, Icons.Filled.Calculate),
    DrawerItem("sichtungen", R.string.nav_sightings, Icons.Filled.Visibility),
    DrawerItem("checklisten", R.string.nav_checklists, Icons.Filled.Checklist),
    DrawerItem("assistent", R.string.nav_assistant, Icons.AutoMirrored.Filled.Chat),
    DrawerItem("statistiken", R.string.nav_statistics, Icons.Filled.BarChart),
    DrawerItem("abschuesse", R.string.nav_harvests, Icons.Filled.Assessment),
    DrawerItem("offline_sync", R.string.nav_offline_sync, Icons.Filled.Sync),
    DrawerItem("wildkameras", R.string.nav_wildkameras, Icons.Filled.Visibility),
    DrawerItem("admin", R.string.nav_admin, Icons.Filled.Settings)
)

private val AppBottomNavItems: List<BottomNavItem> = listOf(
    BottomNavItem("home", "Übersicht", Icons.Filled.Home),
    BottomNavItem("wildschaeden", "Schäden", Icons.AutoMirrored.Filled.List),
    BottomNavItem("karte", "Karte", Icons.Filled.Map),
    BottomNavItem("paechter", "Pächter", Icons.Filled.ViewKanban),
    BottomNavItem("offline_sync", "Offline", Icons.Filled.Sync)
)

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional user decision */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF),
                darkScrim = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)
            )
        )
        OsmCacheManager.initialize(this)
        DamageNotificationService.createNotificationChannel(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            WildschadenTheme {
                WildschadenAppShell(
                    mainViewModel = mainViewModel,
                    chatViewModel = chatViewModel
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WildschadenAppShell(
    mainViewModel: MainViewModel,
    chatViewModel: ChatViewModel
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"

    val navigateToRoute: (String) -> Unit = remember(navController) {
        { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentRoute != "karte" && currentRoute != "gps_tracking",
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                            .semantics(mergeDescendants = true) { heading() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo_rechberg),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_brand_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.app_brand_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))

                    AppDrawerItems.forEach { item ->
                        NavigationDrawerItem(
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.labelRes)) },
                            selected = currentRoute == item.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                if (currentRoute != item.route) {
                                    navigateToRoute(item.route)
                                }
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.semantics(mergeDescendants = true) {}
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.app_logo_rechberg),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_brand_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.app_brand_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { navigateToRoute("admin") }) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Admin-Einstellungen öffnen"
                            )
                        }
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Filled.Menu,
                                contentDescription = "Navigationsmenü öffnen"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            },
            bottomBar = {
                NavigationBar {
                    AppBottomNavItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { navigateToRoute(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                composable("home") {
                    HomeScreen(viewModel = mainViewModel, navController = navController)
                }
                composable("gps_tracking") {
                    SchadensradiusTrackerScreen(
                        viewModel = mainViewModel,
                        navController = navController
                    )
                }
                composable("wildschaeden") {
                    WildschaedenListScreen(viewModel = mainViewModel, navController = navController)
                }
                composable("neuer_schaden") {
                    NeuerSchadenScreen(viewModel = mainViewModel, navController = navController)
                }
                composable("karte") {
                    MapScreen(viewModel = mainViewModel, navController = navController)
                }
                composable("paechter") {
                    PaechterKanbanScreen(viewModel = mainViewModel)
                }
                composable("kalkulator") {
                    KalkulatorScreen(viewModel = mainViewModel, navController = navController)
                }
                composable("sichtungen") {
                    SichtungenScreen(viewModel = mainViewModel)
                }
                composable("checklisten") {
                    ChecklistenScreen(viewModel = mainViewModel)
                }
                composable("assistent") {
                    ChatScreen(viewModel = chatViewModel)
                }
                composable("statistiken") {
                    StatistikenScreen(viewModel = mainViewModel)
                }
                composable("abschuesse") {
                    AbschuesseScreen(viewModel = mainViewModel)
                }
                composable("offline_sync") {
                    OfflineSyncScreen(viewModel = mainViewModel)
                }
                composable("wildkameras") {
                    de.wildschaden.app.ui.screens.WildkameraScreen(
                        viewModel = mainViewModel,
                        navController = navController
                    )
                }
                composable("admin") {
                    AdminEinstellungenScreen(viewModel = mainViewModel)
                }
            }
        }
    }
}
