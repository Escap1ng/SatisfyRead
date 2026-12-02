package com.satisfyread.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// M3 粉调 tonal palette（seed #E91E63 方向），浅色为默认主题
val SatisfyReadLightColorScheme = lightColorScheme(
    primary = Color(0xFF8E4957),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9DE),
    onPrimaryContainer = Color(0xFF3A071D),
    secondary = Color(0xFF75565B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9DE),
    onSecondaryContainer = Color(0xFF2B1519),
    tertiary = Color(0xFF795831),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB7),
    onTertiaryContainer = Color(0xFF2B1700),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF22191A),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF22191A),
    surfaceVariant = Color(0xFFF3DDDF),
    onSurfaceVariant = Color(0xFF524345),
    outline = Color(0xFF847375),
    surfaceContainerLow = Color(0xFFFAEEEF),
    surfaceContainer = Color(0xFFF4E8E9),
    surfaceContainerHigh = Color(0xFFEEE3E4),
)

val SatisfyReadDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB2BE),
    onPrimary = Color(0xFF561D2C),
    primaryContainer = Color(0xFF723342),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = Color(0xFFE5BDC2),
    onSecondary = Color(0xFF43292E),
    secondaryContainer = Color(0xFF5B3F44),
    onSecondaryContainer = Color(0xFFFFD9DE),
    tertiary = Color(0xFFEABD8F),
    onTertiary = Color(0xFF452B08),
    tertiaryContainer = Color(0xFF5E411C),
    onTertiaryContainer = Color(0xFFFFDDB7),
    background = Color(0xFF1A1112),
    onBackground = Color(0xFFECDFDF),
    surface = Color(0xFF1A1112),
    onSurface = Color(0xFFECDFDF),
    surfaceVariant = Color(0xFF524345),
    onSurfaceVariant = Color(0xFFD6C2C4),
    outline = Color(0xFF9E8C8E),
    surfaceContainerLow = Color(0xFF22191A),
    surfaceContainer = Color(0xFF261D1E),
    surfaceContainerHigh = Color(0xFF312829),
)

// 玻璃悬浮层：单层 tint（haze backgroundColor 必须留 Transparent，勿叠加）
val NavGlassTintLight = Color(0x80FFF8F7)
val NavGlassTintDark = Color(0x801A1112)
val NavGlassBorderLight = Color(0x80FFFFFF)
val NavGlassBorderDark = Color(0x26FFFFFF)
val NavUnselectedLight = Color(0xFF524345)
val NavUnselectedDark = Color(0xFFD6C2C4)
val NavSelectedLabelLight = Color(0xFF8E4957)
val NavSelectedLabelDark = Color(0xFFFFFFFF)

// feed 播放条底（视频黑底上恒用深色玻璃）
val PlayerStripSurface = Color(0x801A1112)
