package com.satisfyread.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.ui.feed.FeedScreen
import com.satisfyread.app.ui.settings.SettingsScreen
import com.satisfyread.app.ui.shelf.ShelfScreen
import com.satisfyread.app.ui.toc.TocScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

object SatisfyReadDestinations {
    const val FEED = "feed"
    const val SHELF = "shelf"
    const val SETTINGS = "settings"
    const val TOC = "toc/{bookId}"

    fun toc(bookId: Long): String = "toc/$bookId"
}

fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun SatisfyReadNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val hazeState = remember { HazeState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val tabRoutes = remember { SatisfyReadTabs.items.map { it.route } }
    val showNavBar = currentRoute in tabRoutes

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().haze(hazeState)) {
            NavHost(
                navController = navController,
                startDestination = SatisfyReadDestinations.FEED,
                enterTransition = {
                    fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 6 }
                },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = {
                    fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 6 }
                },
            ) {
                composable(SatisfyReadDestinations.FEED) {
                    FeedScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.SHELF) {
                    ShelfScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.SETTINGS) {
                    SettingsScreen(container = container, navController = navController)
                }
                composable(
                    route = SatisfyReadDestinations.TOC,
                    arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
                ) { backStackEntry ->
                    TocScreen(
                        container = container,
                        navController = navController,
                        bookId = backStackEntry.arguments?.getLong("bookId") ?: 0L,
                    )
                }
            }
        }

        if (showNavBar) {
            FloatingNavBar(
                selectedRoute = currentRoute ?: SatisfyReadDestinations.FEED,
                hazeState = hazeState,
                onTabSelected = { route -> navController.navigateToTab(route) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}