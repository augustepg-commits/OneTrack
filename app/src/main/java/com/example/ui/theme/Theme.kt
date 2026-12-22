package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class OneStockThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}

@Immutable
data class OneStockExtendedColors(
    val isDark: Boolean,
    val cardSurface: Color,
    val surfaceInput: Color,
    val topBarSurface: Color,
    val mediaSurface: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val badgeAvailableBg: Color,
    val badgeAvailableFg: Color,
    val badgeWarningBg: Color,
    val badgeWarningFg: Color,
    val badgeOutBg: Color,
    val badgeOutFg: Color,
    val aiAccent: Color,
    val aiContainer: Color,
    val onAiContainer: Color
)

private val LightOneStockExtended = OneStockExtendedColors(
    isDark = false,
    cardSurface = OneStockLightSurfaceContainerLowest,
    surfaceInput = OneStockLightSurfaceContainerLow,
    topBarSurface = OneStockLightSurfaceContainerLowest,
    mediaSurface = OneStockLightSurfaceContainerLow,
    success = OneStockSuccess,
    onSuccess = OneStockOnSuccess,
    successContainer = OneStockSuccessContainer,
    onSuccessContainer = OneStockOnSuccessContainer,
    warning = OneStockWarning,
    onWarning = OneStockOnWarning,
    warningContainer = OneStockWarningContainer,
    onWarningContainer = OneStockOnWarningContainer,
    badgeAvailableBg = OneStockSuccessContainer,
    badgeAvailableFg = OneStockOnSuccessContainer,
    badgeWarningBg = OneStockWarningContainer,
    badgeWarningFg = OneStockOnWarningContainer,
    badgeOutBg = OneStockLightErrorContainer,
    badgeOutFg = OneStockLightOnErrorContainer,
    aiAccent = OneStockLightAiAccent,
    aiContainer = OneStockLightAiContainer,
    onAiContainer = OneStockLightOnAiContainer
)

private val DarkOneStockExtended = OneStockExtendedColors(
    isDark = true,
    cardSurface = OneStockDarkSurfaceContainerLow,
    surfaceInput = OneStockDarkSurfaceContainer,
    topBarSurface = OneStockDarkSurfaceContainerLow,
    mediaSurface = OneStockDarkSurfaceContainer,
    success = OneStockDarkSuccess,
    onSuccess = OneStockDarkOnSuccess,
    successContainer = OneStockDarkSuccessContainer,
    onSuccessContainer = OneStockDarkOnSuccessContainer,
    warning = OneStockDarkWarning,
    onWarning = OneStockDarkOnWarning,
    warningContainer = OneStockDarkWarningContainer,
    onWarningContainer = OneStockDarkOnWarningContainer,
    badgeAvailableBg = OneStockDarkSuccessContainer,
    badgeAvailableFg = OneStockDarkOnSuccessContainer,
    badgeWarningBg = OneStockDarkWarningContainer,
    badgeWarningFg = OneStockDarkOnWarningContainer,
    badgeOutBg = OneStockDarkErrorContainer,
    badgeOutFg = OneStockDarkOnErrorContainer,
    aiAccent = OneStockDarkAiAccent,
    aiContainer = OneStockDarkAiContainer,
    onAiContainer = OneStockDarkOnAiContainer
)

val LocalOneStockColors = staticCompositionLocalOf { LightOneStockExtended }

private val OneStockDarkColorScheme = darkColorScheme(
    primary = OneStockDarkPrimary,
    onPrimary = OneStockDarkOnPrimary,
    primaryContainer = OneStockDarkPrimaryContainer,
    onPrimaryContainer = OneStockDarkOnPrimaryContainer,
    secondary = OneStockDarkSecondary,
    onSecondary = OneStockDarkOnSecondary,
    secondaryContainer = OneStockDarkSecondaryContainer,
    onSecondaryContainer = OneStockDarkOnSecondaryContainer,
    tertiary = OneStockDarkTertiary,
    onTertiary = OneStockDarkOnTertiary,
    tertiaryContainer = OneStockDarkTertiaryContainer,
    onTertiaryContainer = OneStockDarkOnTertiaryContainer,
    error = OneStockDarkError,
    onError = OneStockDarkOnError,
    errorContainer = OneStockDarkErrorContainer,
    onErrorContainer = OneStockDarkOnErrorContainer,
    background = OneStockDarkBackground,
    onBackground = OneStockDarkOnBackground,
    surface = OneStockDarkSurface,
    onSurface = OneStockDarkOnSurface,
    surfaceVariant = OneStockDarkSurfaceVariant,
    onSurfaceVariant = OneStockDarkOnSurfaceVariant,
    surfaceContainerLowest = OneStockDarkSurfaceContainerLowest,
    surfaceContainerLow = OneStockDarkSurfaceContainerLow,
    surfaceContainer = OneStockDarkSurfaceContainer,
    surfaceContainerHigh = OneStockDarkSurfaceContainerHigh,
    surfaceContainerHighest = OneStockDarkSurfaceContainerHighest,
    outline = OneStockDarkOutline,
    outlineVariant = OneStockDarkOutlineVariant,
    inverseSurface = OneStockDarkInverseSurface,
    inverseOnSurface = OneStockDarkInverseOnSurface,
    inversePrimary = OneStockDarkInversePrimary
)

private val OneStockLightColorScheme = lightColorScheme(
    primary = OneStockLightPrimary,
    onPrimary = OneStockLightOnPrimary,
    primaryContainer = OneStockLightPrimaryContainer,
    onPrimaryContainer = OneStockLightOnPrimaryContainer,
    secondary = OneStockLightSecondary,
    onSecondary = OneStockLightOnSecondary,
    secondaryContainer = OneStockLightSecondaryContainer,
    onSecondaryContainer = OneStockLightOnSecondaryContainer,
    tertiary = OneStockLightTertiary,
    onTertiary = OneStockLightOnTertiary,
    tertiaryContainer = OneStockLightTertiaryContainer,
    onTertiaryContainer = OneStockLightOnTertiaryContainer,
    error = OneStockLightError,
    onError = OneStockLightOnError,
    errorContainer = OneStockLightErrorContainer,
    onErrorContainer = OneStockLightOnErrorContainer,
    background = OneStockLightBackground,
    onBackground = OneStockLightOnBackground,
    surface = OneStockLightSurface,
    onSurface = OneStockLightOnSurface,
    surfaceVariant = OneStockLightSurfaceVariant,
    onSurfaceVariant = OneStockLightOnSurfaceVariant,
    surfaceContainerLowest = OneStockLightSurfaceContainerLowest,
    surfaceContainerLow = OneStockLightSurfaceContainerLow,
    surfaceContainer = OneStockLightSurfaceContainer,
    surfaceContainerHigh = OneStockLightSurfaceContainerHigh,
    surfaceContainerHighest = OneStockLightSurfaceContainerHighest,
    outline = OneStockLightOutline,
    outlineVariant = OneStockLightOutlineVariant,
    inverseSurface = OneStockLightInverseSurface,
    inverseOnSurface = OneStockLightInverseOnSurface,
    inversePrimary = OneStockLightInversePrimary
)

val RepuestoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RepuestoTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) OneStockDarkColorScheme else OneStockLightColorScheme
    val extendedColors = if (darkTheme) DarkOneStockExtended else LightOneStockExtended

    CompositionLocalProvider(LocalOneStockColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RepuestoTypography,
            shapes = RepuestoShapes,
            content = content
        )
    }
}
