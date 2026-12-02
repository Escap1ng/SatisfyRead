package com.satisfyread.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val SatisfyReadLightColorScheme = lightColorScheme(
    primary = Color(0xFF386A54),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBBF0D3),
    onPrimaryContainer = Color(0xFF002114),
    secondary = Color(0xFF4F6356),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D8),
    onSecondaryContainer = Color(0xFF0D1F15),
    tertiary = Color(0xFF3B6470),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBFE9F6),
    onTertiaryContainer = Color(0xFF001F27),
    background = Color(0xFFF6FBF3),
    onBackground = Color(0xFF181D19),
    surface = Color(0xFFF6FBF3),
    onSurface = Color(0xFF181D19),
    surfaceVariant = Color(0xFFDBE5DC),
    onSurfaceVariant = Color(0xFF404943),
    outline = Color(0xFF707973),
)

val SatisfyReadDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA0D4B9),
    onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF20503C),
    onPrimaryContainer = Color(0xFFBBF0D3),
    secondary = Color(0xFFB6CCBB),
    onSecondary = Color(0xFF213529),
    secondaryContainer = Color(0xFF364B3E),
    onSecondaryContainer = Color(0xFFD2E8D8),
    tertiary = Color(0xFFA3CDDA),
    onTertiary = Color(0xFF053641),
    tertiaryContainer = Color(0xFF214C57),
    onTertiaryContainer = Color(0xFFBFE9F6),
    background = Color(0xFF101511),
    onBackground = Color(0xFFDFE4DD),
    surface = Color(0xFF101511),
    onSurface = Color(0xFFDFE4DD),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFBFC9C1),
    outline = Color(0xFF8A938C),
)

// 悬浮导航栏：半透明深色底（毛玻璃唯一 tint 层，勿再叠加 backgroundColor）；选中圆底用 MaterialTheme.colorScheme.primary（主题色变量）
val FloatingNavSurface = Color(0xB3101511)
val FloatingNavUnselected = Color(0xFFBFC9C1)
val FloatingNavSelected = Color(0xFFFFFFFF)

// feed 播放条底
val PlayerStripSurface = Color(0x99101511)
