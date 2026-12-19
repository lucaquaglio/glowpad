package com.lucaquaglio.telecomando.core.data.remote

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Sends commands to the TV one at a time, in the order they were tapped, whatever their kind: Home tapped after
 * Netflix must reach the TV after it, even when opening Netflix has to wait for the TV's app list.
 */
@Singleton
class CommandQueue @Inject constructor() {
    private val order = Mutex()

    internal suspend fun <T> inOrder(command: suspend () -> T): T = order.withLock { command() }
}
