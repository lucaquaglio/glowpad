package com.lucaquaglio.telecomando.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Colour tokens from the approved mock (design/Main.dc.html, design/Connect.dc.html). */
object TelecomandoColors {
    // Neutrals
    val Ink = Color(0xFF17151F)
    val Surface = Color(0xFF221F2C)
    val SurfacePressed = Color(0xFF2E2A3A)
    val SurfaceSelected = Color(0xFF3A2E4A)
    val TabBar = Color(0xFF1C1A25)
    val Outline = Color(0xFF34303F)
    val Text = Color(0xFFF2EFF7)
    val TextMuted = Color(0xFFA9A3B8)
    val Disabled = Color(0xFF4A4558)
    val ScreenOff = Color(0xFF0A090D)

    // Status
    val Connected = Color(0xFF2ED3B7)
    val Standby = Color(0xFF6E6880)
    val Accent = Color(0xFFFFB089)

    // Ambilight glows
    val GlowOrange = Color(0xFFFF7A3D)
    val GlowCyan = Color(0xFF2EC5D3)
    val GlowViolet = Color(0xFF9B5CFF)
    val GlowMagenta = Color(0xFFD14BFF)
    val GlowBlue = Color(0xFF3D8BFF)
    val GlowCoral = Color(0xFFFF4D6D)
    val GlowAmber = Color(0xFFF5B95A)

    // App brand colours for shortcuts
    // Labels on these use pure white: Netflix red 4.6:1, YouTube's darker red 5.9:1.
    val BrandLabel = Color(0xFFFFFFFF)
    val Netflix = Color(0xFFE50914)
    val YouTube = Color(0xFFCC0000)
    val PrimeVideo = Color(0xFF1F9BDE)
    val PrimeVideoText = Color(0xFF0B1A26)

    // TV screen gradient while on
    val ScreenGradient = listOf(Color(0xFF3A2A4F), Color(0xFF1F3A4A), Color(0xFF4A2B22))
}
