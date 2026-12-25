package com.klimb.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

object Routes {
    const val TRAIN = "train"
    const val PLAN = "plan"
    const val OPTIONS = "options"
    const val WELCOME = "welcome"
    const val CLIMBING = "options/climbing"
    const val PROGRAM = "options/program"
    const val EQUIPMENT = "options/equipment"
    const val BACKUP = "options/backup"
    const val ABOUT = "options/about"
    const val TIMER = "timer"
    const val SESSION = "session/{week}/{day}"
    const val EXERCISE = "exercise/{week}/{day}/{index}"
    fun session(week: Int, day: Int) = "session/$week/$day"
    fun exercise(week: Int, day: Int, index: Int) = "exercise/$week/$day/$index"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.TRAIN, "Train", Icons.Filled.FitnessCenter),
    Tab(Routes.PLAN, "Plan", Icons.Filled.CalendarMonth),
    Tab(Routes.OPTIONS, "Options", Icons.Filled.Settings),
)

@Composable
fun KlimbNavHost(openTimer: Boolean, onTimerOpened: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    LaunchedEffect(openTimer) {
        if (openTimer) {
            nav.navigate(Routes.TIMER) { launchSingleTop = true }
            onTimerOpened()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            modifier = Modifier.testTag("tab-${tab.route}"),
                            selected = route == tab.route,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.TRAIN, modifier = Modifier.padding(padding)) {
            composable(Routes.TRAIN) {
                TrainingScreen(
                    onOpenSession = { week, day -> nav.navigate(Routes.session(week, day)) },
                    onOpenPlan = { nav.switchTab(Routes.PLAN) },
                    onSetupProfile = { nav.navigate(Routes.WELCOME) },
                    onOpenTrainingSettings = { nav.navigate(Routes.PROGRAM) },
                )
            }
            composable(
                Routes.SESSION,
                arguments = listOf(navArgument("week") { type = NavType.IntType }, navArgument("day") { type = NavType.IntType }),
            ) { entry ->
                val week = entry.arguments?.getInt("week") ?: 0
                val day = entry.arguments?.getInt("day") ?: 0
                SessionScreen(
                    week = week,
                    day = day,
                    onOpenExercise = { nav.navigate(Routes.exercise(week, day, it)) },
                    onOpenTimer = { nav.navigate(Routes.TIMER) { launchSingleTop = true } },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.EXERCISE,
                arguments = listOf(
                    navArgument("week") { type = NavType.IntType },
                    navArgument("day") { type = NavType.IntType },
                    navArgument("index") { type = NavType.IntType },
                ),
            ) { entry ->
                ExerciseScreen(
                    week = entry.arguments?.getInt("week") ?: 0,
                    day = entry.arguments?.getInt("day") ?: 0,
                    index = entry.arguments?.getInt("index") ?: 0,
                    onOpenTimer = { nav.navigate(Routes.TIMER) { launchSingleTop = true } },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.PLAN) {
                PlanScreen(onOpenSession = { week, day -> nav.navigate(Routes.session(week, day)) }, onSetupProfile = { nav.navigate(Routes.WELCOME) })
            }
            composable(Routes.OPTIONS) {
                OptionsScreen(
                    onOpenClimbing = { nav.navigate(Routes.CLIMBING) },
                    onOpenProgram = { nav.navigate(Routes.PROGRAM) },
                    onOpenEquipment = { nav.navigate(Routes.EQUIPMENT) },
                    onOpenBackup = { nav.navigate(Routes.BACKUP) },
                    onOpenAbout = { nav.navigate(Routes.ABOUT) },
                    onSetupProfile = { nav.navigate(Routes.WELCOME) },
                )
            }
            composable(Routes.WELCOME) { WelcomeScreen(onBack = { nav.popBackStack() }, onRestore = { nav.navigate(Routes.BACKUP) }) }
            composable(Routes.CLIMBING) { ClimbingSettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PROGRAM) { ProgramSettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.EQUIPMENT) { EquipmentSettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.BACKUP) { BackupScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.TIMER) { TimerScreen(onClose = { nav.popBackStack() }) }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
