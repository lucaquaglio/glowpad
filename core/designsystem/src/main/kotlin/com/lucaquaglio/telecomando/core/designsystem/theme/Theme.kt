package com.lucaquaglio.telecomando.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorScheme = darkColorScheme(
    primary = TelecomandoColors.Text,
    onPrimary = TelecomandoColors.Ink,
    secondary = TelecomandoColors.Accent,
    onSecondary = TelecomandoColors.Ink,
    background = TelecomandoColors.Ink,
    onBackground = TelecomandoColors.Text,
    surface = TelecomandoColors.Ink,
    onSurface = TelecomandoColors.Text,
    surfaceContainer = TelecomandoColors.Surface,
    surfaceContainerLow = TelecomandoColors.TabBar,
    surfaceContainerHigh = TelecomandoColors.SurfacePressed,
    surfaceVariant = TelecomandoColors.Surface,
    onSurfaceVariant = TelecomandoColors.TextMuted,
    outline = TelecomandoColors.Outline,
    outlineVariant = TelecomandoColors.Outline,
    error = TelecomandoColors.GlowCoral,
    onError = TelecomandoColors.Ink,
)

private val TelecomandoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/** App theme. The app is dark-only, matching the approved mock. */
@Composable
fun TelecomandoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        typography = TelecomandoTypography,
        shapes = TelecomandoShapes,
        content = content,
    )
}
