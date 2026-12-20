package com.lucaquaglio.glowpad.core.network.adb

import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay

/** Notices a write that takes longer than [timeout]: a socket's own timeout is only for reads. */
internal class WriteWatch(private val timeout: Duration) {
    @Volatile private var started: TimeMark? = null

    fun write(block: () -> Unit) {
        started = TimeSource.Monotonic.markNow()
        try {
            block()
        } finally {
            started = null
        }
    }

    /** Returns once a write is stuck. */
    suspend fun awaitStuck() {
        while ((started?.elapsedNow() ?: Duration.ZERO) < timeout) delay(timeout / CHECKS)
    }

    private companion object {
        const val CHECKS = 10
    }
}
