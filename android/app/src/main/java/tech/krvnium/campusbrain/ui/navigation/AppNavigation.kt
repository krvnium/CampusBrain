package tech.krvnium.campusbrain.ui.navigation

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import tech.krvnium.campusbrain.ui.attendance.AttendanceScreen
import tech.krvnium.campusbrain.ui.chat.ChatScreen
import tech.krvnium.campusbrain.ui.inbox.InboxRoute
import tech.krvnium.campusbrain.ui.planner.PlannerScreen
import tech.krvnium.campusbrain.ui.settings.SettingsScreen
import tech.krvnium.campusbrain.ui.theme.ThemeMode

@Composable
fun AppNavigation(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                AppDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                            )
                        },
                        label = { Text(destination.label) },
                        alwaysShowLabel = false,
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.INBOX.route,
            modifier = Modifier.consumeWindowInsets(innerPadding),
        ) {
            composable(AppDestination.INBOX.route) {
                InboxRoute(contentPadding = innerPadding)
            }
            composable(AppDestination.CHAT.route) {
                ChatScreen(
                    contentPadding = innerPadding,
                    onOpenSettings = { navController.navigate(AppDestination.SETTINGS.route) },
                    onOpenInbox = { navController.navigate(AppDestination.INBOX.route) },
                )
            }
            composable(AppDestination.PLANNER.route) {
                PlannerScreen(contentPadding = innerPadding)
            }
            composable(AppDestination.ATTENDANCE.route) {
                AttendanceScreen(contentPadding = innerPadding)
            }
            composable(AppDestination.SETTINGS.route) {
                SettingsScreen(
                    contentPadding = innerPadding,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
            }
        }
    }
}
