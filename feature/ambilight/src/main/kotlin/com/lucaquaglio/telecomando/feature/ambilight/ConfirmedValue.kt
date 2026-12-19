package com.lucaquaglio.telecomando.feature.ambilight

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A value that lives on the TV. A change shows at once and is taken back if the TV doesn't make it. Answers to reads
 * that overlap a change are dropped: they may hold the old value. Used from the main thread only.
 */
internal class ConfirmedValue<T : Any>(private val read: suspend () -> T?) {
    private val _value = MutableStateFlow<T?>(null)
    val value: StateFlow<T?> = _value.asStateFlow()

    private var version = 0
    private var pending = 0

    /** Read from the TV; a failed read keeps the last value. */
    suspend fun refresh() {
        if (pending > 0) return
        val before = version
        val now = read()
        if (now != null && version == before) _value.value = now
    }

    /** Show [wanted] and [send] it. False if the TV didn't take it. */
    suspend fun change(wanted: T, send: suspend (T) -> Boolean): Boolean {
        version++
        pending++
        _value.value = wanted
        val taken = try {
            send(wanted)
        } finally {
            pending--
            version++
        }
        if (!taken && pending == 0) {
            _value.value = null
            refresh()
        }
        return taken
    }

    fun clear() {
        version++
        _value.value = null
    }
}
