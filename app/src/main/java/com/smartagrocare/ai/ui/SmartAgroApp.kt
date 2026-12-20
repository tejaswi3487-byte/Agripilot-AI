package com.smartagrocare.ai.ui

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartagrocare.ai.R

private data class TabItem(val route: String, val labelRes: Int, val icon: ImageVector)

private val TABS = listOf(
    TabItem("scan", R.string.tab_scan, Icons.Filled.PhotoCamera),
    TabItem("history", R.string.tab_history, Icons.Filled.History),
    TabItem("advisory", R.string.tab_advisory, Icons.Filled.MenuBook),
    TabItem("settings", R.string.tab_settings, Icons.Filled.Settings),
)

@Composable
fun SmartAgroApp(languageTag: String) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "scan"
    val showBottomBar = !currentRoute.startsWith("result") && !currentRoute.startsWith("history/")
    val density = LocalDensity.current

    fun goToScanTab() {
        navController.navigate("scan") {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                // Tab labels stay at a fixed size, so XL font size does not wrap or clip them.
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                    TABS.forEach { tab ->
                        val label = stringResource(tab.labelRes)
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = label, modifier = Modifier.size(28.dp)) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                )
                            },
                            alwaysShowLabel = true,
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "scan",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable("scan") {
                ScanScreen(
                    languageTag = languageTag,
                    onImageReady = { path -> navController.navigate("result/${Uri.encode(path)}") },
                )
            }
            composable(
                route = "result/{path}",
                arguments = listOf(navArgument("path") { type = NavType.StringType }),
            ) { entry ->
                val encoded = entry.arguments?.getString("path") ?: ""
                ResultScreen(
                    imagePath = Uri.decode(encoded),
                    languageTag = languageTag,
                    onGetAdvisory = {
                        navController.navigate("advisory") {
                            popUpTo("scan") { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onRetake = { navController.popBackStack() },
                )
            }
            composable("history") {
                HistoryScreen(
                    languageTag = languageTag,
                    onStartScan = { goToScanTab() },
                    onOpenScan = { id -> navController.navigate("history/$id") },
                )
            }
            composable(
                route = "history/{scanId}",
                arguments = listOf(navArgument("scanId") { type = NavType.LongType }),
            ) { entry ->
                val scanId = entry.arguments?.getLong("scanId") ?: 0L
                HistoryDetailScreen(
                    scanId = scanId,
                    languageTag = languageTag,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("advisory") {
                AdvisoryTabScreen(
                    languageTag = languageTag,
                    onStartScan = { goToScanTab() },
                )
            }
            composable("settings") {
                SettingsScreen(languageTag = languageTag)
            }
        }
    }
}
