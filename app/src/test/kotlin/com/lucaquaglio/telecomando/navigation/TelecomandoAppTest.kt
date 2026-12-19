package com.lucaquaglio.telecomando.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.lucaquaglio.telecomando.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Starts the real activity with the real Hilt graph: the first screen is pairing. */
@RunWith(RobolectricTestRunner::class)
class TelecomandoAppTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun firstLaunchOpensPairing() {
        composeRule.onNodeWithText("Connect your Philips TV").assertIsDisplayed()
    }
}
