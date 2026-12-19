package com.lucaquaglio.telecomando.feature.pairing

import androidx.compose.material3.Surface
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import com.lucaquaglio.telecomando.core.model.PairedTv
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class TvsScreenshotTest {
    private val tvs = listOf(
        PairedTv("192.168.1.20", "Living room", "dev", "key", "ab".repeat(32)),
        PairedTv("192.168.1.31", "Philips 43PUS6503", "dev", "key", "cd".repeat(32)),
    )

    private fun snap(name: String, state: TvsState) = captureStill("src/test/screenshots/$name.png") {
        TelecomandoTheme {
            Surface(color = TelecomandoColors.Ink, contentColor = TelecomandoColors.Text) {
                TvsContent(state, TvsActions({}, { _, _ -> }, {}, {}, {}))
            }
        }
    }

    @Test
    fun twoTvs() = snap("tvs_two", TvsState(tvs, currentHost = "192.168.1.20"))

    @Test
    fun failed() = snap("tvs_failed", TvsState(tvs.take(1), currentHost = "192.168.1.20", failed = true))
}
