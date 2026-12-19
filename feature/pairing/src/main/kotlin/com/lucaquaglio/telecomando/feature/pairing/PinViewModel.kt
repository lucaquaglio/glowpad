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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    /** This phone couldn't save the pairing; trying again saves it without a new code. */
    data object Storage : PinError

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

    @Volatile private var attemptId: Long? = null

    init {
        viewModelScope.launch {
            // Restored after process death with the pairing already done: go straight on.
            if (pairing.isPairedSince(route.host, route.openedAtMillis)) {
                state.update { it.copy(step = PinStep.Paired) }
            } else {
                requestCode()
            }
        }
    }

    /** Asks the TV for a (new) code. */
    fun requestCode(error: PinError? = null) {
        state.update { it.copy(step = PinStep.Requesting, pin = "", error = error) }
        viewModelScope.launch {
            val result = pairing.start(route.host, route.name)
            state.update {
                when (result) {
                    is TvResult.Success -> {
                        attemptId = result.value
                        it.copy(step = PinStep.Entering)
                    }
                    is TvResult.Failure -> it.copy(step = PinStep.Failed, error = result.error.toPinError())
                }
            }
        }
    }

    fun onPinChange(value: String) {
        // Any script's digits (e.g. full-width １２３４) become the ASCII digits the TV compares against.
        val digits = value.mapNotNull { c -> Character.digit(c, DECIMAL).takeIf { it >= 0 }?.let { '0' + it } }
            .joinToString("")
            .take(PinUiState.PIN_LENGTH)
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
                is TvResult.Failure -> when (result.error) {
                    TvError.WrongPin -> requestCode(PinError.WrongPin)
                    // The TV already said yes: keep the code so "Pair" retries only the save.
                    TvError.Storage -> state.update { it.copy(step = PinStep.Entering, error = PinError.Storage) }
                    else -> state.update { it.copy(step = PinStep.Failed, error = result.error.toPinError()) }
                }
            }
        }
    }

    override fun onCleared() {
        // Only this screen's attempt: a newer one started from another screen stays open.
        attemptId?.let(pairing::cancel)
    }

    private fun TvError.toPinError(): PinError = when (this) {
        TvError.WrongPin -> PinError.WrongPin
        TvError.Storage -> PinError.Storage
        TvError.Offline, TvError.Timeout -> PinError.Unreachable
        else -> PinError.Refused
    }

    private companion object {
        const val DECIMAL = 10
    }

    @AssistedFactory
    interface Factory {
        fun create(route: PinRoute): PinViewModel
    }
}
