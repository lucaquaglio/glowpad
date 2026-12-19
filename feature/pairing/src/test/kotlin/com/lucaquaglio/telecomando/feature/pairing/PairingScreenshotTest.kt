package com.lucaquaglio.telecomando.feature.pairing

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class PairingScreenshotTest {
    private fun snap(name: String, state: PairingUiState, permission: Boolean = true) =
        captureRoboImage("src/test/screenshots/$name.png") {
            TelecomandoTheme {
                PairingContent(
                    state = state,
                    hasNetworkPermission = permission,
                    onRequestPermission = {},
                    onSelect = {},
                    onSearchAgain = {},
                    onManualAddressChange = {},
                    onAddManual = {},
                    onContinue = {},
                    modifier = Modifier.background(TelecomandoColors.Ink),
                )
            }
        }

    @Test
    fun twoTvsFound() = snap(
        "pairing_found",
        PairingUiState(
            tvs = listOf(
                DiscoveredTv("192.168.1.20", "Philips 65OLED803", DiscoverySource.Mdns),
                DiscoveredTv("192.168.1.31", "Philips 43PUS6503", DiscoverySource.Ssdp),
            ),
            selectedHost = "192.168.1.20",
        ),
    )

    @Test
    fun searchingWithManualError() = snap(
        "pairing_searching",
        PairingUiState(
            searching = true,
            manualAddress = "192.168.1.99",
            manualError = ManualError.NotFound("192.168.1.99"),
        ),
    )

    @Test
    fun permissionNeeded() = snap("pairing_permission", PairingUiState(), permission = false)
}
