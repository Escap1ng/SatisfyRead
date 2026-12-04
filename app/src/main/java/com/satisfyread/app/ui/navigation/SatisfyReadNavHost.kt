package com.satisfyread.app.ui.navigation

import android.app.Activity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.HomeTab
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.VideoTabMode
import com.satisfyread.app.playback.tts.TtsPlaybackBus
import com.satisfyread.app.ui.player.PlayerScreen
import com.satisfyread.app.ui.reader.ReaderScreen
import com.satisfyread.app.ui.settings.AboutSettingsScreen
import com.satisfyread.app.ui.settings.AppearanceSettingsScreen
import com.satisfyread.app.ui.settings.ReadingSettingsScreen
import com.satisfyread.app.ui.settings.SettingsScreen
import com.satisfyread.app.ui.settings.VideoSettingsScreen
import com.satisfyread.app.ui.shelf.ShelfScreen
import com.satisfyread.app.ui.theme.LocalIsDarkTheme
import com.satisfyread.app.ui.theme.Motion
import com.satisfyread.app.ui.tts.LocalTtsController
import com.satisfyread.app.ui.tts.openBook
import com.satisfyread.app.ui.videos.VideoLibraryScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.flow.first

object SatisfyReadDestinations {
    const val SHELF = "shelf"
    const val VIDEOS = "videos"
    const val SETTINGS = "settings"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_READING = "settings/reading"
    const val SETTINGS_VIDEO = "settings/video"
    const val SETTINGS_ABOUT = "settings/about"
    const val READER = "reader/{bookId}"
    const val PLAYER = "player/{videoId}"

    fun reader(bookId: Long): String = "reader/$bookId"
    fun player(videoId: Long): String = "player/$videoId"
}

fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

// 页签切换保持最简：只做短交叉淡入淡出
// 页签是首页级（带底部导航），其余为二级页
private fun isTabRoute(route: String?): Boolean =
    SatisfyReadTabs.items.any { it.route == route }

// from 是页签、to 是二级页
private fun isSubPageEntry(from: String?, to: String?): Boolean =
    isTabRoute(from) && !isTabRoute(to)

@Composable
fun SatisfyReadNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val hazeState = remember { HazeState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val tabRoutes = remember { SatisfyReadTabs.items.map { it.route } }
    val showNavBar = currentRoute in tabRoutes

    // 启动页面设置需在 NavHost 建图前读到，避免先落在书架再跳转
    var startRoute by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        startRoute = when (container.settingsRepository.settings.first().homeTab) {
            HomeTab.SHELF -> SatisfyReadDestinations.SHELF
            HomeTab.VIDEOS -> SatisfyReadDestinations.VIDEOS
        }
    }

    // 冷启动续读：不论落在哪个页签，恢复上次阅读位置的音频
    val controller = LocalTtsController.current
    var coldStartResumed by remember { mutableStateOf(false) }
    LaunchedEffect(controller) {
        if (coldStartResumed || controller == null) return@LaunchedEffect
        coldStartResumed = true
        if (TtsPlaybackBus.state.value.bookId != 0L) return@LaunchedEffect
        val progress = container.settingsRepository.settings.first().progress ?: return@LaunchedEffect
        controller.openBook(progress.bookId, progress.chapterIndex, progress.sentenceIndex)
    }

    // 系统栏图标对比度：浅色主题用深色图标，视频播放面（黑底）恒用浅色图标
    val settings by container.settingsRepository.settings
        .collectAsStateWithLifecycle(initialValue = ReaderSettings())
    val view = LocalView.current
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val isVideoSurface = currentRoute == SatisfyReadDestinations.PLAYER ||
        (currentRoute == SatisfyReadDestinations.VIDEOS && settings.videoTabMode == VideoTabMode.FEED)
    DisposableEffect(isDark, isVideoSurface) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightBars = !isDark && !isVideoSurface
        controller?.isAppearanceLightStatusBars = lightBars
        controller?.isAppearanceLightNavigationBars = lightBars
        onDispose { }
    }

    val resolvedStart = startRoute
    if (resolvedStart == null) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().haze(hazeState)) {
            NavHost(
                navController = navController,
                startDestination = resolvedStart,
                // 页签之间短淡化；二级页从右侧整页切入、返回时向右退出
                enterTransition = {
                    if (isSubPageEntry(initialState.destination.route, targetState.destination.route)) {
                        slideInHorizontally(tween(Motion.SUBPAGE_MS)) { it }
                    } else {
                        fadeIn(tween(Motion.TAB_MS))
                    }
                },
                exitTransition = {
                    when {
                        isSubPageEntry(initialState.destination.route, targetState.destination.route) ->
                            ExitTransition.None
                        else -> fadeOut(tween(Motion.TAB_MS))
                    }
                },
                popEnterTransition = {
                    if (isSubPageEntry(targetState.destination.route, initialState.destination.route)) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(Motion.TAB_MS))
                    }
                },
                popExitTransition = {
                    if (isSubPageEntry(targetState.destination.route, initialState.destination.route)) {
                        slideOutHorizontally(tween(Motion.SUBPAGE_MS)) { it }
                    } else {
                        fadeOut(tween(Motion.TAB_MS))
                    }
                },
            ) {
                composable(SatisfyReadDestinations.SHELF) {
                    ShelfScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.VIDEOS) {
                    if (settings.videoTabMode == VideoTabMode.FEED) {
                        PlayerScreen(container = container, navController = navController)
                    } else {
                        VideoLibraryScreen(container = container, navController = navController)
                    }
                }
                composable(SatisfyReadDestinations.SETTINGS) {
                    SettingsScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.SETTINGS_APPEARANCE) {
                    AppearanceSettingsScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.SETTINGS_READING) {
                    ReadingSettingsScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.SETTINGS_VIDEO) {
                    VideoSettingsScreen(container = container, navController = navController)
                }
                composable(SatisfyReadDestinations.SETTINGS_ABOUT) {
                    AboutSettingsScreen(container = container, navController = navController)
                }
                composable(
                    route = SatisfyReadDestinations.READER,
                    arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
                ) { entry ->
                    ReaderScreen(
                        container = container,
                        navController = navController,
                        bookId = entry.arguments?.getLong("bookId") ?: 0L,
                    )
                }
                composable(
                    route = SatisfyReadDestinations.PLAYER,
                    arguments = listOf(navArgument("videoId") { type = NavType.LongType }),
                ) { entry ->
                    PlayerScreen(
                        container = container,
                        navController = navController,
                        startVideoId = entry.arguments?.getLong("videoId"),
                    )
                }
            }
        }

        if (showNavBar) {
            FloatingNavBar(
                selectedRoute = currentRoute ?: SatisfyReadDestinations.SHELF,
                hazeState = hazeState,
                onTabSelected = { route -> navController.navigateToTab(route) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}