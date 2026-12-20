package com.lucaquaglio.glowpad

import android.app.Application
import com.lucaquaglio.glowpad.feature.widget.WidgetUpdates
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GlowpadApplication : Application() {
    @Inject lateinit var widgets: WidgetUpdates

    override fun onCreate() {
        super.onCreate()
        widgets.start()
    }
}
