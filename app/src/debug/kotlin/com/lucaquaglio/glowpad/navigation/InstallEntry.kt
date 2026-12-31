package com.lucaquaglio.glowpad.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.lucaquaglio.glowpad.feature.install.InstallScreen
import com.lucaquaglio.glowpad.feature.install.navigation.InstallRoute

/** Installing an APK on the TV is only in debug builds: Google Play's rules don't clearly allow it. See ADR 0002. */
internal val installRoute: NavKey? = InstallRoute

internal fun EntryProviderScope<NavKey>.installEntry() {
    entry<InstallRoute> { InstallScreen() }
}
