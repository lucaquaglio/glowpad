package com.lucaquaglio.telecomando

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.feature.pairing.navigation.PairingRoute
import com.lucaquaglio.telecomando.feature.remote.navigation.RemoteRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Decides the first screen: the remote when a TV is already paired, otherwise pairing. */
@HiltViewModel
class StartViewModel @Inject constructor(store: PairingStore) : ViewModel() {
    private val start = MutableStateFlow<NavKey?>(null)

    /** Null until the stored pairing has been read; the splash screen stays up until then. */
    val startRoute: StateFlow<NavKey?> = start.asStateFlow()

    init {
        viewModelScope.launch {
            start.value = if (store.currentTv.first() != null) RemoteRoute else PairingRoute
        }
    }
}
