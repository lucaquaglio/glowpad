package com.lucaquaglio.telecomando.feature.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.discovery.TvDiscovery
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class PairingUiState(
    val tvs: List<DiscoveredTv> = emptyList(),
    val searching: Boolean = false,
    val selectedHost: String? = null,
    val manualAddress: String = "",
    val manualError: ManualError? = null,
    val probing: Boolean = false,
) {
    val selected: DiscoveredTv? get() = tvs.firstOrNull { it.host == selectedHost }
}

sealed interface ManualError {
    data object Invalid : ManualError

    data class NotFound(val host: String) : ManualError
}

@HiltViewModel
class PairingViewModel @Inject constructor(private val discovery: TvDiscovery) : ViewModel() {
    private val state = MutableStateFlow(PairingUiState())
    val uiState: StateFlow<PairingUiState> = state.asStateFlow()

    private var search: Job? = null

    /** Starts (or restarts) a search; it stops on its own after [SEARCH_DURATION]. */
    fun search() {
        search?.cancel()
        state.update { it.copy(searching = true) }
        search = viewModelScope.launch {
            withTimeoutOrNull(SEARCH_DURATION) {
                discovery.discover().collect { found -> state.update { it.withTvs(found) } }
            }
            state.update { it.copy(searching = false) }
        }
    }

    fun select(host: String) = state.update { it.copy(selectedHost = host) }

    fun onManualAddressChange(value: String) = state.update { it.copy(manualAddress = value, manualError = null) }

    fun addManual() {
        // The keyboard's Done key stays active while a probe runs; one probe at a time keeps results in order.
        if (state.value.probing) return
        val host = state.value.manualAddress.trim()
        if (!IPV4.matches(host)) {
            state.update { it.copy(manualError = ManualError.Invalid) }
            return
        }
        state.update { it.copy(probing = true, manualError = null) }
        viewModelScope.launch {
            val tv = discovery.probe(host)
            state.update { current ->
                if (tv == null) {
                    current.copy(probing = false, manualError = ManualError.NotFound(host))
                } else {
                    current.withTvs(listOf(tv)).copy(probing = false, manualAddress = "", selectedHost = tv.host)
                }
            }
        }
    }

    private fun PairingUiState.withTvs(found: List<DiscoveredTv>): PairingUiState {
        val merged = (tvs + found).distinctBy { it.host }
        // Pick the first supported TV automatically, so the common one-TV home needs no tap.
        val selected = selectedHost ?: merged.firstOrNull { it.supported }?.host
        return copy(tvs = merged, selectedHost = selected)
    }

    companion object {
        val SEARCH_DURATION = 15.seconds
        private val IPV4 = Regex("""^((25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(25[0-5]|2[0-4]\d|1?\d?\d)$""")
    }
}
