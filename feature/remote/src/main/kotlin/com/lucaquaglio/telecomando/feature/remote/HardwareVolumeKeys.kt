package com.lucaquaglio.telecomando.feature.remote

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import com.lucaquaglio.telecomando.core.network.input.TvKey

/**
 * While [enabled], the phone's volume keys go to the TV instead of changing the phone's volume. [onKey] gets
 * `held = true` for the repeats Android sends while a key is kept down.
 */
@Composable
internal fun HardwareVolumeKeys(enabled: Boolean, onKey: (key: TvKey, held: Boolean) -> Unit) {
    val view = LocalView.current
    val currentOnKey by rememberUpdatedState(onKey)
    DisposableEffect(view, enabled) {
        // Runs after the views and before the window, which is what would change the phone's volume.
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _, event ->
            val key = volumeKey(event.keyCode)
            if (key != null && event.action == KeyEvent.ACTION_DOWN) currentOnKey(key, event.repeatCount > 0)
            key != null
        }
        if (enabled) ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose { if (enabled) ViewCompat.removeOnUnhandledKeyEventListener(view, listener) }
    }
}

private fun volumeKey(keyCode: Int): TvKey? = when (keyCode) {
    KeyEvent.KEYCODE_VOLUME_UP -> TvKey.VolumeUp
    KeyEvent.KEYCODE_VOLUME_DOWN -> TvKey.VolumeDown
    KeyEvent.KEYCODE_VOLUME_MUTE -> TvKey.Mute
    else -> null
}
