package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode

private val FuturisticNavyScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletDeep,
    onPrimaryContainer = VioletBright,
    secondary = CyanSecondary,
    onSecondary = NavyBg,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanSecondary,
    tertiary = RoseTertiary,
    onTertiary = NavyBg,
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
    tertiary = EmeraldSuccess,
    onTertiary = CyberBg,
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
    tertiary = RoseTertiary,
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
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AriyaTypography,
        shapes = AriyaShapes,
        content = content
    )
}
