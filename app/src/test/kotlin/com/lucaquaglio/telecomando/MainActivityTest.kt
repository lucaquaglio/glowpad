package com.lucaquaglio.telecomando

import androidx.core.view.WindowCompat
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @Test
    @Config(qualifiers = "notnight")
    fun systemBarIconsStayLightWhenTheDeviceIsInLightMode() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val window = controller.setup().get().window
            val bars = WindowCompat.getInsetsController(window, window.decorView)

            assertFalse(bars.isAppearanceLightStatusBars)
            assertFalse(bars.isAppearanceLightNavigationBars)
        }
    }
}
