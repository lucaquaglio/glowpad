package com.lucaquaglio.telecomando.feature.ambilight

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.network.ambilight.TvColor

/** The fixed colors in the mock. */
@Suppress("MagicNumber") // Each color is named by its entry.
internal enum class Swatch(@param:StringRes val label: Int, rgb: Int) {
    Orange(R.string.ambilight_color_orange, 0xFF8A3D),
    Coral(R.string.ambilight_color_coral, 0xFF4D6D),
    Purple(R.string.ambilight_color_purple, 0xB56CFF),
    Blue(R.string.ambilight_color_blue, 0x3D8BFF),
    Aqua(R.string.ambilight_color_aqua, 0x2ED3B7),
    White(R.string.ambilight_color_white, 0xF4F1FF),
    ;

    val tvColor = TvColor.fromRgb(rgb)
}

private const val TV_COLOR_MAX = 255f
private const val FULL_CIRCLE = 360f

internal fun TvColor.toColor(): Color = Color.hsv(
    hue = hue / TV_COLOR_MAX * FULL_CIRCLE,
    saturation = saturation / TV_COLOR_MAX,
    value = brightness / TV_COLOR_MAX,
)

private const val DEFAULT_GLOW = 0.7f

/** Keeps a little halo at the lowest brightness, to tell it from Off. */
private const val FAINTEST_GLOW = 0.1f

/** The halo of the mini TV for what the real one is doing. */
val AmbilightState.glow: AmbilightGlow
    get() {
        val level = brightness
            ?.let { (it.toFloat() / AmbilightRepository.BRIGHTNESS.last).coerceAtLeast(FAINTEST_GLOW) }
            ?: DEFAULT_GLOW
        return when (val now = mode) {
            null, AmbilightMode.Off -> AmbilightGlow.None
            AmbilightMode.FollowVideo -> AmbilightGlow.followVideo(level)
            AmbilightMode.FollowAudio -> AmbilightGlow.followAudio(level)
            AmbilightMode.Lounge -> AmbilightGlow.lounge(level)
            is AmbilightMode.FixedColor -> AmbilightGlow.fixed(now.color.toColor(), level)
            AmbilightMode.Other -> AmbilightGlow.fixed(TelecomandoColors.TextMuted, level)
        }
    }

/** Dark text has to stay readable on the accent, and the accent visible on the dark background. */
private const val DARKEST_ACCENT = 0.2f

/** The color of the OK button and the tab bar, following the mode like in the mock. */
val AmbilightState.accent: Color
    get() = when (val now = mode) {
        null, AmbilightMode.FollowVideo -> TelecomandoColors.GlowOrange
        AmbilightMode.FollowAudio -> TelecomandoColors.GlowMagenta
        AmbilightMode.Lounge -> TelecomandoColors.GlowAmber
        is AmbilightMode.FixedColor ->
            now.color.toColor().takeIf { it.luminance() >= DARKEST_ACCENT } ?: TelecomandoColors.Text
        AmbilightMode.Off, AmbilightMode.Other -> TelecomandoColors.Text
    }
