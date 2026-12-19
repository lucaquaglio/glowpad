package com.lucaquaglio.telecomando.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TelecomandoAppTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startScreenShowsAppName() {
        composeRule.setContent {
            TelecomandoTheme { TelecomandoApp() }
        }
        composeRule.onNodeWithText("Telecomando OLED").assertIsDisplayed()
    }
}
