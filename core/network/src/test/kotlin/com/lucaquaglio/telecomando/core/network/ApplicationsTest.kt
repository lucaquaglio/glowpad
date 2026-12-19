package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.app.TvComponent
import com.lucaquaglio.telecomando.core.network.app.TvIntent
import com.lucaquaglio.telecomando.core.network.app.applications
import com.lucaquaglio.telecomando.core.network.app.launch
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ApplicationsTest {
    private val requests = mutableListOf<Pair<String, String>>()
    private val tv = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            requests += request.url.encodedPath to request.body.toByteArray().decodeToString()
            respond(APPLICATIONS, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        },
        credentials = { null },
    )
    private val netflix = TvIntent(
        TvComponent("com.netflix.ninja", "com.netflix.ninja.MainActivity"),
        "android.intent.action.MAIN",
    )

    @Test
    fun `apps are decoded with the intent that opens them`() = runTest {
        assertEquals(TvResult.Success(listOf(TvApp("Netflix", netflix))), tv.applications())
        assertEquals("/6/applications", requests.single().first)
    }

    @Test
    fun `launch sends the intent back as the TV listed it`() = runTest {
        assertEquals(TvResult.Success(Unit), tv.launch(netflix))
        val component = """{"packageName":"com.netflix.ninja","className":"com.netflix.ninja.MainActivity"}"""
        val body = """{"intent":{"component":$component,"action":"android.intent.action.MAIN"}}"""
        assertEquals("/6/activities/launch" to body, requests.single())
    }

    private companion object {
        /** One entry of what the real 65OLED803 answers. */
        val APPLICATIONS = """
            {"version":6,"applications":[{"label":"Netflix","intent":{"component":{"packageName":"com.netflix.ninja",
            "className":"com.netflix.ninja.MainActivity"},"action":"android.intent.action.MAIN"},"order":0,
            "id":"com.netflix.ninja.MainActivity-com.netflix.ninja","type":"app"}]}
        """.trimIndent()
    }
}
