package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Google AI Studio / Android Studio Islands / Antigravity Obsidian Surfaces
val StudioCanvas = Color(0xFF0E1014)
val StudioIsland = Color(0xFF171A21)
val StudioIslandElevated = Color(0xFF1F242E)
val StudioInputSurface = Color(0xFF141820)
val StudioLogoSurface = Color(0xFF000000)
val StudioBorder = Color(0xFF2B313D)
val StudioBorderStrong = Color(0xFF3C4454)

// Text Hierarchy
val StudioTextPrimary = Color(0xFFE8EAED)
val StudioTextSecondary = Color(0xFF9AA0A6)
val StudioTextMuted = Color(0xFF747B84)

// Primary Periwinkle Blue (Google AI Studio / Gemini)
val CobaltPrimary = Color(0xFF8AB4F8)
val CobaltPrimaryVibrant = Color(0xFFA8C7FA)
val StudioOnPrimary = Color(0xFF062E6F)
val CobaltContainer = Color(0xFF152A4A)
val OnCobaltContainer = Color(0xFFD3E3FD)

// Gemini / Antigravity Violet-Cyan Accents
val StudioViolet = Color(0xFFC4B5FD)
val StudioOnViolet = Color(0xFF24144E)
val StudioVioletContainer = Color(0xFF251E42)
val OnStudioVioletContainer = Color(0xFFE9DDFF)
val StudioCyan = Color(0xFF67E8F9)

// Semantic Accents (Google Dark Tonal)
val MercadoAmber = Color(0xFFF6C358)
val StudioOnAmber = Color(0xFF382602)
val MercadoAmberContainer = Color(0xFF33270D)
val OnMercadoAmberContainer = Color(0xFFFDE39C)

val ProfitEmerald = Color(0xFF6DD58C)
val StudioOnEmerald = Color(0xFF052E16)
val ProfitEmeraldContainer = Color(0xFF103221)
val OnProfitEmeraldContainer = Color(0xFFA8F0BE)

val DangerRed = Color(0xFFF28B82)
val StudioOnDanger = Color(0xFF4D110D)
val DangerRedContainer = Color(0xFF3D1719)
val OnDangerRedContainer = Color(0xFFFFDAD6)

// Light fallback tokens (Google Material 3 Light)
val LightCanvas = Color(0xFFF8F9FA)
val LightIsland = Color(0xFFFFFFFF)
val LightIslandElevated = Color(0xFFF1F3F4)
val LightBorder = Color(0xFFDADCE0)
val LightPrimary = Color(0xFF1A73E8)
val LightPrimaryContainer = Color(0xFFD2E3FC)
val LightOnPrimaryContainer = Color(0xFF041E49)
val LightTextPrimary = Color(0xFF202124)
val LightTextSecondary = Color(0xFF5F6368)

val StudioGeminiBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFF8AB4F8),
        Color(0xFFA78BFA),
        Color(0xFF67E8F9)
    )
)

val StudioHeroBackdropBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF131926),
        Color(0xFF0E1014)
    )
)
