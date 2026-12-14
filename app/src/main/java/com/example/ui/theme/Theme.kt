package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CatalogLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = MercadoAmber,
    onSecondary = Color.White,
    secondaryContainer = MercadoAmberContainer,
    onSecondaryContainer = OnMercadoAmberContainer,
    tertiary = ProfitEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ProfitEmeraldContainer,
    onTertiaryContainer = OnProfitEmeraldContainer,
    background = IceBackground,
    onBackground = DeepSlateText,
    surface = PureWhiteSurface,
    onSurface = DeepSlateText,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = MutedSlateText,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedContainer,
    onErrorContainer = OnDangerRedContainer
)

private val CatalogDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = CobaltPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = MercadoAmber,
    onSecondary = Color.White,
    secondaryContainer = OnMercadoAmberContainer,
    onSecondaryContainer = MercadoAmberContainer,
    tertiary = ProfitEmerald,
    onTertiary = Color.White,
    tertiaryContainer = OnProfitEmeraldContainer,
    onTertiaryContainer = ProfitEmeraldContainer,
    background = DarkBackground,
    onBackground = IceBackground,
    surface = DarkSurface,
    onSurface = IceBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SlateBorder,
    outline = DarkOutline,
    error = DangerRed,
    onError = Color.White
)

val RepuestoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun RepuestoTrackTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CatalogDarkColorScheme else CatalogLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RepuestoTypography,
        shapes = RepuestoShapes,
        content = content
    )
}
