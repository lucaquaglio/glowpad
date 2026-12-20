package com.lucaquaglio.glowpad.feature.install.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation 3 key for installing an APK on the current TV. */
@Serializable
data object InstallRoute : NavKey
