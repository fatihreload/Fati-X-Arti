package com.fatix.arti.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fatix.arti.camera.CameraScreen
import com.fatix.arti.conversation.ConversationScreen
import com.fatix.arti.history.HistoryScreen
import com.fatix.arti.offline.OfflineScreen
import com.fatix.arti.settings.SettingsScreen
import com.fatix.arti.translation.TranslateScreen

private data class Dest(val route: String, val label: String, val icon: ImageVector)

private val bottomDests = listOf(
    Dest("translate", "Terjemah", Icons.Filled.Translate),
    Dest("conversation", "Percakapan", Icons.Filled.Forum),
    Dest("camera", "Kamera", Icons.Filled.CameraAlt),
    Dest("history", "Riwayat", Icons.Filled.History),
    Dest("settings", "Pengaturan", Icons.Filled.Settings),
)

private fun NavController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    Scaffold(
        bottomBar = {
            if (bottomDests.any { it.route == current }) {
                NavigationBar {
                    bottomDests.forEach { d ->
                        NavigationBarItem(
                            selected = current == d.route,
                            onClick = { nav.goTab(d.route) },
                            icon = { androidx.compose.material3.Icon(d.icon, d.label) },
                            label = { Text(d.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { pad ->
        NavHost(
            navController = nav, startDestination = "translate", modifier = Modifier.padding(pad).imePadding(),
            enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(150)) },
            popEnterTransition = { fadeIn(tween(220)) }, popExitTransition = { fadeOut(tween(150)) },
        ) {
            composable("translate") { TranslateScreen(onOpenCamera = { nav.goTab("camera") }, onOpenModels = { nav.navigate("offline") }) }
            composable("conversation") { ConversationScreen() }
            composable("camera") { CameraScreen(onOpenModels = { nav.navigate("offline") }) }
            composable("history") { HistoryScreen() }
            composable("settings") { SettingsScreen(onOpenModels = { nav.navigate("offline") }) }
            composable("offline") { OfflineScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
