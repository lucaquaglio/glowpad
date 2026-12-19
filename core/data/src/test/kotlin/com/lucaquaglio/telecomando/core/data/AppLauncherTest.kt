package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.AppShortcut
import com.lucaquaglio.telecomando.core.data.remote.CommandQueue
import com.lucaquaglio.telecomando.core.data.remote.ConnectionAppLauncher
import com.lucaquaglio.telecomando.core.data.remote.ConnectionKeySender
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.input.TvKey
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLauncherTest {
    /** The fake TV answers in the test's virtual time too; on real threads, a slow machine would lose the race. */
    private val dispatcher = StandardTestDispatcher()
    private var installed = listOf("com.netflix.ninja", "com.amazon.amazonvideo.livingroom")
    private var launchStatus = HttpStatusCode.OK
    private var listStatus = HttpStatusCode.OK
    private var lists = 0
    private var listDelayMillis = 0L
    private val launched = mutableListOf<String>()

    private fun client() = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine.create {
            dispatcher = this@AppLauncherTest.dispatcher
            addHandler { request ->
                if (request.url.encodedPath.endsWith("applications")) {
                    lists++
                    delay(listDelayMillis)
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
            }
        },
        credentials = { null },
    )

    private var current: JointSpaceClient? = client()
    private val commands = CommandQueue()
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected(tv))
    private val time = TestTimeSource()
    private val launcher = ConnectionAppLauncher(commands, connection, time) { current }

    private suspend fun listed() = launcher.all.first { it.isNotEmpty() }.map { it.intent.component.packageName }

    @Test
    fun `opens the app with the TV's own intent and keeps the list`() = runTest(dispatcher) {
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.Netflix))
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.PrimeVideo))
        assertEquals(true, "\"className\":\"com.netflix.ninja.Main\"" in launched.first())
        assertEquals(2, launched.size)
        assertEquals(1, lists)
    }

    @Test
    fun `Home tapped while the app list loads still arrives last`() = runTest(dispatcher) {
        listDelayMillis = 1_000
        val keys = ConnectionKeySender(commands) { current }
        listOf(async { launcher.launch(AppShortcut.Netflix) }, async { keys.press(TvKey.Home) }).awaitAll()
        assertEquals(2, launched.size)
        assertEquals(true, "com.netflix.ninja" in launched[0])
        assertEquals("""{"key":"Home"}""", launched[1])
    }

    @Test
    fun `a missing app is reported, and found once it is installed`() = runTest(dispatcher) {
        assertEquals(AppLaunch.NotInstalled, launcher.launch(AppShortcut.YouTube))
        assertEquals(emptyList<String>(), launched)
        installed = installed + "com.google.android.youtube.tv"
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.YouTube))
    }

    @Test
    fun `the list is shared with the launcher and read again after ten minutes`() = runTest(dispatcher) {
        assertEquals(installed, listed())
        assertEquals(AppLaunch.Opened, launcher.open("com.netflix.ninja"))
        listed()
        assertEquals(1, lists)
        time += 11.minutes
        installed = installed + "it.rainet.androidtv"
        launcher.all.first { it.size == 3 }
        assertEquals(2, lists)
    }

    @Test
    fun `an expired list is read again before opening an app`() = runTest(dispatcher) {
        launcher.launch(AppShortcut.Netflix)
        time += 11.minutes
        assertEquals(AppLaunch.Opened, launcher.launch(AppShortcut.Netflix))
        assertEquals(2, lists)
    }

    @Test
    fun `someone already looking gets a new list when it expires or an app doesn't open`() = runTest(dispatcher) {
        val sizes = mutableListOf<Int>()
        backgroundScope.launch { launcher.all.collect { sizes += it.size } }
        launcher.all.first { it.size == 2 }
        time += 11.minutes
        installed = installed + "it.rainet.androidtv"
        launcher.all.first { it.size == 3 }
        launchStatus = HttpStatusCode.InternalServerError
        assertEquals(AppLaunch.Failed, launcher.launch(AppShortcut.Netflix))
        installed = installed + "com.spotify.tv.android"
        launcher.all.first { it.size == 4 }
        runCurrent()
        assertEquals(listOf(0, 2, 3, 4), sizes)
        assertEquals(3, lists)
    }

    @Test
    fun `a tap while the list is being read waits for it instead of asking twice`() = runTest(dispatcher) {
        listDelayMillis = 1_000
        val looking = async { listed() }
        val opening = async { launcher.launch(AppShortcut.Netflix) }
        assertEquals(AppLaunch.Opened, opening.await())
        looking.await()
        assertEquals(1, lists)
    }

    @Test
    fun `the list is asked again until the TV answers`() = runTest(dispatcher) {
        listStatus = HttpStatusCode.InternalServerError
        val found = async { listed() }
        delay(1_000)
        assertEquals(1, lists)
        listStatus = HttpStatusCode.OK
        assertEquals(installed, found.await())
        assertEquals(2, lists)
    }

    @Test
    fun `nothing is listed while the TV isn't connected`() = runTest(dispatcher) {
        connection.value = ConnectionState.Standby(tv)
        assertEquals(emptyList<TvApp>(), launcher.all.first())
        assertEquals(0, lists)
    }

    @Test
    fun `another TV gets its own list`() = runTest(dispatcher) {
        launcher.launch(AppShortcut.Netflix)
        current = client()
        launcher.launch(AppShortcut.Netflix)
        assertEquals(2, lists)
    }

    @Test
    fun `failures are reported and the list is read again`() = runTest(dispatcher) {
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
