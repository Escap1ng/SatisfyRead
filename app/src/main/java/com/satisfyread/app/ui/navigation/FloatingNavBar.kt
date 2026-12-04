package com.satisfyread.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

private val BarHeight = 56.dp
private val BarRadius = 28.dp
private val IndicatorHeight = 50.dp
private val IndicatorInset = 4.dp
private const val LONG_PRESS_GROW_MS = 350L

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
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(BarHeight)
            .shadow(8.dp, RoundedCornerShape(BarRadius))
            .clip(RoundedCornerShape(BarRadius))
            .hazeChild(hazeState) {
                style = HazeStyle(
                    // 背景留空，只叠一层主题 tint，保证模糊内容透得出来
                    backgroundColor = Color.Transparent,
                    tint = HazeTint(glassTint),
                    blurRadius = 30.dp,
                )
            }
            // 顶部反光：玻璃面靠光感立起来
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (isDark) 0.04f else 0.06f),
                    0.6f to Color.Transparent,
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(glassBorder.copy(alpha = 0.95f), glassBorder.copy(alpha = 0.3f)),
                ),
                shape = RoundedCornerShape(BarRadius),
            ),
    ) {
        val itemWidthPx = constraints.maxWidth.toFloat() / items.size
        val insetPx = with(LocalDensity.current) { IndicatorInset.toPx() }
        val indicatorWidth = maxWidth / items.size - IndicatorInset * 2
        val lastFraction = (items.size - 1).toFloat()
        val indicatorX = remember { Animatable(selectedIndex.toFloat()) }
        var indicatorReady by remember { mutableStateOf(false) }
        var dragFraction by remember { mutableStateOf<Float?>(null) }
        var grownIndex by remember { mutableIntStateOf(-1) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(selectedIndex) {
            // 首帧直接落位，之后才做弹性位移，避免冷启动看到滑入
            if (!indicatorReady) {
                indicatorReady = true
                indicatorX.snapTo(selectedIndex.toFloat())
            } else {
                indicatorX.animateTo(selectedIndex.toFloat(), Motion.navIndicator())
            }
        }
        // 液态感：跟随手指拖动、按速度拉伸/压扁、长按选中项放大
        // 选中项的主题色胶囊底（罩住图标+文字整项）：液态位移 + 镜面高光
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 3.dp)
                .width(indicatorWidth)
                .height(IndicatorHeight)
                .graphicsLayer {
                    val dragging = dragFraction != null
                    translationX = (dragFraction ?: indicatorX.value) * itemWidthPx + insetPx
                    val stretch = if (dragging) {
                        0.06f
                    } else {
                        (abs(indicatorX.velocity) / 40f).coerceAtMost(0.12f)
                    }
                    val grow = if (grownIndex == selectedIndex) 0.08f else 0f
                    scaleX = 1f + stretch + grow
                    scaleY = 1f - (if (dragging) 0f else stretch * 0.6f) + grow
                }
                .clip(CircleShape)
                // 玻璃气泡：对角淡染（左上受光、右下更深）+ 柔和高光
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.13f),
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.38f else 0.30f),
                        ),
                        start = Offset.Zero,
                        end = Offset(
                            with(LocalDensity.current) { indicatorWidth.toPx() },
                            with(LocalDensity.current) { IndicatorHeight.toPx() },
                        ),
                    ),
                )
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.White.copy(alpha = if (isDark) 0.10f else 0.30f),
                            0.55f to Color.White.copy(alpha = if (isDark) 0.03f else 0.08f),
                            1f to Color.Transparent,
                        ),
                        center = Offset(
                            with(LocalDensity.current) { indicatorWidth.toPx() * 0.32f },
                            with(LocalDensity.current) { IndicatorHeight.toPx() * 0.24f },
                        ),
                        radius = with(LocalDensity.current) { IndicatorHeight.toPx() * 1.1f },
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.30f else 0.60f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                        ),
                    ),
                    shape = CircleShape,
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(itemWidthPx, selectedIndex) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragFraction = (offset.x / itemWidthPx - 0.5f).coerceIn(0f, lastFraction)
                        },
                        onHorizontalDrag = { _, amount ->
                            val current = dragFraction
                            if (current != null) {
                                dragFraction = (current + amount / itemWidthPx).coerceIn(0f, lastFraction)
                            }
                        },
                        onDragEnd = {
                            val from = dragFraction
                            if (from != null) {
                                dragFraction = null
                                val target = from.roundToInt().coerceIn(0, items.lastIndex)
                                scope.launch {
                                    indicatorX.snapTo(from)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (target != selectedIndex) {
                                        onTabSelected(items[target].route)
                                    } else {
                                        indicatorX.animateTo(target.toFloat(), Motion.navIndicator())
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            val from = dragFraction
                            if (from != null) {
                                dragFraction = null
                                scope.launch {
                                    indicatorX.snapTo(from)
                                    indicatorX.animateTo(selectedIndex.toFloat(), Motion.navIndicator())
                                }
                            }
                        },
                    )
                },
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val interactionSource = remember(item.route) { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                var grown by remember(item.route) { mutableStateOf(false) }
                LaunchedEffect(pressed) {
                    if (pressed) {
                        // 长按约 350ms 后放大，松手落到该页签
                        delay(LONG_PRESS_GROW_MS)
                        grown = true
                        grownIndex = index
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    } else {
                        grown = false
                        if (grownIndex == index) grownIndex = -1
                    }
                }
                val itemScale by animateFloatAsState(
                    targetValue = when {
                        grown -> 1.16f
                        pressed -> 0.95f
                        else -> 1f
                    },
                    animationSpec = Motion.press(),
                    label = "navItemScale",
                )
                val pressGlow by animateFloatAsState(
                    targetValue = when {
                        grown -> 0.24f
                        pressed -> 0.12f
                        else -> 0f
                    },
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
                            scaleX = itemScale
                            scaleY = itemScale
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
                            modifier = Modifier.size(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(item.iconRes),
                                contentDescription = item.label,
                                modifier = Modifier.size(20.dp),
                                tint = if (selected) MaterialTheme.colorScheme.primary else unselectedColor,
                            )
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else unselectedColor,
                        )
                    }
                }
            }
        }
    }
}