package com.pilgerradar.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pilgerradar.ui.screens.ChatScreen
import com.pilgerradar.ui.screens.EtappenScreen
import com.pilgerradar.ui.screens.MapScreen
import com.pilgerradar.ui.screens.ProfileScreen
import com.pilgerradar.ui.screens.RouteSelectScreen
import com.pilgerradar.ui.screens.SettingsScreen
import com.pilgerradar.ui.theme.PilgerColors

sealed class Screen(val route: String) {
    data object Map         : Screen("map")
    data object Chat        : Screen("chat")
    data object Etappen     : Screen("etappen")
    data object Profile     : Screen("profile")
    data object Settings    : Screen("settings")
    data object RouteSelect : Screen("route_select")
}

data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Screen.Map,      "Karte",   Icons.Default.Map),
    BottomNavItem(Screen.Chat,     "Chat",    Icons.Default.Chat),
    BottomNavItem(Screen.Etappen,  "Etappen", Icons.Default.List),
    BottomNavItem(Screen.Profile,  "Profil",  Icons.Default.AccountCircle),
    BottomNavItem(Screen.Settings, "Info",    Icons.Default.Settings)
)

// Top-level routes that show the bottom bar
private val bottomBarRoutes = setOf(
    Screen.Map.route,
    Screen.Chat.route,
    Screen.Etappen.route,
    Screen.Profile.route,
    Screen.Settings.route
)

@Composable
fun PilgerNavGraph(
    navController: NavHostController = rememberNavController()
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute   = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in bottomBarRoutes

    Scaffold(
        containerColor = PilgerColors.Dark,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = PilgerColors.Dark.copy(alpha = 0.97f),
                    contentColor   = PilgerColors.GoldLight
                ) {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.screen.route
                        NavigationBarItem(
                            selected  = selected,
                            onClick   = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState    = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector        = item.icon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text       = item.label,
                                    fontSize   = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor   = PilgerColors.Gold,
                                selectedTextColor   = PilgerColors.Gold,
                                indicatorColor      = PilgerColors.Gold.copy(alpha = 0.15f),
                                unselectedIconColor = PilgerColors.Stone,
                                unselectedTextColor = PilgerColors.Stone
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController    = navController,
            startDestination = Screen.Map.route,
            modifier         = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Map.route) {
                MapScreen(
                    onOpenChat     = { navController.navigate(Screen.Chat.route) },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) },
                    onSelectRoute  = { navController.navigate(Screen.RouteSelect.route) }
                )
            }
            composable(Screen.Chat.route) {
                ChatScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Etappen.route) {
                EtappenScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Profile.route) {
                ProfileScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Settings.route) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.RouteSelect.route) {
                RouteSelectScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
