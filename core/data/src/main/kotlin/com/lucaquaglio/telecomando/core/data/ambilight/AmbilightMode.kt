package com.lucaquaglio.telecomando.core.data.ambilight

import com.lucaquaglio.telecomando.core.network.ambilight.AmbilightColorSettings
import com.lucaquaglio.telecomando.core.network.ambilight.AmbilightConfiguration
import com.lucaquaglio.telecomando.core.network.ambilight.TvColor

/** The Ambilight modes the app offers. */
sealed interface AmbilightMode {
    data object FollowVideo : AmbilightMode

    data object FollowAudio : AmbilightMode

    data class FixedColor(val color: TvColor) : AmbilightMode

    /** The TV's own warm white. */
    data object Lounge : AmbilightMode

    data object Off : AmbilightMode

    /** Something set on the TV that the app has no button for, like a flag. Can be read but not set. */
    data object Other : AmbilightMode
}

private const val VIDEO = "FOLLOW_VIDEO"
private const val AUDIO = "FOLLOW_AUDIO"
private const val COLOR = "FOLLOW_COLOR"
private const val OFF = "OFF"
private const val WARM_WHITE = "ISF"
private const val MANUAL_HUE = "MANUAL_HUE"

/** What to send for this mode; null for [AmbilightMode.Off], which is a power command, and [AmbilightMode.Other]. */
internal fun AmbilightMode.toConfiguration(): AmbilightConfiguration? = when (this) {
    AmbilightMode.FollowVideo -> AmbilightConfiguration(VIDEO, menuSetting = "STANDARD")
    AmbilightMode.FollowAudio -> AmbilightConfiguration(AUDIO, menuSetting = "ENERGY_ADAPTIVE_COLORS")
    is AmbilightMode.FixedColor -> AmbilightConfiguration(
        COLOR,
        isExpert = true,
        algorithm = MANUAL_HUE,
        colorSettings = AmbilightColorSettings(color),
    )
    AmbilightMode.Lounge -> AmbilightConfiguration(COLOR, menuSetting = WARM_WHITE)
    AmbilightMode.Off, AmbilightMode.Other -> null
}

internal fun AmbilightConfiguration.toMode(): AmbilightMode {
    val fixed = colorSettings?.takeIf { (it.algorithm ?: algorithm) == MANUAL_HUE }
    return when {
        styleName == OFF -> AmbilightMode.Off
        styleName == VIDEO -> AmbilightMode.FollowVideo
        styleName == AUDIO -> AmbilightMode.FollowAudio
        styleName == COLOR && menuSetting == WARM_WHITE -> AmbilightMode.Lounge
        styleName == COLOR && fixed != null -> AmbilightMode.FixedColor(fixed.color)
        else -> AmbilightMode.Other
    }
}
