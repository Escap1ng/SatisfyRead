package com.satisfyread.app.ui.navigation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.satisfyread.app.ui.theme.LocalIsDarkTheme
import com.satisfyread.app.ui.theme.NavGlassTintDark
import com.satisfyread.app.ui.theme.NavGlassTintLight
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

// 页签顶栏：与底部胶囊同一玻璃语言（单层主题 tint + 模糊）
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val hazeState = LocalHazeState.current
    val isDark = LocalIsDarkTheme.current
    val glassModifier = hazeState?.let { state ->
        Modifier.hazeChild(state) {
            style = HazeStyle(
                backgroundColor = Color.Transparent,
                tint = HazeTint(if (isDark) NavGlassTintDark else NavGlassTintLight),
                blurRadius = 20.dp,
            )
        }
    } ?: Modifier
    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        modifier = modifier.then(glassModifier),
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    )
}
