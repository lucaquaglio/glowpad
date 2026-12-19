package com.lucaquaglio.telecomando.feature.remote

import android.view.InputEvent
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.lucaquaglio.telecomando.core.network.input.TvKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
class HardwareVolumeKeysTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val keys = mutableListOf<Pair<TvKey, Boolean>>()
    private var enabled by mutableStateOf(true)

    /** Enters where the system delivers key events: unhandled-key listeners are only called from there. */
    private fun press(keyCode: Int, repeat: Int = 0) {
        composeRule.runOnUiThread {
            val event = KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, repeat)
            val decor = composeRule.activity.window.decorView
            val root = ReflectionHelpers.callInstanceMethod<Any>(decor, "getViewRootImpl")
            ReflectionHelpers.callInstanceMethod<Unit>(
                root,
                "dispatchInputEvent",
                ReflectionHelpers.ClassParameter.from(InputEvent::class.java, event),
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `volume keys go to the TV only while enabled`() {
        composeRule.setContent { HardwareVolumeKeys(enabled) { key, held -> keys += key to held } }
        composeRule.waitForIdle()
        press(KeyEvent.KEYCODE_VOLUME_UP)
        press(KeyEvent.KEYCODE_VOLUME_UP, repeat = 1)
        press(KeyEvent.KEYCODE_VOLUME_DOWN)
        press(KeyEvent.KEYCODE_A)
        val expected = listOf(TvKey.VolumeUp to false, TvKey.VolumeUp to true, TvKey.VolumeDown to false)
        assertEquals(expected, keys)

        enabled = false
        composeRule.waitForIdle()
        press(KeyEvent.KEYCODE_VOLUME_UP)
        assertEquals(expected, keys)
    }
}
