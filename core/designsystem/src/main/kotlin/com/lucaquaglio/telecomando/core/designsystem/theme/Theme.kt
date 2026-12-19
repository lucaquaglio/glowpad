package com.lucaquaglio.telecomando.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF17151F)
private val Surface = Color(0xFF221F2C)
private val OnInk = Color(0xFFF2EFF7)
private val Muted = Color(0xFFA9A3B8)
private val Outline = Color(0xFF34303F)

private val TelecomandoColors = darkColorScheme(
    primary = OnInk,
    onPrimary = Ink,
    background = Ink,
    onBackground = OnInk,
    surface = Surface,
    onSurface = OnInk,
    onSurfaceVariant = Muted,
    outline = Outline,
)

/** App theme. The app is dark-only, matching the approved mock. */
@Composable
fun TelecomandoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TelecomandoColors, content = content)
}
