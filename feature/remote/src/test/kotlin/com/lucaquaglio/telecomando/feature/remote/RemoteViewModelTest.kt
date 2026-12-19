package com.lucaquaglio.telecomando.feature.remote

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.AppShortcut
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RemoteViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var result: TvResult<Unit> = TvResult.Success(Unit)
    private var refreshes = 0
    private var sent = 0
    private var appResult = AppLaunch.Opened
    private val viewModel by lazy {
        val connection = MutableStateFlow(ConnectionState.NoTv)
        RemoteViewModel(connection, MutableStateFlow(LiveValues()), { refreshes++ }, { appResult }) {
            delay(100)
            sent++
            result
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a sent key is shown and doesn't buzz`() = runTest(dispatcher) {
        viewModel.press(TvKey.Home)
        assertEquals(0, collectFailures())
        assertEquals(KeyFeedback(TvKey.Home, sent = true, id = 1), viewModel.feedback.value)
    }

    @Test
    fun `every failed press buzzes once, even for a screen created again`() = runTest(dispatcher) {
        result = TvResult.Failure(TvError.Offline)
        viewModel.press(TvKey.Ok)
        viewModel.press(TvKey.Ok)
        assertEquals(2, collectFailures())
        // After a rotation the last outcome is still shown, but there is nothing left to buzz.
        assertEquals(0, collectFailures())
        assertEquals(KeyFeedback(TvKey.Ok, sent = false, id = 2), viewModel.feedback.value)
    }

    @Test
    fun `an app that doesn't open says why and buzzes`() = runTest(dispatcher) {
        viewModel.open(AppShortcut.Netflix)
        assertEquals(0, collectFailures())
        assertEquals(AppFeedback(AppShortcut.Netflix, AppLaunch.Opened, id = 1), viewModel.feedback.value)
        appResult = AppLaunch.NotInstalled
        viewModel.open(AppShortcut.YouTube)
        assertEquals(1, collectFailures())
        assertEquals(AppFeedback(AppShortcut.YouTube, AppLaunch.NotInstalled, id = 2), viewModel.feedback.value)
    }

    @Test
    fun `the values are read again after a key that changes them`() = runTest(dispatcher) {
        viewModel.press(TvKey.Home)
        advanceUntilIdle()
        assertEquals(0, refreshes)
        viewModel.press(TvKey.VolumeUp)
        viewModel.press(TvKey.ChannelDown)
        advanceUntilIdle()
        assertEquals(2, refreshes)
        result = TvResult.Failure(TvError.Offline)
        viewModel.press(TvKey.Mute)
        advanceUntilIdle()
        assertEquals(2, refreshes)
    }

    @Test
    fun `repeats of a held key don't queue up behind a slow TV`() = runTest(dispatcher) {
        viewModel.press(TvKey.VolumeUp)
        repeat(5) { viewModel.repeat(TvKey.VolumeUp) }
        advanceUntilIdle()
        assertEquals(1, sent)
        viewModel.repeat(TvKey.VolumeUp)
        advanceUntilIdle()
        assertEquals(2, sent)
    }

    /** Failure events a newly opened screen receives. */
    private fun TestScope.collectFailures(): Int {
        var count = 0
        val screen = launch { viewModel.failures.collect { count++ } }
        advanceUntilIdle()
        screen.cancel()
        advanceUntilIdle()
        return count
    }
}
