package com.satisfyread.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.ui.feed.FeedScreen
import com.satisfyread.app.ui.settings.SettingsScreen
import com.satisfyread.app.ui.shelf.ShelfScreen
import com.satisfyread.app.ui.toc.TocScreen

object SatisfyReadDestinations {
    const val FEED = "feed"
    const val SHELF = "shelf"
    const val SETTINGS = "settings"
    const val TOC = "toc/{bookId}"

    fun toc(bookId: Long): String = "toc/$bookId"
}

@Composable
fun SatisfyReadNavHost(container: AppContainer) {
    val navController = rememberNavController()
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
