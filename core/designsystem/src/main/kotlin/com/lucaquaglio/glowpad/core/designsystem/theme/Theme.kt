package com.lucaquaglio.glowpad.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorScheme = darkColorScheme(
    primary = GlowpadColors.Text,
    onPrimary = GlowpadColors.Ink,
    secondary = GlowpadColors.Accent,
    onSecondary = GlowpadColors.Ink,
    background = GlowpadColors.Ink,
    onBackground = GlowpadColors.Text,
    surface = GlowpadColors.Ink,
    onSurface = GlowpadColors.Text,
    surfaceContainer = GlowpadColors.Surface,
    surfaceContainerLow = GlowpadColors.TabBar,
    surfaceContainerHigh = GlowpadColors.SurfacePressed,
    surfaceVariant = GlowpadColors.Surface,
    onSurfaceVariant = GlowpadColors.TextMuted,
    outline = GlowpadColors.Outline,
    outlineVariant = GlowpadColors.Outline,
    error = GlowpadColors.GlowCoral,
    onError = GlowpadColors.Ink,
)

private val GlowpadShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/** App theme. The app is dark-only, matching the approved mock. */
@Composable
fun GlowpadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        typography = GlowpadTypography,
        shapes = GlowpadShapes,
        content = content,
    )
}
