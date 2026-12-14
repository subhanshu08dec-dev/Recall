package com.recall.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recall.app.data.ThemeMode
import com.recall.app.data.TopicEntity
import com.recall.app.ui.components.GlassAddButton
import com.recall.app.ui.components.GridBackdrop
import com.recall.app.ui.components.LiquidTabBar
import com.recall.app.ui.components.NavTab
import com.recall.app.ui.components.UpNextBar
import com.recall.app.ui.screens.CalendarScreen
import com.recall.app.ui.screens.EditTopicScreen
import com.recall.app.ui.screens.HomeScreen
import com.recall.app.ui.screens.ProgressScreen
import com.recall.app.ui.screens.SettingsScreen
import com.recall.app.ui.screens.TopicDetailScreen
import com.recall.app.ui.screens.TopicsScreen
import com.recall.app.ui.screens.rememberTopicActions
import com.recall.app.ui.theme.RecallTheme

private val tabs = listOf(
    NavTab("home", "Home", Icons.Rounded.Home),
    NavTab("topics", "Topics", Icons.Rounded.AutoStories),
    NavTab("calendar", "Calendar", Icons.Rounded.CalendarMonth),
    NavTab("progress", "Progress", Icons.Rounded.BarChart),
    NavTab("settings", "Settings", Icons.Rounded.Settings),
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

        val backdrop = rememberGraphicsLayer()
        val density = LocalDensity.current

        // ----- "Up next" queue: everything due today or overdue, most overdue first -----
        val active by vm.activeTopics.collectAsStateWithLifecycle()
        val today by vm.today.collectAsStateWithLifecycle()
        val actions = rememberTopicActions(vm, today)
        val queue = remember(active, today) {
            active.orEmpty()
                .filter { it.nextDue <= today }
                .sortedWith(compareBy({ it.nextDue }, { it.name.lowercase() }))
        }
        var upNextId by rememberSaveable { mutableStateOf<Long?>(null) }
        var upNextIndex by rememberSaveable { mutableIntStateOf(0) }
        // Keep showing the same topic; if it was just revised, the next one slides into its place.
        val upNextPos = queue.indexOfFirst { it.id == upNextId }
            .let { if (it >= 0) it else upNextIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)) }
        val upNext = queue.getOrNull(upNextPos)
        val showUpNext = isTab && upNext != null
        // While the pill animates away (nothing left to revise), keep showing the last topic.
        val lastUpNext = remember { mutableStateOf<TopicEntity?>(null) }
        if (upNext != null) lastUpNext.value = upNext

        // Room reserved for the floating glass controls, measured so it is always exact.
        var chromeHeightPx by remember { mutableIntStateOf(0) }
        val barSpace = if (isTab) with(density) { chromeHeightPx.toDp() } + 12.dp else 0.dp

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        // Record everything on screen so the glass can blur, bend and magnify it.
                        backdrop.record { this@drawWithContent.drawContent() }
                        drawLayer(backdrop)
                    },
            ) {
                GridBackdrop()
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = barSpace)) },
                ) { _ ->
                    val padding = PaddingValues(bottom = barSpace)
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

            // ----- Floating liquid-glass controls (drawn over the recorded screen) -----
            if (isTab) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { chromeHeightPx = it.height }
                        .navigationBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                ) {
                    AnimatedVisibility(
                        visible = showUpNext,
                        enter = fadeIn(tween(220)) +
                            slideInVertically(spring(dampingRatio = 0.8f, stiffness = 380f)) { it / 2 } +
                            scaleIn(spring(dampingRatio = 0.8f, stiffness = 380f), initialScale = 0.92f),
                        exit = fadeOut(tween(160)) +
                            slideOutVertically(tween(200)) { it / 2 } +
                            scaleOut(tween(200), targetScale = 0.92f),
                    ) {
                        val shown = upNext ?: lastUpNext.value ?: return@AnimatedVisibility
                        UpNextBar(
                            topic = shown,
                            position = upNextPos,
                            count = queue.size,
                            today = today,
                            backdrop = backdrop,
                            onOpen = { nav.navigate("topic/${shown.id}") { launchSingleTop = true } },
                            onRevise = { actions.revise(shown) },
                            onSkip = {
                                if (queue.size > 1) {
                                    val next = (upNextPos + 1) % queue.size
                                    upNextIndex = next
                                    upNextId = queue[next].id
                                }
                            },
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidTabBar(
                            tabs = tabs,
                            selected = tabs.indexOfFirst { it.route == route },
                            onSelect = { i ->
                                val target = tabs[i].route
                                if (target != nav.currentDestination?.route) {
                                    nav.navigate(target) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            backdrop = backdrop,
                            // Above the + button, so the lens can spill over it.
                            modifier = Modifier.weight(1f).zIndex(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassAddButton(backdrop = backdrop, onClick = { nav.navigate("edit") })
                    }
                }
            }
        }
    }
}
