package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode

@Immutable
data class AriyaExtendedColors(
    val gold: Color,
    val goldLight: Color,
    val goldDeep: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorder: Color,
    val accentGlow: Color,
    val userBubbleStart: Color,
    val userBubbleEnd: Color,
    val screenBgTop: Color,
    val screenBgMid: Color,
    val screenBgBottom: Color,
    val pillNavSurface: Color,
    val isLight: Boolean
)

private val DarkNavyExtendedColors = AriyaExtendedColors(
    gold = GoldAccent,
    goldLight = GoldLight,
    goldDeep = GoldDeep,
    glassTop = Color(0xCC18254D),
    glassBottom = Color(0xDE0B1228),
    glassBorder = Color(0x663B4F8A),
    accentGlow = Color(0x55D4AF37),
    userBubbleStart = UserBubbleStart,
    userBubbleEnd = UserBubbleEnd,
    screenBgTop = NavyBg,
    screenBgMid = Color(0xFF0A1128),
    screenBgBottom = Color(0xFF050814),
    pillNavSurface = Color(0xEE0D1633),
    isLight = false
)

private val CyberCyanExtendedColors = AriyaExtendedColors(
    gold = GoldAccent,
    goldLight = GoldLight,
    goldDeep = GoldDeep,
    glassTop = Color(0xCC122B4B),
    glassBottom = Color(0xDE071424),
    glassBorder = Color(0x66255685),
    accentGlow = Color(0x5522D3EE),
    userBubbleStart = Color(0xFF0284C7),
    userBubbleEnd = Color(0xFFB4691E),
    screenBgTop = CyberBg,
    screenBgMid = Color(0xFF071629),
    screenBgBottom = CyberBg,
    pillNavSurface = Color(0xEE081A30),
    isLight = false
)

private val DaylightExtendedColors = AriyaExtendedColors(
    gold = LightGoldAccent,
    goldLight = GoldAccent,
    goldDeep = Color(0xFFFEF3C7),
    glassTop = Color(0xF5FFFFFF),
    glassBottom = Color(0xEDF1F5FC),
    glassBorder = Color(0x99CBD5E1),
    accentGlow = Color(0x33D4AF37),
    userBubbleStart = Color(0xFF6D28D9),
    userBubbleEnd = Color(0xFFB45309),
    screenBgTop = LightBg,
    screenBgMid = Color(0xFFEAF0FA),
    screenBgBottom = LightBg,
    pillNavSurface = Color(0xF5FFFFFF),
    isLight = true
)

val LocalAriyaColors = staticCompositionLocalOf { DarkNavyExtendedColors }

object AriyaTheme {
    val colors: AriyaExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAriyaColors.current
}

private val FuturisticNavyScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletDeep,
    onPrimaryContainer = VioletBright,
    secondary = CyanSecondary,
    onSecondary = NavyBg,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanSecondary,
    tertiary = GoldLight,
    onTertiary = NavyBg,
    tertiaryContainer = GoldDeep,
    onTertiaryContainer = GoldSoft,
    background = NavyBg,
    onBackground = TextPrimaryDark,
    surface = NavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = NavyOutline,
    error = CrimsonError,
    onError = Color.White
)

private val CyberCyanScheme = darkColorScheme(
    primary = CyanSecondary,
    onPrimary = CyberBg,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanSecondary,
    secondary = VioletBright,
    onSecondary = CyberBg,
    secondaryContainer = VioletDeep,
    onSecondaryContainer = VioletBright,
    tertiary = GoldLight,
    onTertiary = CyberBg,
    tertiaryContainer = GoldDeep,
    onTertiaryContainer = GoldSoft,
    background = CyberBg,
    onBackground = TextPrimaryDark,
    surface = CyberSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CyberSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = CyberOutline,
    error = CrimsonError,
    onError = Color.White
)

private val CleanDaylightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = LightGoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline,
    error = CrimsonError,
    onError = Color.White
)

val AriyaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AriyaTheme(
    themeMode: AppThemeMode = AppThemeMode.FUTURISTIC_NAVY,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.FUTURISTIC_NAVY -> FuturisticNavyScheme
        AppThemeMode.CYBER_CYAN -> CyberCyanScheme
        AppThemeMode.DAYLIGHT_CLEAN -> CleanDaylightScheme
    }
    val extendedColors = when (themeMode) {
        AppThemeMode.FUTURISTIC_NAVY -> DarkNavyExtendedColors
        AppThemeMode.CYBER_CYAN -> CyberCyanExtendedColors
        AppThemeMode.DAYLIGHT_CLEAN -> DaylightExtendedColors
    }

    CompositionLocalProvider(LocalAriyaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AriyaTypography,
            shapes = AriyaShapes,
            content = content
        )
    }
}
