package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = CobaltPrimary,
    onPrimary = StudioOnPrimary,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = MercadoAmber,
    onSecondary = StudioOnAmber,
    secondaryContainer = MercadoAmberContainer,
    onSecondaryContainer = OnMercadoAmberContainer,
    tertiary = ProfitEmerald,
    onTertiary = StudioOnEmerald,
    tertiaryContainer = ProfitEmeraldContainer,
    onTertiaryContainer = OnProfitEmeraldContainer,
    background = StudioCanvas,
    onBackground = StudioTextPrimary,
    surface = StudioIsland,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioIslandElevated,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioCanvas,
    surfaceContainerLow = StudioInputSurface,
    surfaceContainer = StudioIsland,
    surfaceContainerHigh = StudioIslandElevated,
    surfaceContainerHighest = Color(0xFF262C38),
    outline = StudioBorderStrong,
    outlineVariant = StudioBorder,
    error = DangerRed,
    onError = StudioOnDanger,
    errorContainer = DangerRedContainer,
    onErrorContainer = OnDangerRedContainer
)

private val StudioLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = Color(0xFFB06000),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF422006),
    tertiary = Color(0xFF137333),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6F4EA),
    onTertiaryContainer = Color(0xFF0D4E23),
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightIsland,
    onSurface = LightTextPrimary,
    surfaceVariant = LightIslandElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = Color(0xFFD93025),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF601410)
)

val RepuestoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RepuestoTrackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RepuestoTypography,
        shapes = RepuestoShapes,
        content = content
    )
}
