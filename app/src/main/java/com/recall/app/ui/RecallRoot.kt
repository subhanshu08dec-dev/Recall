package com.recall.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recall.app.data.ThemeMode
import com.recall.app.ui.screens.CalendarScreen
import com.recall.app.ui.screens.EditTopicScreen
import com.recall.app.ui.screens.HomeScreen
import com.recall.app.ui.screens.ProgressScreen
import com.recall.app.ui.screens.SettingsScreen
import com.recall.app.ui.screens.TopicDetailScreen
import com.recall.app.ui.screens.TopicsScreen
import com.recall.app.ui.components.GridBackdrop
import com.recall.app.ui.theme.RecallTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Outlined.Home),
    Tab("topics", "My Topics", Icons.Outlined.Bookmarks),
    Tab("calendar", "Calendar", Icons.Outlined.CalendarMonth),
    Tab("progress", "Progress", Icons.Outlined.Insights),
    Tab("settings", "Settings", Icons.Outlined.Settings),
)

@Composable
fun RecallRoot(pendingTopic: Long?, onTopicConsumed: () -> Unit) {
    val vm: RecallViewModel = viewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        else -> isSystemInDarkTheme()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }

    RecallTheme(darkTheme = dark) {
        val nav = rememberNavController()
        val snackbar = remember { SnackbarHostState() }
        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route
        val isTab = tabs.any { it.route == route }

        LaunchedEffect(Unit) {
            vm.messages.collect { snackbar.showSnackbar(it) }
        }
        val graphReady = backStack != null
        LaunchedEffect(pendingTopic, graphReady) {
            if (pendingTopic != null && graphReady) {
                nav.navigate("topic/$pendingTopic") { launchSingleTop = true }
                onTopicConsumed()
            }
        }

        Box(Modifier.fillMaxSize()) {
        GridBackdrop()
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                if (route == "home" || route == "topics") {
                    ExtendedFloatingActionButton(
                        onClick = { nav.navigate("edit") },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text("Add topic") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            },
            bottomBar = {
                if (isTab) BottomBar(nav, route)
            },
        ) { padding ->
            val openTopic: (Long) -> Unit = { id -> nav.navigate("topic/$id") }
            NavHost(
                navController = nav,
                startDestination = "home",
                enterTransition = { fadeIn(tween(180)) },
                exitTransition = { fadeOut(tween(120)) },
            ) {
                composable("home") {
                    HomeScreen(vm, padding, onOpenTopic = openTopic, onAdd = { nav.navigate("edit") })
                }
                composable("topics") { TopicsScreen(vm, padding, onOpenTopic = openTopic) }
                composable("calendar") { CalendarScreen(vm, padding, onOpenTopic = openTopic) }
                composable("progress") { ProgressScreen(vm, padding) }
                composable("settings") { SettingsScreen(vm, padding) }
                composable(
                    "topic/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: return@composable
                    TopicDetailScreen(
                        vm, id,
                        onBack = { nav.popBackStack() },
                        onEdit = { nav.navigate("edit?id=$it") },
                    )
                }
                composable(
                    "edit?id={id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id")?.takeIf { it > 0 }
                    EditTopicScreen(vm, id, onDone = { nav.popBackStack() })
                }
            }
        }
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.97f), tonalElevation = 0.dp) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = route == tab.route,
                onClick = {
                    nav.navigate(tab.route) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        }
    }
}
