package com.lucaquaglio.telecomando.feature.pairing.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation 3 key for entering the PIN the TV at [host] shows. [openedAtMillis] lets a screen restored after
 * process death see that pairing already finished, instead of asking for a new code.
 */
@Serializable
data class PinRoute(val host: String, val name: String, val openedAtMillis: Long = System.currentTimeMillis()) :
    NavKey
