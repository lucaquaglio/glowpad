package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.audio.volume
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import com.lucaquaglio.telecomando.core.network.channel.currentChannel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The bodies are what the real 65OLED803 answers. */
class LiveValuesTest {
    private fun tv(path: String, body: String) = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            assertEquals("/6/$path", request.url.encodedPath)
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        },
        credentials = { null },
    )

    @Test
    fun `volume is decoded`() = runTest {
        val tv = tv("audio/volume", """{"muted":false,"current":12,"min":0,"max":60}""")
        assertEquals(TvResult.Success(TvVolume(current = 12, muted = false)), tv.volume())
    }

    @Test
    fun `current channel is decoded`() = runTest {
        val body = """
            {"channel":{"ccid":3296,"preset":"1","name":"Rai 1"},"channelList":{"id":"allter","version":"23"}}
        """.trimIndent()
        assertEquals(TvResult.Success(TvChannel("1", "Rai 1")), tv("activities/tv", body).currentChannel())
    }

    @Test
    fun `no current channel is not an error`() = runTest {
        assertEquals(TvResult.Success(null), tv("activities/tv", "{}").currentChannel())
    }
}
