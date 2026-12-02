package com.satisfyread.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.satisfyread.app.R
import com.satisfyread.app.ui.theme.LocalIsDarkTheme
import com.satisfyread.app.ui.theme.Motion
import com.satisfyread.app.ui.theme.NavGlassBorderDark
import com.satisfyread.app.ui.theme.NavGlassBorderLight
import com.satisfyread.app.ui.theme.NavGlassTintDark
import com.satisfyread.app.ui.theme.NavGlassTintLight
import com.satisfyread.app.ui.theme.NavUnselectedDark
import com.satisfyread.app.ui.theme.NavUnselectedLight
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

private val BarHeight = 64.dp
private val BarRadius = 32.dp
private val IndicatorHeight = 56.dp
private val IndicatorInset = 4.dp

data class FloatingNavItem(val route: String, val label: String, @DrawableRes val iconRes: Int)

object SatisfyReadTabs {
    val items = listOf(
        FloatingNavItem(SatisfyReadDestinations.SHELF, "书架", R.drawable.ic_nav_shelf),
        FloatingNavItem(SatisfyReadDestinations.VIDEOS, "视频", R.drawable.ic_nav_home),
        FloatingNavItem(SatisfyReadDestinations.SETTINGS, "设置", R.drawable.ic_nav_settings),
    )
}

@Composable
fun FloatingNavBar(
    selectedRoute: String,
    hazeState: HazeState,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val glassTint = if (isDark) NavGlassTintDark else NavGlassTintLight
    val glassBorder = if (isDark) NavGlassBorderDark else NavGlassBorderLight
    val unselectedColor = if (isDark) NavUnselectedDark else NavUnselectedLight
    val items = SatisfyReadTabs.items
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .fillMaxWidth()
            .height(BarHeight)
            .shadow(8.dp, RoundedCornerShape(BarRadius))
            .clip(RoundedCornerShape(BarRadius))
            .hazeChild(hazeState) {
                style = HazeStyle(
                    // 背景留空，只叠一层主题 tint，保证模糊内容透得出来
                    backgroundColor = Color.Transparent,
                    tint = HazeTint(glassTint),
                    blurRadius = 28.dp,
                )
            }
            .border(BorderStroke(1.dp, glassBorder), RoundedCornerShape(BarRadius)),
    ) {
        val itemWidthPx = constraints.maxWidth.toFloat() / items.size
        val insetPx = with(LocalDensity.current) { IndicatorInset.toPx() }
        val indicatorWidth = maxWidth / items.size - IndicatorInset * 2
        val indicatorX by animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = Motion.navIndicator(),
            label = "navIndicatorX",
        )

        // 选中项的主题色胶囊底（罩住图标+文字整项）：平滑位移过渡
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 4.dp)
                .width(indicatorWidth)
                .height(IndicatorHeight)
                .graphicsLayer {
                    translationX = indicatorX * itemWidthPx + insetPx
                }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val interactionSource = remember(item.route) { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.95f else 1f,
                    animationSpec = Motion.press(),
                    label = "navPress",
                )
                val pressGlow by animateFloatAsState(
                    targetValue = if (pressed) 0.12f else 0f,
                    animationSpec = tween(Motion.GLOW_MS),
                    label = "navGlow",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(Color.White.copy(alpha = pressGlow))
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTabSelected(item.route)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(item.iconRes),
                                contentDescription = item.label,
                                modifier = Modifier.size(22.dp),
                                tint = if (selected) Color.White else unselectedColor,
                            )
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else unselectedColor,
                        )
                    }
                }
            }
        }
    }
}