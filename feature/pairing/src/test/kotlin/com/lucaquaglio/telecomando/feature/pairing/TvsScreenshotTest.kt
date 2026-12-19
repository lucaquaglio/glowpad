package com.lucaquaglio.telecomando.feature.pairing

import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.testing.snapScreen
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
        PairedTv("192.168.1.31", "Philips 43PUS6503", "dev", "key2", "cd".repeat(32)),
    )

    private fun snap(name: String, state: TvsState) = snapScreen(name) {
        TvsContent(state, TvsActions({}, { _, _ -> }, {}, {}, {}))
    }

    @Test
    fun twoTvs() = snap("tvs_two", TvsState(tvs, currentId = tvs[0].id))

    @Test
    fun failed() = snap("tvs_failed", TvsState(tvs.take(1), currentId = tvs[0].id, failed = true))
}
