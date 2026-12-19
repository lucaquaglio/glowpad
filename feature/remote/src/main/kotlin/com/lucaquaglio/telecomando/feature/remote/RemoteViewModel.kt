package com.lucaquaglio.telecomando.feature.remote

import androidx.lifecycle.ViewModel
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class RemoteViewModel @Inject constructor(connection: TvConnection) : ViewModel() {
    /** Observed with the screen's lifecycle, so the heartbeat stops when the app leaves the screen. */
    val connection: StateFlow<ConnectionState> = connection.state
}
