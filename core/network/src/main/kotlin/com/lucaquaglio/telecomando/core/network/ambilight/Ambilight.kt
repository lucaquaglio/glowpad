package com.lucaquaglio.telecomando.core.network.ambilight

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** A color as the TV takes it: hue, saturation and brightness, each from 0 to 255. */
@Serializable
data class TvColor(val hue: Int, val saturation: Int, val brightness: Int) {
    companion object {
        private const val MAX = 255
        private const val RED_SHIFT = 16
        private const val GREEN_SHIFT = 8
        private const val HUE_SECTORS = 6.0
        private const val GREEN_SECTOR = 2.0
        private const val BLUE_SECTOR = 4.0

        /** From `0xRRGGBB`; any alpha is ignored. */
        fun fromRgb(rgb: Int): TvColor {
            val red = rgb shr RED_SHIFT and MAX
            val green = rgb shr GREEN_SHIFT and MAX
            val blue = rgb and MAX
            val max = maxOf(red, green, blue)
            val range = (max - minOf(red, green, blue)).toDouble()
            if (range == 0.0) return TvColor(0, 0, max)
            val sector = when (max) {
                red -> (green - blue) / range
                green -> GREEN_SECTOR + (blue - red) / range
                else -> BLUE_SECTOR + (red - green) / range
            }
            val hue = (sector / HUE_SECTORS).mod(1.0)
            return TvColor((hue * MAX).roundToInt(), (range / max * MAX).roundToInt(), max)
        }
    }
}

@Serializable
data class AmbilightColorSettings(
    val color: TvColor,
    val colorDelta: TvColor = TvColor(0, 0, 0),
    val speed: Int = 255,
    val algorithm: String? = null,
)

/**
 * What Ambilight is doing. Menu styles have a [menuSetting]; a color of one's own has [colorSettings]. The 65OLED803
 * takes `algorithm` at the top level and answers with it inside the color settings.
 */
@Serializable
data class AmbilightConfiguration(
    val styleName: String,
    val isExpert: Boolean = false,
    val menuSetting: String? = null,
    val algorithm: String? = null,
    val colorSettings: AmbilightColorSettings? = null,
)

@Serializable
internal data class AmbilightPower(val power: String)

/** `GET ambilight/currentconfiguration`: about 50 ms on the 65OLED803. The style is `OFF` while Ambilight is off. */
suspend fun JointSpaceClient.ambilightConfiguration(): TvResult<AmbilightConfiguration> =
    get("ambilight/currentconfiguration")

/** `POST ambilight/currentconfiguration`. */
suspend fun JointSpaceClient.setAmbilightConfiguration(configuration: AmbilightConfiguration): TvResult<Unit> =
    post("ambilight/currentconfiguration", configuration)

/** `POST ambilight/power`. Turned on again, the 65OLED803 doesn't go back to the style it had before. */
suspend fun JointSpaceClient.setAmbilightPower(on: Boolean): TvResult<Unit> =
    post("ambilight/power", AmbilightPower(if (on) "On" else "Off"))
