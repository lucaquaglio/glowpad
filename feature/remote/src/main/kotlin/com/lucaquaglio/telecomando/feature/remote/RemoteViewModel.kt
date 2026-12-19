package com.lucaquaglio.telecomando.feature.remote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the last key press did; [id] grows with each press, so two equal outcomes still count as new. */
data class KeyFeedback(val key: TvKey, val sent: Boolean, val id: Long)

@HiltViewModel
class RemoteViewModel @Inject constructor(connection: TvConnection, private val keys: KeySender) : ViewModel() {
    /** Observed with the screen's lifecycle, so the heartbeat stops when the app leaves the screen. */
    val connection: StateFlow<ConnectionState> = connection.state

    private val _feedback = MutableStateFlow<KeyFeedback?>(null)
    val feedback: StateFlow<KeyFeedback?> = _feedback.asStateFlow()
    private var presses = 0L

    fun press(key: TvKey) {
        val id = ++presses
        viewModelScope.launch {
            val sent = keys.press(key) is TvResult.Success
            _feedback.value = KeyFeedback(key, sent, id)
        }
    }
}
