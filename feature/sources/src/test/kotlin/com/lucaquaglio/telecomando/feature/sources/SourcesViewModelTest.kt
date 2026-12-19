package com.lucaquaglio.telecomando.feature.sources

import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.InputSelector
import com.lucaquaglio.telecomando.core.data.remote.TvApps
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.app.TvComponent
import com.lucaquaglio.telecomando.core.network.app.TvIntent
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
    private val foreground = MutableStateFlow<String?>(null)
    private val opened = mutableListOf<String>()
    private val apps = object : TvApps {
        override val all = MutableStateFlow(emptyList<TvApp>())

        override suspend fun open(packageName: String): AppLaunch {
            opened += packageName
            return AppLaunch.Opened
        }
    }
    private val viewModel by lazy {
        SourcesViewModel(inputs, apps, foreground) { key ->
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

    @Test
    fun `an app listed first without a name shows with the name it has later`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        val intent = TvIntent(TvComponent("com.netflix.ninja", "Main"), "empty")
        apps.all.value = listOf(TvApp("", intent), TvApp("Netflix", intent))
        runCurrent()
        assertEquals(listOf(SourceApp("com.netflix.ninja", "Netflix")), viewModel.state.value.apps)
    }

    @Test
    fun `each app shows once, without the inputs, and the one in front is active`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        apps.all.value = listOf(
            "Netflix" to "com.netflix.ninja",
            "TV" to "org.droidtv.playtv",
            "Settings" to "org.droidtv.settings",
            "Install channels" to "org.droidtv.settings",
            "" to "com.example.unnamed",
        ).map { (label, name) -> TvApp(label, TvIntent(TvComponent(name, "Main"))) }
        foreground.value = "org.droidtv.settings"
        runCurrent()
        val netflix = SourceApp("com.netflix.ninja", "Netflix")
        val settings = SourceApp("org.droidtv.settings", "Settings", active = true)
        assertEquals(listOf(netflix, settings), viewModel.state.value.apps)
        viewModel.open(netflix)
        runCurrent()
        assertEquals(listOf("com.netflix.ninja"), opened)
    }
}
