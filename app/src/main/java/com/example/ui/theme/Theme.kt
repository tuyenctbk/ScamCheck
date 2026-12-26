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

private val LightColorScheme = lightColorScheme(
    primary = TealInkPrimary,
    onPrimary = Color.White,
    primaryContainer = TealInkContainer,
    onPrimaryContainer = OnTealInkContainer,
    secondary = AmberAccent,
    onSecondary = Color.White,
    secondaryContainer = AmberAccentContainer,
    onSecondaryContainer = OnAmberAccentContainer,
    background = WarmIvoryBackground,
    onBackground = SlateText,
    surface = WarmSurface,
    onSurface = SlateText,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = SlateTextMuted,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = VerdictRedSolid,
    onError = Color.White,
    errorContainer = VerdictRedContainerLight,
    onErrorContainer = VerdictRedOnContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = Color(0xFFF5B041),
    onSecondary = Color(0xFF2D1B00),
    secondaryContainer = Color(0xFF4A310B),
    onSecondaryContainer = Color(0xFFFFDEA8),
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF2B3740),
    error = Color(0xFFEF5350),
    onError = Color(0xFF420808),
    errorContainer = VerdictRedContainerDark,
    onErrorContainer = VerdictRedOnContainerDark
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class ScamVerdictColors(
    val redSolid: Color,
    val redContainer: Color,
    val redOnContainer: Color,
    val yellowSolid: Color,
    val yellowContainer: Color,
    val yellowOnContainer: Color,
    val greenSolid: Color,
    val greenContainer: Color,
    val greenOnContainer: Color,
    val offlineBadgeBg: Color,
    val offlineBadgeText: Color
)

val LocalVerdictColors = staticCompositionLocalOf {
    ScamVerdictColors(
        redSolid = VerdictRedSolid,
        redContainer = VerdictRedContainerLight,
        redOnContainer = VerdictRedOnContainerLight,
        yellowSolid = VerdictYellowSolid,
        yellowContainer = VerdictYellowContainerLight,
        yellowOnContainer = VerdictYellowOnContainerLight,
        greenSolid = VerdictGreenSolid,
        greenContainer = VerdictGreenContainerLight,
        greenOnContainer = VerdictGreenOnContainerLight,
        offlineBadgeBg = OfflineBadgeBgLight,
        offlineBadgeText = OfflineBadgeTextLight
    )
}

private val HighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFF0A2533),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCAE3ED),
    onPrimaryContainer = Color(0xFF051822),
    secondary = Color(0xFF8A3800),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFDE68A),
    onSecondaryContainer = Color(0xFF451A03),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEDEBE6),
    onSurfaceVariant = Color(0xFF1F2937),
    outline = Color(0xFF4B5563),
    outlineVariant = Color(0xFF6B7280),
    error = Color(0xFF991B1B),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A)
)

private val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC4ECFA),
    onPrimary = Color(0xFF04141D),
    primaryContainer = Color(0xFF194254),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFFFD166),
    onSecondary = Color(0xFF1F1200),
    secondaryContainer = Color(0xFF593B08),
    onSecondaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0C1216),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1B262E),
    onSurfaceVariant = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF64748B),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2B0000),
    errorContainer = Color(0xFF5C1111),
    onErrorContainer = Color(0xFFFFFFFF)
)

@Composable
fun ScamCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        highContrast && darkTheme -> HighContrastDarkColorScheme
        highContrast && !darkTheme -> HighContrastLightColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val verdictColors = if (darkTheme) {
        ScamVerdictColors(
            redSolid = if (highContrast) Color(0xFFFF6B6B) else Color(0xFFEF4444),
            redContainer = VerdictRedContainerDark,
            redOnContainer = if (highContrast) Color.White else VerdictRedOnContainerDark,
            yellowSolid = if (highContrast) Color(0xFFFBBF24) else Color(0xFFF59E0B),
            yellowContainer = VerdictYellowContainerDark,
            yellowOnContainer = if (highContrast) Color.White else VerdictYellowOnContainerDark,
            greenSolid = if (highContrast) Color(0xFF4ADE80) else Color(0xFF22C55E),
            greenContainer = VerdictGreenContainerDark,
            greenOnContainer = if (highContrast) Color.White else VerdictGreenOnContainerDark,
            offlineBadgeBg = OfflineBadgeBgDark,
            offlineBadgeText = if (highContrast) Color.White else OfflineBadgeTextDark
        )
    } else {
        ScamVerdictColors(
            redSolid = if (highContrast) Color(0xFF991B1B) else VerdictRedSolid,
            redContainer = VerdictRedContainerLight,
            redOnContainer = if (highContrast) Color(0xFF450A0A) else VerdictRedOnContainerLight,
            yellowSolid = if (highContrast) Color(0xFF92400E) else VerdictYellowSolid,
            yellowContainer = VerdictYellowContainerLight,
            yellowOnContainer = if (highContrast) Color(0xFF451A03) else VerdictYellowOnContainerLight,
            greenSolid = if (highContrast) Color(0xFF166534) else VerdictGreenSolid,
            greenContainer = VerdictGreenContainerLight,
            greenOnContainer = if (highContrast) Color(0xFF052E16) else VerdictGreenOnContainerLight,
            offlineBadgeBg = OfflineBadgeBgLight,
            offlineBadgeText = if (highContrast) Color.Black else OfflineBadgeTextLight
        )
    }

    CompositionLocalProvider(LocalVerdictColors provides verdictColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
