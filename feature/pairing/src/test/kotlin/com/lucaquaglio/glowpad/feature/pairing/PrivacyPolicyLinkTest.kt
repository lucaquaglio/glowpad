package com.lucaquaglio.glowpad.feature.pairing

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PrivacyPolicyLinkTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()

    private fun tapWith(open: (String) -> Unit) {
        val browser = object : UriHandler {
            override fun openUri(uri: String) = open(uri)
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides browser) { GlowpadTheme { PrivacyPolicyLink() } }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.privacy_policy)).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `opens the policy in the browser`() {
        tapWith { opened += it }
        assertEquals(listOf(PRIVACY_POLICY_URL), opened)
    }

    @Test
    fun `a phone without a browser doesn't crash`() {
        tapWith {
            opened += it
            throw IllegalArgumentException("Can't open $it")
        }
        assertEquals(listOf(PRIVACY_POLICY_URL), opened)
    }
}
