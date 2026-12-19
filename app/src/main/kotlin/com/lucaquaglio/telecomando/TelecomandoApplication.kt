package com.lucaquaglio.telecomando

import android.app.Application
import com.lucaquaglio.telecomando.feature.widget.WidgetUpdates
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class TelecomandoApplication : Application() {
    @Inject lateinit var widgets: WidgetUpdates

    override fun onCreate() {
        super.onCreate()
        widgets.start()
    }
}
