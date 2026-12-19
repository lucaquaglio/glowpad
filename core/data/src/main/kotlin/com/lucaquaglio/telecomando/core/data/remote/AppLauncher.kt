package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.app.applications
import com.lucaquaglio.telecomando.core.network.app.launch
import com.lucaquaglio.telecomando.core.network.getOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The apps with their own button on the remote, by the package they have on the TV. */
enum class AppShortcut(internal val packageName: String) {
    Netflix("com.netflix.ninja"),
    YouTube("com.google.android.youtube.tv"),
    PrimeVideo("com.amazon.amazonvideo.livingroom"),
}

enum class AppLaunch { Opened, NotInstalled, Failed }

/** Opens apps on the current TV. */
fun interface AppLauncher {
    suspend fun launch(app: AppShortcut): AppLaunch
}

/**
 * Opens apps with the intents the TV itself lists, because their class names differ between app versions. The list
 * is slow to get, so it is kept for as long as the connection's client is the same.
 */
@Singleton
class ConnectionAppLauncher internal constructor(private val client: () -> JointSpaceClient?) : AppLauncher {
    @Inject
    internal constructor(connection: TvConnection) : this(connection::client)

    private val lock = Mutex()
    private var known: Pair<JointSpaceClient, List<TvApp>>? = null

    override suspend fun launch(app: AppShortcut): AppLaunch = lock.withLock {
        val tv = client() ?: return@withLock AppLaunch.Failed
        val kept = known?.takeIf { it.first === tv }?.second?.find(app)
        // Not in the kept list: ask again, it may have been installed since.
        val found = kept ?: run {
            val apps = tv.applications().getOrNull() ?: return@withLock AppLaunch.Failed
            known = tv to apps
            apps.find(app) ?: return@withLock AppLaunch.NotInstalled
        }
        if (tv.launch(found.intent) is TvResult.Success) {
            AppLaunch.Opened
        } else {
            // The kept intent may be out of date after an app update: the next tap starts from a fresh list.
            known = null
            AppLaunch.Failed
        }
    }

    private fun List<TvApp>.find(app: AppShortcut) = find { it.intent.component.packageName == app.packageName }
}
