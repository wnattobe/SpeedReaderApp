package com.speedreader.app.presentation.main

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.speedreader.app.presentation.library.LibraryScreen
import com.speedreader.app.presentation.navigation.Screen
import com.speedreader.app.presentation.settings.SettingsScreen
import com.speedreader.app.presentation.training.EyeTrainingHomeScreen

sealed class BottomNavItem(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    object Library : BottomNavItem(
        Screen.Library.route,
        "Kitaplık",
        Icons.Filled.AutoStories,
        Icons.Outlined.AutoStories
    )
    object Recent : BottomNavItem(
        Screen.RecentBooks.route,
        "Okunanlar",
        Icons.Filled.History,
        Icons.Outlined.History
    )
    object Exercises : BottomNavItem(
        Screen.EyeTrainingHome.route,
        "Egzersizler",
        Icons.Filled.FitnessCenter,
        Icons.Outlined.FitnessCenter
    )
    object Settings : BottomNavItem(
        Screen.Settings.route,
        "Ayarlar",
        Icons.Filled.Settings,
        Icons.Outlined.Settings
    )
}

@Composable
fun MainScreen(rootNavController: NavController) {
    val bottomNavController = rememberNavController()
    val items = listOf(
        BottomNavItem.Library,
        BottomNavItem.Recent,
        BottomNavItem.Exercises,
        BottomNavItem.Settings
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                val navBackStackEntry by bottomNavController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                items.forEach { item ->
                    val isSelected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.title,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        selected = isSelected,
                        onClick = {
                            bottomNavController.navigate(item.route) {
                                popUpTo(bottomNavController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = bottomNavController,
            startDestination = Screen.Library.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Library.route) {
                LibraryScreen(navController = rootNavController, filterMode = "All")
            }
            composable(Screen.RecentBooks.route) {
                LibraryScreen(navController = rootNavController, filterMode = "Recent")
            }
            composable(Screen.Settings.route) {
                SettingsScreen(navController = rootNavController)
            }
            composable(Screen.EyeTrainingHome.route) {
                EyeTrainingHomeScreen(navController = rootNavController)
            }
        }
    }
}
