package com.lucaquaglio.telecomando.feature.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.lucaquaglio.telecomando.core.data.connection.ConnectionScope
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Draws the widgets again when the TV in use is paired, renamed, switched or forgotten. Glance stops following a
 * widget's data soon after drawing it.
 */
class WidgetUpdates @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: PairingStore,
    @ConnectionScope private val scope: CoroutineScope,
) {
    /** Call it once, when the app's process starts. */
    fun start() {
        scope.launch {
            store.currentTv
                .distinctUntilChangedBy { it?.id to it?.name }
                // The widgets already show the one stored before.
                .drop(1)
                .collect { RemoteWidget().updateAll(context) }
        }
    }
}
