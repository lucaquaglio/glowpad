package com.lucaquaglio.telecomando.feature.ambilight

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class AmbilightScreenshotTest {
    private fun snap(name: String, state: AmbilightState, enabled: Boolean = true) =
        captureRoboImage("src/test/screenshots/$name.png") {
            TelecomandoTheme {
                Surface(color = TelecomandoColors.Ink, contentColor = TelecomandoColors.Text) {
                    AmbilightContent(
                        state = state,
                        enabled = enabled,
                        onMode = {},
                        onBrightnessStep = {},
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }

    @Test
    fun followVideo() = snap("ambilight_follow_video", AmbilightState(AmbilightMode.FollowVideo, 7))

    @Test
    fun fixedColor() = snap("ambilight_fixed_color", AmbilightState(AmbilightMode.FixedColor(Swatch.Aqua.tvColor), 10))

    @Test
    fun failed() = snap("ambilight_failed", AmbilightState(AmbilightMode.Off, 5, failed = true))

    @Test
    fun notConnected() = snap("ambilight_not_connected", AmbilightState(), enabled = false)
}
