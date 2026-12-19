package com.lucaquaglio.telecomando.feature.sources

import com.lucaquaglio.telecomando.core.data.remote.InputSelector
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SourcesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var accepts = true
    private val pressed = mutableListOf<TvKey>()
    private val inputs = object : InputSelector {
        override val active = MutableStateFlow<TvInput?>(null)

        override suspend fun select(input: TvInput): Boolean {
            if (accepts) active.value = input
            return accepts
        }
    }
    private val viewModel by lazy {
        SourcesViewModel(inputs) { key ->
            pressed += key
            TvResult.Success(Unit)
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a refused input says so and buzzes until a tap works`() = runTest(dispatcher) {
        var buzzes = 0
        backgroundScope.launch { viewModel.state.collect {} }
        backgroundScope.launch { viewModel.failures.collect { buzzes++ } }
        viewModel.select(TvInput.Hdmi1)
        runCurrent()
        assertEquals(SourcesState(TvInput.Hdmi1), viewModel.state.value)
        accepts = false
        viewModel.select(TvInput.Hdmi2)
        runCurrent()
        assertEquals(SourcesState(TvInput.Hdmi1, failed = true), viewModel.state.value)
        assertEquals(1, buzzes)
        viewModel.showList()
        runCurrent()
        assertEquals(SourcesState(TvInput.Hdmi1), viewModel.state.value)
        assertEquals(listOf(TvKey.Source), pressed)
    }
}
