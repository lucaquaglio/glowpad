package com.lucaquaglio.glowpad.feature.sources

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lucaquaglio.glowpad.core.data.remote.TvInput
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.testing.snapScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class SourcesScreenshotTest {
    private fun snap(name: String, state: SourcesState) = snapScreen(name) {
        SourcesContent(
            state = state,
            enabled = true,
            accent = GlowpadColors.GlowOrange,
            onInput = {},
            onList = {},
            onApp = {},
            onInstall = {},
            modifier = Modifier.padding(20.dp),
        )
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
