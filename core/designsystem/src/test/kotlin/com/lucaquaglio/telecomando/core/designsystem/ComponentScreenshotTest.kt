package com.lucaquaglio.telecomando.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.component.DPad
import com.lucaquaglio.telecomando.core.designsystem.component.LabeledKey
import com.lucaquaglio.telecomando.core.designsystem.component.PillButton
import com.lucaquaglio.telecomando.core.designsystem.component.PrimaryButton
import com.lucaquaglio.telecomando.core.designsystem.component.RockerKey
import com.lucaquaglio.telecomando.core.designsystem.component.SelectableTile
import com.lucaquaglio.telecomando.core.designsystem.component.TelecomandoTabBar
import com.lucaquaglio.telecomando.core.designsystem.component.TextKey
import com.lucaquaglio.telecomando.core.designsystem.component.TvPreview
import com.lucaquaglio.telecomando.core.designsystem.icon.TelecomandoIcons
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for the design system. Record with `./gradlew :core:designsystem:recordRoborazziDebug`, verify
 * with `verifyRoborazziDebug`; golden images live in `src/test/screenshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class ComponentScreenshotTest {
    private fun snap(name: String, content: @Composable () -> Unit) = captureRoboImage(
        filePath = "src/test/screenshots/$name.png",
    ) {
        TelecomandoTheme {
            Column(Modifier.background(TelecomandoColors.Ink).padding(24.dp)) { content() }
        }
    }

    @Test
    fun keys() = snap("keys") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledKey("Back", TelecomandoIcons.Back, {}, Modifier.width(104.dp))
                LabeledKey("Home", TelecomandoIcons.Home, {}, Modifier.width(104.dp))
                LabeledKey("Menu", TelecomandoIcons.Menu, {}, Modifier.width(104.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RockerKey("Vol 18", TelecomandoIcons.Plus, "Volume up", {}, TelecomandoIcons.Minus, "Volume down", {})
                Column(Modifier.width(186.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextKey("Google Assistant", {
                    }, Modifier.fillMaxWidth().height(59.dp), icon = TelecomandoIcons.Microphone)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextKey("Mute", {}, Modifier.weight(1f).height(59.dp))
                        TextKey("Source", {}, Modifier.weight(1f).height(59.dp))
                    }
                }
                RockerKey("Ch 1", TelecomandoIcons.ChevronUp, "Next channel", {
                }, TelecomandoIcons.ChevronDown, "Previous channel", {})
            }
        }
    }

    @Test
    @Config(qualifiers = "w600dp-h900dp-xxhdpi")
    fun dPad() = snap("dpad") {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            DPad({}, {}, {}, {}, {})
            DPad({}, {}, {}, {}, {}, enabled = false)
        }
    }

    @Test
    fun buttonsAndTiles() = snap("buttons_tiles") {
        Column(Modifier.width(342.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Netflix", TelecomandoColors.Netflix, TelecomandoColors.BrandLabel, {}, Modifier.weight(1f))
                PillButton("YouTube", TelecomandoColors.YouTube, TelecomandoColors.BrandLabel, {}, Modifier.weight(1f))
                PillButton("Prime Video", TelecomandoColors.PrimeVideo, TelecomandoColors.PrimeVideoText, {
                }, Modifier.weight(1f))
            }
            SelectableTile(selected = true, onClick = {}, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Philips 65OLED803")
            }
            SelectableTile(selected = false, onClick = {}, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Philips 43PUS6503")
            }
            PrimaryButton("Pair and open the remote", {})
        }
    }

    @Test
    @Config(qualifiers = "w600dp-h900dp-xxhdpi")
    fun tvPreviewModes() = snap("tv_preview_modes") {
        Column(Modifier.padding(40.dp), verticalArrangement = Arrangement.spacedBy(60.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(80.dp)) {
                TvPreview(true, AmbilightGlow.followVideo(0.7f), label = "Channel 1", width = 140.dp, height = 80.dp)
                TvPreview(true, AmbilightGlow.followAudio(0.7f), label = "Spotify", width = 140.dp, height = 80.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(80.dp)) {
                TvPreview(true, AmbilightGlow.fixed(TelecomandoColors.GlowBlue, 0.7f), width = 140.dp, height = 80.dp)
                TvPreview(false, AmbilightGlow.lounge(0.7f), width = 140.dp, height = 80.dp)
            }
        }
    }

    @Test
    fun tabBar() = snap("tab_bar") {
        TelecomandoTabBar(listOf("Remote", "Ambilight", "Sources"), selectedIndex = 1, onSelect = {
        }, modifier = Modifier.width(390.dp))
    }
}
