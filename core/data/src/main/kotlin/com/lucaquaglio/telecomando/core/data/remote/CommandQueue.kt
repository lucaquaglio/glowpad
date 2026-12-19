package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Sends commands to the TV one at a time, in the order they were tapped, whatever their kind: Home tapped after
 * Netflix must reach the TV after it, even when opening Netflix has to wait for the TV's app list. One still waiting
 * when the user switches to another TV is dropped.
 */
@Singleton
class CommandQueue @Inject constructor() {
    private val order = Mutex()

    /** Runs [command] on the TV that [client] gives now; [otherwise] if there is none, or no longer that one. */
    internal suspend fun <T> inOrder(
        client: () -> JointSpaceClient?,
        otherwise: T,
        command: suspend (JointSpaceClient) -> T,
    ): T {
        val tv = client() ?: return otherwise
        return order.withLock { if (client() === tv) command(tv) else otherwise }
    }
}
