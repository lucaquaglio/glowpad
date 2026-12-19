package com.lucaquaglio.telecomando.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.InputSelector
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvApps
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SourcesState(
    /** Null when the TV shows something else, or when it can't be known. */
    val active: TvInput? = null,
    /** The last tap didn't reach the TV. */
    val failed: Boolean = false,
    val apps: List<SourceApp> = emptyList(),
)

/** An app on the TV; [active] while it is in front. */
data class SourceApp(val packageName: String, val label: String, val active: Boolean = false)

@HiltViewModel
class SourcesViewModel internal constructor(
    private val inputs: InputSelector,
    private val apps: TvApps,
    foreground: Flow<String?>,
    private val keys: KeySender,
) : ViewModel() {
    @Inject
    constructor(inputs: InputSelector, apps: TvApps, live: TvLiveValues, keys: KeySender) :
        this(inputs, apps, live.values.map { it.app }, keys)

    private val failed = MutableStateFlow(false)

    val state: StateFlow<SourcesState> =
        combine(inputs.active, failed, apps.all.map(::grid), foreground) { input, failed, grid, app ->
            SourcesState(input, failed, grid.map { it.copy(active = it.packageName == app) })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SourcesState())

    /** One event per failed tap, consumed once. */
    private val _failures = Channel<Unit>(Channel.BUFFERED)
    val failures: Flow<Unit> = _failures.receiveAsFlow()

    fun select(input: TvInput) = report { inputs.select(input) }

    fun open(app: SourceApp) = report { apps.open(app.packageName) == AppLaunch.Opened }

    /** The TV's own input list, for when the direct buttons don't work. */
    fun showList() = report { keys.press(TvKey.Source) is TvResult.Success }

    private fun report(command: suspend () -> Boolean) {
        viewModelScope.launch {
            val accepted = command()
            failed.value = !accepted
            if (!accepted) _failures.send(Unit)
        }
    }

    /** The TV lists some apps once per page, like its settings, and the inputs have their own buttons. */
    private fun grid(apps: List<TvApp>): List<SourceApp> = apps
        .map { SourceApp(it.intent.component.packageName, it.label) }
        .filter { it.label.isNotBlank() && it.packageName !in inputPackages }
        .distinctBy { it.packageName }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        val inputPackages = TvInput.entries.map { it.packageName }.toSet()
    }
}
