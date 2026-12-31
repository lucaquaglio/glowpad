package com.lucaquaglio.glowpad.feature.sources

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The version for Google Play has no way to install an APK on the TV, so it must not offer one. */
@RunWith(RobolectricTestRunner::class)
class InstallKeyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun installKeys(onInstall: (() -> Unit)?) = with(composeRule) {
        setContent {
            GlowpadTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SourcesContent(SourcesState(), true, GlowpadColors.Accent, {}, {}, {}, onInstall)
                }
            }
        }
        onAllNodesWithText(activity.getString(R.string.sources_install))
    }

    @Test
    fun `offered when the app can install`() {
        installKeys(onInstall = {}).assertCountEquals(1)
    }

    @Test
    fun `left out when it can't`() {
        installKeys(onInstall = null).assertCountEquals(0)
    }
}
