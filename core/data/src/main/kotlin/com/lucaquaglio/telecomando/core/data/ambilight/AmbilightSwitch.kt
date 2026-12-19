package com.lucaquaglio.telecomando.core.data.ambilight

import javax.inject.Inject
import javax.inject.Singleton

/** Ambilight on and off with one key. */
@Singleton
class AmbilightSwitch @Inject constructor(private val ambilight: AmbilightRepository) {
    /** The TV doesn't go back by itself to the mode it had before it was turned off. */
    @Volatile
    private var last: AmbilightMode = AmbilightMode.FollowVideo

    /** True if it's on now, false if it's off, null if the TV didn't do it. */
    suspend fun toggle(): Boolean? {
        val now = ambilight.mode() ?: return null
        val wanted = if (now == AmbilightMode.Off) last else AmbilightMode.Off
        // Other can't be set again.
        if (now != AmbilightMode.Off && now != AmbilightMode.Other) last = now
        return if (ambilight.setMode(wanted)) wanted != AmbilightMode.Off else null
    }
}
