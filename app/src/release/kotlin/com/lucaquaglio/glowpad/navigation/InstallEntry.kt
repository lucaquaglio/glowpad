package com.lucaquaglio.glowpad.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** The version for Google Play can't install an APK on the TV. The debug source set has the one that can. */
internal val installRoute: NavKey? = null

@Suppress("UnusedReceiverParameter")
internal fun EntryProviderScope<NavKey>.installEntry() = Unit
