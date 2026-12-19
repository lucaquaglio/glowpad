package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.ConnectionAmbilightRepository
import com.lucaquaglio.telecomando.core.data.remote.CommandQueue
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.ambilight.TvColor
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbilightRepositoryTest {
    private var status = HttpStatusCode.OK
    private var configuration = VIDEO
    private var brightness = 5
    private var hasBrightness = true

    /** Whether a configuration sent while Ambilight is off turns it on. */
    private var configurationTurnsOn = true
    private val requests = mutableListOf<String>()

    private fun read(path: String): String = when (path) {
        "ambilight/currentconfiguration" -> configuration
        "menuitems/settings/structure" ->
            """{"node":{"node_id":7,"context":"${if (hasBrightness) "ambilight_brightness" else "other"}"}}"""
        else -> """{"values":[{"value":{"Nodeid":7,"data":{"value":$brightness}}}]}"""
    }

    private fun write(path: String, body: String) {
        when (path) {
            "ambilight/power" -> configuration = if ("Off" in body) OFF else WARM_WHITE
            "ambilight/currentconfiguration" ->
                if (configuration != OFF || configurationTurnsOn) configuration = body
            "menuitems/settings/update" ->
                brightness = Regex("\"value\":(\\d+)").find(body)!!.groupValues[1].toInt()
        }
    }

    private fun client() = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            val path = request.url.encodedPath.removePrefix("/6/")
            val isPost = request.method == HttpMethod.Post
            requests += (if (isPost) "POST " else "GET ") + path
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            if (isPost && status == HttpStatusCode.OK) write(path, request.body.toByteArray().decodeToString())
            respond(read(path), status, json)
        },
        credentials = { null },
    )

    private var current: JointSpaceClient? = client()
    private val ambilight = ConnectionAmbilightRepository(CommandQueue()) { current }

    @Test
    fun `every mode in the mock is set and read back`() = runTest {
        val sent = mapOf(
            AmbilightMode.FollowAudio to
                """{"styleName":"FOLLOW_AUDIO","isExpert":false,"menuSetting":"ENERGY_ADAPTIVE_COLORS"}""",
            AmbilightMode.FixedColor(TvColor(0, 255, 255)) to RED,
            AmbilightMode.Lounge to WARM_WHITE,
            AmbilightMode.Off to OFF,
            AmbilightMode.FollowVideo to VIDEO,
        )
        sent.forEach { (mode, expected) ->
            assertTrue("$mode", ambilight.setMode(mode))
            assertEquals(expected, configuration)
            assertEquals(mode, ambilight.mode())
        }
    }

    @Test
    fun `a TV that needs power on first ends up in the wanted mode`() = runTest {
        configuration = OFF
        configurationTurnsOn = false
        assertTrue(ambilight.setMode(AmbilightMode.FollowVideo))
        assertEquals(VIDEO, configuration)
    }

    @Test
    fun `the color is read where the real TV puts the algorithm`() = runTest {
        configuration = """{"styleName":"FOLLOW_COLOR","isExpert":true,"colorSettings":{"color":{"hue":9,
            "saturation":8,"brightness":7},"speed":255,"algorithm":"MANUAL_HUE"}}"""
        assertEquals(AmbilightMode.FixedColor(TvColor(9, 8, 7)), ambilight.mode())
    }

    @Test
    fun `a style without a button is read as other and can't be set`() = runTest {
        configuration = """{"styleName":"FLAG","isExpert":false}"""
        assertEquals(AmbilightMode.Other, ambilight.mode())
        requests.clear()
        assertFalse(ambilight.setMode(AmbilightMode.Other))
        assertEquals(emptyList<String>(), requests)
    }

    @Test
    fun `brightness is read and written within its range, finding the setting once`() = runTest {
        assertEquals(5, ambilight.brightness())
        assertTrue(ambilight.setBrightness(8))
        assertEquals(8, ambilight.brightness())
        assertTrue(ambilight.setBrightness(99))
        assertEquals(10, brightness)
        assertEquals(1, requests.count { it == "GET menuitems/settings/structure" })
        current = client()
        ambilight.brightness()
        assertEquals(2, requests.count { it == "GET menuitems/settings/structure" })
    }

    @Test
    fun `a TV without the brightness setting has no brightness`() = runTest {
        hasBrightness = false
        assertNull(ambilight.brightness())
        assertFalse(ambilight.setBrightness(3))
        assertEquals(5, brightness)
        assertEquals(1, requests.count { it == "GET menuitems/settings/structure" })
    }

    @Test
    fun `failures are reported`() = runTest {
        status = HttpStatusCode.InternalServerError
        assertNoAnswer()
        status = HttpStatusCode.OK
        assertEquals("a failed lookup is tried again", 5, ambilight.brightness())
        current = null
        assertNoAnswer()
    }

    private suspend fun assertNoAnswer() {
        assertNull(ambilight.mode())
        assertNull(ambilight.brightness())
        assertFalse(ambilight.setMode(AmbilightMode.Lounge))
        assertFalse(ambilight.setMode(AmbilightMode.Off))
        assertFalse(ambilight.setBrightness(3))
    }

    private companion object {
        const val VIDEO = """{"styleName":"FOLLOW_VIDEO","isExpert":false,"menuSetting":"STANDARD"}"""
        const val WARM_WHITE = """{"styleName":"FOLLOW_COLOR","isExpert":false,"menuSetting":"ISF"}"""
        const val OFF = """{"styleName":"OFF","isExpert":false}"""
        val RED = """
            {"styleName":"FOLLOW_COLOR","isExpert":true,"algorithm":"MANUAL_HUE","colorSettings":
            {"color":{"hue":0,"saturation":255,"brightness":255},
            "colorDelta":{"hue":0,"saturation":0,"brightness":0},"speed":255}}
        """.trimIndent().replace("\n", "")
    }
}
