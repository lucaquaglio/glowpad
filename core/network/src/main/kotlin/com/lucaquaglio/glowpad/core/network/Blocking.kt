package com.lucaquaglio.glowpad.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async

/**
 * Runs [work], which blocks, away from the caller. Unlike `withContext`, a cancelled caller doesn't wait for it: work
 * stuck in another app's file provider can't be interrupted, so it's left to end by itself.
 */
suspend fun <T> abandonable(work: () -> T): T = CoroutineScope(Dispatchers.IO).async { work() }.await()
