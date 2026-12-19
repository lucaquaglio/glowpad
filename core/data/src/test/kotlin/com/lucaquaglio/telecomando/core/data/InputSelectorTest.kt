package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.remote.CommandQueue
import com.lucaquaglio.telecomando.core.data.remote.ConnectionInputSelector
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputSelectorTest {
    private var app = "com.google.android.tvlauncher"
    private var launchStatus = HttpStatusCode.OK
    private val launched = mutableListOf<String>()
    private var current: JointSpaceClient? = null
    private val active = MutableStateFlow<TvInput?>(null)

    private fun TestScope.client() = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                if (request.url.encodedPath.endsWith("activities/current")) {
                    val json = headersOf(HttpHeaders.ContentType, "application/json")
                    respond("""{"component":{"packageName":"$app","className":"NA"}}""", HttpStatusCode.OK, json)
                } else {
                    launched += request.body.toByteArray().decodeToString()
                    respond("", launchStatus)
                }
            }
        },
        credentials = { null },
    )

    private fun TestScope.selector(): ConnectionInputSelector {
        current = client()
        val selector = ConnectionInputSelector(CommandQueue(), testTimeSource) { current }
        backgroundScope.launch { selector.active.collect { active.value = it } }
        advanceTimeBy(10)
        return selector
    }

    @Test
    fun `HDMI goes through the Assistant's search, as tried on the real TV`() = runTest {
        assertTrue(selector().select(TvInput.Hdmi1))
        val assistant = "com.google.android.katniss"
        val search = "com.google.android.apps.tvsearch.app.launch.trampoline.SearchActivityTrampoline"
        val action = "Intent { act=android.intent.action.ASSIST cmp=$assistant/$search flg=0x10200000 }"
        val component = """{"packageName":"$assistant","className":"$search"}"""
        val extras = """{"query":"HDMI 1"}"""
        assertEquals(
            """{"intent":{"component":$component,"action":"$action","extras":$extras}}""",
            launched.single(),
        )
    }

    @Test
    fun `every input has its own request`() = runTest {
        val selector = selector()
        TvInput.entries.forEach { assertTrue(selector.select(it)) }
        assertEquals(TvInput.entries.size, launched.toSet().size)
    }

    @Test
    fun `the selected input stays active while the Assistant switches to it, until another app opens`() = runTest {
        val selector = selector()
        selector.select(TvInput.Hdmi2)
        app = "com.google.android.katniss"
        advanceTimeBy(3_000)
        assertEquals(TvInput.Hdmi2, active.value)
        app = "org.droidtv.playtv"
        advanceTimeBy(20_000)
        assertEquals(TvInput.Hdmi2, active.value)
        app = "com.netflix.ninja"
        advanceTimeBy(2_100)
        assertNull(active.value)
        // Back in the TV app nobody knows which input it shows.
        app = "org.droidtv.playtv"
        advanceTimeBy(2_100)
        assertNull(active.value)
    }

    @Test
    fun `an input the TV never shows doesn't stay active`() = runTest {
        selector().select(TvInput.Hdmi3)
        app = "com.google.android.katniss"
        advanceTimeBy(10_100)
        assertNull(active.value)
    }

    @Test
    fun `USB opened with the TV's own remote is recognised`() = runTest {
        selector()
        app = "org.droidtv.contentexplorer"
        advanceTimeBy(2_100)
        assertEquals(TvInput.Usb, active.value)
    }

    @Test
    fun `a refused input isn't active`() = runTest {
        val selector = selector()
        launchStatus = HttpStatusCode.InternalServerError
        assertFalse(selector.select(TvInput.Tv))
        current = null
        assertFalse(selector.select(TvInput.Tv))
        advanceTimeBy(100)
        assertNull(active.value)
    }

    @Test
    fun `another TV doesn't inherit the input`() = runTest {
        app = "org.droidtv.playtv"
        selector().select(TvInput.Hdmi1)
        advanceTimeBy(100)
        assertEquals(TvInput.Hdmi1, active.value)
        current = client()
        advanceTimeBy(2_100)
        assertNull(active.value)
    }
}
