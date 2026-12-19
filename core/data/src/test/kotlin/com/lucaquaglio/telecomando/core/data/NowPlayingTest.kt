package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.NowPlaying
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.data.remote.TvNowPlaying
import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.app.TvComponent
import com.lucaquaglio.telecomando.core.network.app.TvIntent
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class NowPlayingTest {
    private val rai = TvChannel("1", "Rai 1")
    private val netflix = TvApp("Netflix", TvIntent(TvComponent("com.netflix.ninja", "Main")))

    private suspend fun shown(app: String?, input: TvInput? = null) = TvNowPlaying(
        live = flowOf(LiveValues(channel = rai, app = app)),
        input = flowOf(input),
        apps = flowOf(listOf(netflix)),
    ).state.first()

    @Test
    fun `shows the channel only while the TV app is in front`() = runTest {
        assertEquals(NowPlaying.Channel(rai), shown("org.droidtv.playtv"))
        assertEquals(NowPlaying.Channel(rai), shown("org.droidtv.playtv", TvInput.Tv))
        assertEquals(NowPlaying.App("Netflix"), shown("com.netflix.ninja"))
        assertEquals(NowPlaying.Home, shown("com.google.android.tvlauncher"))
    }

    @Test
    fun `shows HDMI once the TV app is in front`() = runTest {
        assertEquals(NowPlaying.Hdmi(2), shown("org.droidtv.playtv", TvInput.Hdmi2))
        assertEquals(NowPlaying.Home, shown("com.google.android.tvlauncher", TvInput.Hdmi2))
    }

    @Test
    fun `an app the TV doesn't list, or no answer, shows nothing`() = runTest {
        assertEquals(null, shown("com.google.android.katniss"))
        assertEquals(null, shown(null))
    }
}
