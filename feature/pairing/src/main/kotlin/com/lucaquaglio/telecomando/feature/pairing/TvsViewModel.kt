package com.lucaquaglio.telecomando.feature.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.store.PairedTvs
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TvsState(
    val tvs: List<PairedTv>,
    val currentHost: String?,
    /** The last change couldn't be saved on this phone. */
    val failed: Boolean = false,
)

@HiltViewModel
class TvsViewModel internal constructor(private val tvs: PairedTvs, currentTv: Flow<PairedTv?>) : ViewModel() {
    @Inject
    constructor(tvs: PairedTvs, store: PairingStore) : this(tvs, store.currentTv)

    private val failed = MutableStateFlow(false)

    /** Null until the list is read. */
    val state: StateFlow<TvsState?> =
        combine(tvs.all, currentTv, failed) { all, current, failed -> TvsState(all, current?.host, failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun select(tv: PairedTv) = save { tvs.select(tv.host) }

    /** A blank name is ignored. */
    fun rename(tv: PairedTv, name: String) {
        val wanted = name.trim()
        if (wanted.isNotEmpty()) save { tvs.rename(tv.host, wanted) }
    }

    fun forget(tv: PairedTv) = save { tvs.forget(tv.host) }

    private fun save(change: suspend () -> Unit) {
        viewModelScope.launch {
            failed.value = try {
                change()
                false
            } catch (_: IOException) {
                true
            } catch (_: GeneralSecurityException) {
                true
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
