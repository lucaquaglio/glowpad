package com.lucaquaglio.telecomando.feature.sources

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.lucaquaglio.telecomando.core.data.remote.TvInput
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
class SourcesScreenshotTest {
    private fun snap(name: String, state: SourcesState) = captureRoboImage("src/test/screenshots/$name.png") {
        TelecomandoTheme {
            Surface(color = TelecomandoColors.Ink, contentColor = TelecomandoColors.Text) {
                SourcesContent(
                    state = state,
                    enabled = true,
                    accent = TelecomandoColors.GlowOrange,
                    onInput = {},
                    onList = {},
                    onApp = {},
                    modifier = Modifier.padding(20.dp),
                )
            }
        }
    }

    @Test
    fun hdmiActive() = snap("sources_hdmi_active", SourcesState(TvInput.Hdmi1))

    @Test
    fun appActive() = snap(
        "sources_app_active",
        SourcesState(
            apps = listOf("Netflix", "YouTube", "Prime Video", "RaiPlay", "Collezione TV Philips").map {
                SourceApp(it, it, active = it == "RaiPlay")
            },
        ),
    )

    @Test
    fun failed() = snap("sources_failed", SourcesState(failed = true))
}
