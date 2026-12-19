package com.lucaquaglio.telecomando.feature.ambilight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [mode] and [brightness] are null until the TV has said, and while it isn't connected. */
data class AmbilightState(
    val mode: AmbilightMode? = null,
    val brightness: Int? = null,
    /** The last change didn't reach the TV. */
    val failed: Boolean = false,
)

@HiltViewModel
class AmbilightViewModel internal constructor(
    connection: Flow<ConnectionState>,
    private val ambilight: AmbilightRepository,
) : ViewModel() {
    @Inject
    constructor(connection: TvConnection, ambilight: AmbilightRepository) : this(connection.state, ambilight)

    private val mode = ConfirmedValue(ambilight::mode)
    private val brightness = ConfirmedValue(ambilight::brightness)
    private val failed = MutableStateFlow(false)
    private var changes = 0

    /** One event per failed change, consumed once. */
    private val _failures = Channel<Unit>(Channel.BUFFERED)
    val failures: Flow<Unit> = _failures.receiveAsFlow()

    /** Read while someone is looking, so changes made with the TV's own remote show up too. */
    val state: StateFlow<AmbilightState> = connection
        .map { it is ConnectionState.Connected }
        .distinctUntilChanged()
        .flatMapLatest { connected -> if (connected) live() else cleared() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AmbilightState())

    fun setMode(wanted: AmbilightMode) = report { mode.change(wanted, ambilight::setMode) }

    /** One step up or down from the shown brightness; nothing until the TV has said what it is. */
    fun stepBrightness(step: Int) {
        val now = brightness.value.value ?: return
        val wanted = (now + step).coerceIn(AmbilightRepository.BRIGHTNESS)
        if (wanted != now) report { brightness.change(wanted, ambilight::setBrightness) }
    }

    private fun report(change: suspend () -> Boolean) {
        // Undispatched: the new value shows before a second tap can build on the old one.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val id = ++changes
            val taken = change()
            // A refused change answers only after reading the TV's value back; by then a newer one may have worked.
            if (id == changes) failed.value = !taken
            if (!taken) _failures.send(Unit)
        }
    }

    private fun live(): Flow<AmbilightState> = channelFlow {
        // Apart, because the TV can take seconds to say its brightness.
        launch { every(MODE_INTERVAL, mode::refresh) }
        launch { every(BRIGHTNESS_INTERVAL, brightness::refresh) }
        combine(mode.value, brightness.value, failed, ::AmbilightState).collect { send(it) }
    }

    private fun cleared(): Flow<AmbilightState> = flow {
        mode.clear()
        brightness.clear()
        failed.value = false
        emit(AmbilightState())
    }

    private suspend fun every(interval: Duration, action: suspend () -> Unit) {
        while (true) {
            action()
            delay(interval)
        }
    }

    private companion object {
        val MODE_INTERVAL = 2.seconds
        val BRIGHTNESS_INTERVAL = 10.seconds
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
