package com.lucaquaglio.telecomando.feature.remote

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.Dispatchers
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
    private val viewModel by lazy { RemoteViewModel(MutableStateFlow(ConnectionState.NoTv)) { result } }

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
