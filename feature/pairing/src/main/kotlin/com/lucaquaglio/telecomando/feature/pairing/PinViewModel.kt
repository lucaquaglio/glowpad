package com.lucaquaglio.telecomando.feature.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.pairing.PairingRepository
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.feature.pairing.navigation.PinRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PinUiState(
    val tvName: String,
    val pin: String = "",
    val step: PinStep = PinStep.Requesting,
    val error: PinError? = null,
) {
    val canPair: Boolean get() = step == PinStep.Entering && pin.length == PIN_LENGTH

    companion object {
        const val PIN_LENGTH = 4
    }
}

enum class PinStep {
    /** Asking the TV to show a code. */
    Requesting,

    /** The code is on the TV; waiting for the user. */
    Entering,

    /** Checking the code with the TV. */
    Confirming,

    /** Paired and saved. */
    Paired,

    /** The TV couldn't be asked for a code; only retrying helps. */
    Failed,
}

sealed interface PinError {
    /** The code didn't match; the TV now shows a new one. */
    data object WrongPin : PinError

    /** The TV stopped answering. */
    data object Unreachable : PinError

    /** Anything else the TV said no to, such as an expired code. */
    data object Refused : PinError
}

@HiltViewModel(assistedFactory = PinViewModel.Factory::class)
class PinViewModel @AssistedInject constructor(
    @Assisted private val route: PinRoute,
    private val pairing: PairingRepository,
) : ViewModel() {
    private val state = MutableStateFlow(PinUiState(tvName = route.name))
    val uiState: StateFlow<PinUiState> = state.asStateFlow()

    init {
        requestCode()
    }

    /** Asks the TV for a (new) code. */
    fun requestCode(error: PinError? = null) {
        state.update { it.copy(step = PinStep.Requesting, pin = "", error = error) }
        viewModelScope.launch {
            val result = pairing.start(route.host, route.name)
            state.update {
                when (result) {
                    is TvResult.Success -> it.copy(step = PinStep.Entering)
                    is TvResult.Failure -> it.copy(step = PinStep.Failed, error = result.error.toPinError())
                }
            }
        }
    }

    fun onPinChange(value: String) {
        val digits = value.filter(Char::isDigit).take(PinUiState.PIN_LENGTH)
        state.update { it.copy(pin = digits, error = if (digits.isEmpty()) it.error else null) }
    }

    fun pair() {
        val current = state.value
        if (!current.canPair) return
        state.update { it.copy(step = PinStep.Confirming, error = null) }
        viewModelScope.launch {
            when (val result = pairing.confirm(current.pin)) {
                is TvResult.Success -> state.update { it.copy(step = PinStep.Paired) }
                // A rejected code is used up on Philips TVs: ask for a fresh one straight away.
                is TvResult.Failure -> if (result.error == TvError.WrongPin) {
                    requestCode(PinError.WrongPin)
                } else {
                    state.update { it.copy(step = PinStep.Failed, error = result.error.toPinError()) }
                }
            }
        }
    }

    override fun onCleared() {
        // Close the half-open pairing connection even though viewModelScope is already cancelled.
        @Suppress("OPT_IN_USAGE")
        kotlinx.coroutines.GlobalScope.launch { withContext(NonCancellable) { pairing.cancel() } }
    }

    private fun TvError.toPinError(): PinError = when (this) {
        TvError.WrongPin -> PinError.WrongPin
        TvError.Offline, TvError.Timeout -> PinError.Unreachable
        else -> PinError.Refused
    }

    @AssistedFactory
    interface Factory {
        fun create(route: PinRoute): PinViewModel
    }
}
