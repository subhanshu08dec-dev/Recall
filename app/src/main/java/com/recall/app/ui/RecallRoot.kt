package com.recall.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
    Tab("topics", "Topics", Icons.Outlined.Bookmarks),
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
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barColor = if (dark) Color(0xFF2A2A2E).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)
    val selectedBg = if (dark) Color(0xFF151518) else MaterialTheme.colorScheme.primaryContainer
    val selected = if (dark) Color(0xFF4DA3FF) else MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = barColor,
            border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(6.dp)) {
                tabs.forEach { tab ->
                    val isSel = route == tab.route
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (isSel) selectedBg else Color.Transparent)
                            .clickable {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                            .semantics { contentDescription = tab.label }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(tab.icon, contentDescription = null, tint = if (isSel) selected else idle, modifier = Modifier.size(24.dp))
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSel) selected else idle,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
