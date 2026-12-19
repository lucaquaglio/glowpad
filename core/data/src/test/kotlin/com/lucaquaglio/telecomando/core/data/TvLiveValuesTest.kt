package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TvLiveValuesTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected(tv))

    private var volume = 12
    private var channel: Int? = 1
    private var app: String? = "org.droidtv.playtv"
    private var status = HttpStatusCode.OK
    private var calls = 0

    /** How long the TV takes to answer, after it has looked up the value. */
    private var latencyMillis = 0L

    private fun TestScope.live(): TvLiveValues {
        val client = JointSpaceClient(
            endpoint = TvEndpoint(tv.host),
            engine = MockEngine.create {
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler { request ->
                    calls++
                    val body = if (request.url.encodedPath.endsWith("audio/volume")) {
                        """{"muted":false,"current":$volume,"min":0,"max":60}"""
                    } else if (request.url.encodedPath.endsWith("activities/current")) {
                        app?.let { """{"component":{"packageName":"$it","className":"NA"}}""" } ?: "{}"
                    } else if (channel == null) {
                        "{}"
                    } else {
                        """{"channel":{"ccid":1,"preset":"$channel","name":"Rai $channel"}}"""
                    }
                    delay(latencyMillis)
                    respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                }
            },
            credentials = { null },
        )
        val live = TvLiveValues(connection, { client }, backgroundScope)
        backgroundScope.launch { live.values.collect {} }
        runCurrent()
        return live
    }

    private fun values(volume: Int, channel: Int) =
        LiveValues(TvVolume(volume), TvChannel("$channel", "Rai $channel"), app)

    @Test
    fun `changes made with the TV's own remote show up`() = runTest {
        val live = live()
        assertEquals(values(volume = 12, channel = 1), live.values.value)
        volume = 20
        channel = 3
        app = "com.netflix.ninja"
        advanceTimeBy(1_100)
        assertEquals(values(volume = 20, channel = 3), live.values.value)
    }

    @Test
    fun `refresh reads again at once`() = runTest {
        val live = live()
        volume = 13
        live.refresh()
        runCurrent()
        assertEquals(13, live.values.value.volume?.current)
    }

    @Test
    fun `a refresh during a read isn't lost`() = runTest {
        latencyMillis = 100
        val live = live()
        advanceTimeBy(50)
        // The first read already holds the old volume when the key arrives.
        volume = 13
        live.refresh()
        advanceTimeBy(400)
        assertEquals(13, live.values.value.volume?.current)
    }

    @Test
    fun `a failed read keeps the last values`() = runTest {
        val live = live()
        status = HttpStatusCode.InternalServerError
        advanceTimeBy(1_100)
        assertEquals(values(volume = 12, channel = 1), live.values.value)
    }

    @Test
    fun `an answer without a channel or an app clears it`() = runTest {
        val live = live()
        channel = null
        app = null
        advanceTimeBy(1_100)
        assertEquals(LiveValues(TvVolume(12), channel = null, app), live.values.value)
    }

    @Test
    fun `nothing is shown or asked while the TV isn't connected`() = runTest {
        val live = live()
        connection.value = ConnectionState.Standby(tv)
        runCurrent()
        assertEquals(LiveValues(), live.values.value)
        calls = 0
        advanceTimeBy(5_000)
        assertEquals(0, calls)
    }
}
