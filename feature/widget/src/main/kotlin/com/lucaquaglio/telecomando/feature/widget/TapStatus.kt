package com.lucaquaglio.telecomando.feature.widget

import androidx.annotation.StringRes
import com.lucaquaglio.telecomando.core.model.PairedTv
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The line under the TV's name: what the last tap did. */
internal data class WidgetStatus(@StringRes val text: Int, val number: Int? = null, val tvId: String? = null) {
    /** Not under the name of a TV selected since. */
    fun isAbout(tv: PairedTv?) = tv != null && tv.id == tvId
}

/** Taps can overlap, and an earlier one can end later: only the latest decides what the widget shows. */
internal class TapStatus {
    private val latest = AtomicInteger()
    private val _shown = MutableStateFlow<WidgetStatus?>(null)
    val shown: StateFlow<WidgetStatus?> = _shown.asStateFlow()

    /** Call it when the tap arrives; the result identifies the tap. */
    fun tapped(): Int = latest.incrementAndGet()

    /** Null clears it. */
    fun show(tap: Int, status: WidgetStatus?) {
        _shown.update { if (tap == latest.get()) status else it }
    }
}
