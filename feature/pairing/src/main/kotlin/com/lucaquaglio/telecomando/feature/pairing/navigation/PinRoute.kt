package com.lucaquaglio.telecomando.feature.pairing.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation 3 key for entering the PIN the TV at [host] shows. */
@Serializable
data class PinRoute(val host: String, val name: String) : NavKey
