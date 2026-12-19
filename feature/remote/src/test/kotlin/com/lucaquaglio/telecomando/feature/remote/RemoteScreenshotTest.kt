package com.lucaquaglio.telecomando.feature.remote

import androidx.compose.material3.Surface
import com.github.takahirom.roborazzi.captureRoboImage
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.AppShortcut
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.NowPlaying
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import com.lucaquaglio.telecomando.core.network.input.TvKey
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class RemoteScreenshotTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))

    private val live = LiveValues(TvVolume(18), TvChannel("1", "Rai 1"))

    private fun snap(
        name: String,
        state: ConnectionState,
        feedback: RemoteFeedback? = null,
        live: LiveValues = LiveValues(),
        allowed: Boolean = true,
        switchingPower: Boolean = false,
    ) = captureRoboImage("src/test/screenshots/$name.png") {
        TelecomandoTheme {
            Surface(color = TelecomandoColors.Ink, contentColor = TelecomandoColors.Text) {
                RemoteContent(
                    connection = state,
                    feedback = feedback,
                    live = live,
                    nowPlaying = live.channel?.let(NowPlaying::Channel),
                    onKey = {},
                    onApp = {},
                    onPower = {},
                    switchingPower = switchingPower,
                    onPairAgain = {},
                    hasNetworkPermission = allowed,
                    glow = AmbilightGlow.followVideo(brightness = 0.7f),
                )
            }
        }
    }

    @Test
    fun connected() = snap("remote_connected", ConnectionState.Connected(tv), KeyFeedback(TvKey.Home, true, 1), live)

    @Test
    fun muted() = snap(
        "remote_muted",
        ConnectionState.Connected(tv),
        KeyFeedback(TvKey.Mute, true, 1),
        live.copy(volume = TvVolume(18, muted = true)),
    )

    @Test
    fun keyFailed() = snap("remote_key_failed", ConnectionState.Connected(tv), KeyFeedback(TvKey.Ok, false, 1), live)

    @Test
    fun appNotInstalled() = snap(
        "remote_app_not_installed",
        ConnectionState.Connected(tv),
        AppFeedback(AppShortcut.PrimeVideo, AppLaunch.NotInstalled, 1),
        live,
    )

    @Test
    fun standby() = snap("remote_standby", ConnectionState.Standby(tv))

    @Test
    fun turningOff() = snap(
        "remote_turning_off",
        ConnectionState.Connected(tv),
        KeyFeedback(TvKey.Standby, true, 1),
        live,
        switchingPower = true,
    )

    @Test
    fun unauthorized() = snap("remote_unauthorized", ConnectionState.Unauthorized(tv))

    @Test
    fun certificateChanged() = snap("remote_certificate_changed", ConnectionState.CertificateChanged(tv))

    @Test
    fun offline() = snap("remote_offline", ConnectionState.Offline(tv))

    @Test
    fun noNetworkPermission() = snap("remote_no_permission", ConnectionState.Offline(tv), allowed = false)
}
