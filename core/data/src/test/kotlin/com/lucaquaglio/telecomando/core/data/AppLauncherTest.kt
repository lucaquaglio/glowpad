package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.AppShortcut
import com.lucaquaglio.telecomando.core.data.remote.ConnectionAppLauncher
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLauncherTest {
    private var installed = listOf("com.netflix.ninja", "com.amazon.amazonvideo.livingroom")
    private var launchStatus = HttpStatusCode.OK
    private var listStatus = HttpStatusCode.OK
    private var lists = 0
    private val launched = mutableListOf<String>()

    private fun client() = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("applications")) {
                lists++
                val apps = installed.joinToString(",") {
                    val component = """{"packageName":"$it","className":"$it.Main"}"""
                    """{"label":"x","intent":{"component":$component,"action":"empty"}}"""
                }
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                respond("""{"applications":[$apps]}""", listStatus, json)
            } else {
                launched += request.body.toByteArray().decodeToString()
                respond("", launchStatus)
            }
        },
        credentials = { null },
    )

    private var current: JointSpaceClient? = client()
    private val launcher = ConnectionAppLauncher { current }

    @Test
    fun `opens the app with the TV's own intent and keeps the list`() = runTest {
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.Netflix))
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.PrimeVideo))
        assertEquals(true, "\"className\":\"com.netflix.ninja.Main\"" in launched.first())
        assertEquals(2, launched.size)
        assertEquals(1, lists)
    }

    @Test
    fun `a missing app is reported, and found once it is installed`() = runTest {
        assertEquals(AppLaunch.NotInstalled, launcher.launch(AppShortcut.YouTube))
        assertEquals(emptyList<String>(), launched)
        installed = installed + "com.google.android.youtube.tv"
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.YouTube))
    }

    @Test
    fun `another TV gets its own list`() = runTest {
        launcher.launch(AppShortcut.Netflix)
        current = client()
        launcher.launch(AppShortcut.Netflix)
        assertEquals(2, lists)
    }

    @Test
    fun `failures are reported and the list is read again`() = runTest {
        launchStatus = HttpStatusCode.InternalServerError
        assertEquals(AppLaunch.Failed, launcher.launch(AppShortcut.Netflix))
        launchStatus = HttpStatusCode.OK
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.Netflix))
        assertEquals(2, lists)
        listStatus = HttpStatusCode.InternalServerError
        current = client()
        assertEquals(AppLaunch.Failed, launcher.launch(AppShortcut.Netflix))
        current = null
        assertEquals(AppLaunch.Failed, launcher.launch(AppShortcut.Netflix))
    }
}
