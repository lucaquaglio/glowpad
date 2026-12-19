package com.lucaquaglio.telecomando.core.data.connection

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lucaquaglio.telecomando.core.data.R
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lets the app reach the TV while it isn't on screen. Android cuts an app off the network soon after it leaves the
 * screen, also while one of its Quick Settings tiles is showing, unless a foreground service runs. It lets one start
 * only right after a tap on a tile or widget, so until then their TV can look offline when it isn't.
 */
@Singleton
class BackgroundAccess @Inject constructor(@ApplicationContext private val context: Context) {
    internal val holders = MutableStateFlow(0)
    internal val running = MutableStateFlow(false)

    /** True while the service runs; without it, an offline TV may just be out of the app's reach. */
    val granted: StateFlow<Boolean> = running.asStateFlow()

    /** Runs [block] with network access. Call it right after a tap. */
    suspend fun <T> request(block: suspend () -> T): T = keep {
        if (start()) withTimeoutOrNull(START_TIMEOUT) { running.first { it } }
        block()
    }

    /** Runs [block]; access granted before or meanwhile lasts until it ends. */
    suspend fun <T> keep(block: suspend () -> T): T {
        holders.update { it + 1 }
        try {
            return block()
        } finally {
            holders.update { it - 1 }
        }
    }

    private fun start(): Boolean = try {
        ContextCompat.startForegroundService(context, Intent(context, BackgroundAccessService::class.java))
        true
    } catch (e: IllegalStateException) {
        // Not allowed from the background at this moment; the TV will look offline.
        Log.w(TAG, "No network access in the background", e)
        false
    }

    private companion object {
        const val TAG = "BackgroundAccess"
        val START_TIMEOUT = 2.seconds
    }
}

/** Runs until nobody needs [BackgroundAccess]. It stops itself: Android crashes an app that stops one too early. */
@AndroidEntryPoint
class BackgroundAccessService : Service() {
    @Inject lateinit var access: BackgroundAccess

    @Inject
    @ConnectionScope
    lateinit var scope: CoroutineScope

    private var ending: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_MIN)
            .setName(getString(R.string.background_channel))
            .build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.background_tv)
            .setContentTitle(getString(R.string.background_title))
            .build()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        access.running.value = true
        ending?.cancel()
        ending = scope.launch(Dispatchers.Main) {
            access.holders.first { it == 0 }
            access.running.value = false
            // Keeps running if it was started again meanwhile.
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ending?.cancel()
        access.running.value = false
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "tv_connection"
        const val NOTIFICATION_ID = 1
    }
}
