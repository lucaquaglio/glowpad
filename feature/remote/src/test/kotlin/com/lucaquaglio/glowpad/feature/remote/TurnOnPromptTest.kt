package com.lucaquaglio.glowpad.feature.remote

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lucaquaglio.glowpad.core.data.connection.ConnectionState
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadTheme
import com.lucaquaglio.glowpad.core.model.PairedTv
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the remote offers while a paired TV is off. */
@RunWith(RobolectricTestRunner::class)
class TurnOnPromptTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val tv = PairedTv(
        "192.168.1.20",
        "Philips 65OLED803",
        "dev",
        "key",
        "ab".repeat(32),
        macAddresses = listOf("00:11:22:33:44:55"),
    )
    private var powers = 0
    private var finds = 0

    private fun show(state: ConnectionState, switching: Boolean = false, turningOn: Boolean = false) =
        composeRule.setContent {
            GlowpadTheme {
                RemoteContent(
                    connection = state,
                    feedback = null,
                    onKey = {},
                    onApp = {},
                    onPower = { powers++ },
                    onPairAgain = { finds++ },
                    switchingPower = switching,
                    turningOn = turningOn,
                )
            }
        }

    private fun button(id: Int) = composeRule.onNodeWithText(composeRule.activity.getString(id))

    @Test
    fun `a TV that doesn't answer can be turned on, or found again`() {
        show(ConnectionState.Offline(tv))
        button(R.string.remote_power_on).performClick()
        assertEquals(1 to 0, powers to finds)
        button(R.string.remote_find_again).performClick()
        assertEquals(1 to 1, powers to finds)
    }

    @Test
    fun `a TV in standby can be turned on`() {
        show(ConnectionState.Standby(tv))
        button(R.string.remote_power_on).performClick()
        assertEquals(1, powers)
    }

    @Test
    fun `turning on can't be asked twice`() {
        show(ConnectionState.Standby(tv), switching = true, turningOn = true)
        button(R.string.remote_power_on).assertDoesNotExist()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.remote_turning_on_body)).assertExists()
    }

    @Test
    fun `a TV that stops answering while it turns off isn't shown as turning on`() {
        show(ConnectionState.Offline(tv), switching = true)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.remote_turning_on_body)).assertDoesNotExist()
        button(R.string.remote_power_on).assertIsNotEnabled()
    }

    @Test
    fun `a TV that can't be woken yet isn't offered to be turned on`() {
        show(ConnectionState.Offline(tv.copy(macAddresses = emptyList())))
        button(R.string.remote_power_on).assertDoesNotExist()
        button(R.string.remote_find_again).assertExists()
    }
}
