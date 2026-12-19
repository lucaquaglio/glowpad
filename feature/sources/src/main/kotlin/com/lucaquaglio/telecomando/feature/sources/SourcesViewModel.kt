package com.lucaquaglio.telecomando.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.remote.InputSelector
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvInput
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SourcesState(
    /** Null when the TV shows something else, or when it can't be known. */
    val active: TvInput? = null,
    /** The last tap didn't reach the TV. */
    val failed: Boolean = false,
)

@HiltViewModel
class SourcesViewModel @Inject constructor(private val inputs: InputSelector, private val keys: KeySender) :
    ViewModel() {
    private val failed = MutableStateFlow(false)

    val state: StateFlow<SourcesState> = combine(inputs.active, failed, ::SourcesState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SourcesState())

    /** One event per failed tap, consumed once. */
    private val _failures = Channel<Unit>(Channel.BUFFERED)
    val failures: Flow<Unit> = _failures.receiveAsFlow()

    fun select(input: TvInput) = report { inputs.select(input) }

    /** The TV's own input list, for when the direct buttons don't work. */
    fun showList() = report { keys.press(TvKey.Source) is TvResult.Success }

    private fun report(command: suspend () -> Boolean) {
        viewModelScope.launch {
            val accepted = command()
            failed.value = !accepted
            if (!accepted) _failures.send(Unit)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
