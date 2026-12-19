package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.ambilight.AmbilightColorSettings
import com.lucaquaglio.telecomando.core.network.ambilight.AmbilightConfiguration
import com.lucaquaglio.telecomando.core.network.ambilight.TvColor
import com.lucaquaglio.telecomando.core.network.ambilight.ambilightConfiguration
import com.lucaquaglio.telecomando.core.network.ambilight.setAmbilightConfiguration
import com.lucaquaglio.telecomando.core.network.settings.setSliderValue
import com.lucaquaglio.telecomando.core.network.settings.settingNode
import com.lucaquaglio.telecomando.core.network.settings.sliderValue
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AmbilightTest {
    private val requests = mutableListOf<Pair<String, String>>()
    private var answer = ""
    private val tv = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            requests += request.url.encodedPath to request.body.toByteArray().decodeToString()
            respond(answer, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        },
        credentials = { null },
    )

    @Test
    fun `a fixed color is decoded as the TV reports it`() = runTest {
        answer = """{"styleName":"FOLLOW_COLOR","isExpert":true,"colorSettings":{"color":{"hue":0,"saturation":255,
            "brightness":255},"colorDelta":{"hue":0,"saturation":0,"brightness":0},"speed":255,
            "algorithm":"MANUAL_HUE"}}"""
        val red = AmbilightColorSettings(TvColor(0, 255, 255), algorithm = "MANUAL_HUE")
        val expected = AmbilightConfiguration("FOLLOW_COLOR", isExpert = true, colorSettings = red)
        assertEquals(TvResult.Success(expected), tv.ambilightConfiguration())
    }

    @Test
    fun `fields that aren't set aren't sent`() = runTest {
        tv.setAmbilightConfiguration(AmbilightConfiguration("FOLLOW_VIDEO", menuSetting = "STANDARD"))
        val body = """{"styleName":"FOLLOW_VIDEO","isExpert":false,"menuSetting":"STANDARD"}"""
        assertEquals("/6/ambilight/currentconfiguration" to body, requests.single())
    }

    @Test
    fun `RGB becomes the TV's hue, saturation and brightness`() {
        assertEquals(TvColor(0, 255, 255), TvColor.fromRgb(0xFF0000))
        assertEquals(TvColor(85, 255, 255), TvColor.fromRgb(0x00FF00))
        assertEquals(TvColor(170, 255, 255), TvColor.fromRgb(0x0000FF))
        // Between blue and red the hue wraps around instead of going negative.
        assertEquals(TvColor(247, 178, 255), TvColor.fromRgb(0xFF4D6D))
        assertEquals(TvColor(0, 0, 255), TvColor.fromRgb(0xFFFFFF))
        assertEquals(TvColor(0, 0, 0), TvColor.fromRgb(0x000000))
    }

    @Test
    fun `a setting's id is found by name, however deep`() = runTest {
        answer = """{"node":{"node_id":1,"context":"setup","data":{"nodes":[{"node_id":2,"context":"ambilight"},
            {"node_id":3,"context":"ambilight_brightness"}]}}}"""
        assertEquals(TvResult.Success(3), tv.settingNode("ambilight_brightness"))
        assertEquals(TvResult.Success(null), tv.settingNode("no_such_setting"))
    }

    @Test
    fun `a slider is read and written by id`() = runTest {
        answer = """{"values":[{"value":{"Nodeid":3,"Controllable":true,"Available":true,"string_id":"Luminosità",
            "data":{"value":5}}}],"version":0}"""
        assertEquals(TvResult.Success(5), tv.sliderValue(3))
        assertEquals("/6/menuitems/settings/current" to """{"nodes":[{"nodeid":3}]}""", requests.last())
        tv.setSliderValue(3, 2)
        val value = """{"Nodeid":3,"Controllable":true,"Available":true,"data":{"value":2}}"""
        assertEquals("/6/menuitems/settings/update" to """{"values":[{"value":$value}]}""", requests.last())
    }
}
