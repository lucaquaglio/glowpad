package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.remote.CommandQueue
import com.lucaquaglio.telecomando.core.data.remote.ConnectionInputSelector
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputSelectorTest {
    private val live = MutableStateFlow(LiveValues(app = "com.google.android.tvlauncher"))
    private var launchStatus = HttpStatusCode.OK
    private val launched = mutableListOf<String>()
    private var current: JointSpaceClient? = null
    private val active = MutableStateFlow<TvInput?>(null)

    private fun TestScope.client() = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                launched += request.body.toByteArray().decodeToString()
                respond("", launchStatus)
            }
        },
        credentials = { null },
    )

    private fun TestScope.selector(): ConnectionInputSelector {
        current = client()
        val selector = ConnectionInputSelector(CommandQueue(), live, testTimeSource) { current }
        backgroundScope.launch { selector.active.collect { active.value = it } }
        runCurrent()
        return selector
    }

    private fun TestScope.show(packageName: String?) {
        live.value = live.value.copy(app = packageName)
        runCurrent()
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
        advanceTimeBy(1_000)
        show("com.google.android.katniss")
        advanceTimeBy(3_000)
        assertEquals(TvInput.Hdmi2, active.value)
        show("org.droidtv.playtv")
        advanceTimeBy(20_000)
        assertEquals(TvInput.Hdmi2, active.value)
        show("com.netflix.ninja")
        assertNull(active.value)
        // Back in the TV app nobody knows which input it shows.
        show("org.droidtv.playtv")
        assertNull(active.value)
    }

    @Test
    fun `an input the TV never shows doesn't stay active`() = runTest {
        selector().select(TvInput.Hdmi3)
        show("com.google.android.katniss")
        advanceTimeBy(7_900)
        assertEquals(TvInput.Hdmi3, active.value)
        advanceTimeBy(200)
        assertNull(active.value)
    }

    @Test
    fun `a moment without an answer doesn't lose the input`() = runTest {
        live.value = LiveValues(app = "org.droidtv.playtv")
        selector().select(TvInput.Hdmi1)
        advanceTimeBy(20_000)
        show(null)
        show("org.droidtv.playtv")
        assertEquals(TvInput.Hdmi1, active.value)
    }

    @Test
    fun `USB opened with the TV's own remote is recognised`() = runTest {
        selector()
        show("org.droidtv.contentexplorer")
        assertEquals(TvInput.Usb, active.value)
    }

    @Test
    fun `a refused input isn't active`() = runTest {
        val selector = selector()
        launchStatus = HttpStatusCode.InternalServerError
        assertFalse(selector.select(TvInput.Tv))
        current = null
        assertFalse(selector.select(TvInput.Tv))
        runCurrent()
        assertNull(active.value)
    }

    @Test
    fun `going to a channel leaves HDMI but not the tuner`() = runTest {
        live.value = LiveValues(channel = TvChannel("1"), app = "org.droidtv.playtv")
        val selector = selector()
        selector.select(TvInput.Hdmi1)
        advanceTimeBy(20_000)
        assertEquals(TvInput.Hdmi1, active.value)
        // With the TV's own remote: only the channel it names changes.
        live.value = live.value.copy(channel = TvChannel("2"))
        runCurrent()
        assertNull(active.value)
        // With this one, even if the TV comes back to the channel it already named.
        selector.select(TvInput.Hdmi1)
        runCurrent()
        selector.leaveHdmi()
        runCurrent()
        assertNull(active.value)
        selector.select(TvInput.Tv)
        selector.leaveHdmi()
        live.value = live.value.copy(channel = TvChannel("3"))
        runCurrent()
        assertEquals(TvInput.Tv, active.value)
    }

    @Test
    fun `another TV doesn't inherit the input`() = runTest {
        live.value = LiveValues(app = "org.droidtv.playtv")
        selector().select(TvInput.Hdmi1)
        runCurrent()
        assertEquals(TvInput.Hdmi1, active.value)
        show(null)
        current = client()
        show("org.droidtv.playtv")
        assertNull(active.value)
    }
}
