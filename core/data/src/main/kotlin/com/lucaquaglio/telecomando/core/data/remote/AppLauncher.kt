package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.app.applications
import com.lucaquaglio.telecomando.core.network.app.launch
import com.lucaquaglio.telecomando.core.network.getOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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

/** What's installed on the current TV. */
interface TvApps {
    /** In the TV's own order; empty until the TV has answered, and while it isn't connected. */
    val all: Flow<List<TvApp>>

    suspend fun open(packageName: String): AppLaunch
}

/**
 * Opens apps with the intents the TV itself lists, because their class names differ between app versions. The list
 * is slow to get, so it is kept while the connection's client is the same, and read again when someone starts
 * looking at it after [MAX_AGE].
 */
@Singleton
class ConnectionAppLauncher internal constructor(
    private val commands: CommandQueue,
    connection: Flow<ConnectionState>,
    private val time: TimeSource,
    private val client: () -> JointSpaceClient?,
) : AppLauncher,
    TvApps {
    @Inject
    internal constructor(commands: CommandQueue, connection: TvConnection) :
        this(commands, connection.state, TimeSource.Monotonic, connection::client)

    private class Known(
        val tv: JointSpaceClient,
        val apps: List<TvApp>,
        val read: TimeMark,
        /** An app didn't open: its intent may be out of date after an update. */
        val stale: Boolean = false,
    )

    private val known = MutableStateFlow<Known?>(null)
    private val refreshing = Mutex()

    override val all: Flow<List<TvApp>> = connection
        .map { (it as? ConnectionState.Connected)?.tv }
        .distinctUntilChanged()
        .flatMapLatest { tv -> if (tv != null) loaded() else flowOf(emptyList()) }
        .distinctUntilChanged()

    private fun loaded(): Flow<List<TvApp>> = channelFlow {
        launch { while (!refresh()) delay(RETRY) }
        known.collect { send(it?.takeIf { known -> known.tv === client() }?.apps.orEmpty()) }
    }

    /** One at a time, so that two observers don't both read the list. True once there is a recent one. */
    private suspend fun refresh(): Boolean = refreshing.withLock {
        val tv = client()
        val recent = known.value?.let { it.tv === tv && !it.stale && it.read.elapsedNow() < MAX_AGE } == true
        recent || tv != null && load(tv) != null
    }

    private suspend fun load(tv: JointSpaceClient): List<TvApp>? =
        tv.applications().getOrNull()?.also { known.value = Known(tv, it, time.markNow()) }

    override suspend fun launch(app: AppShortcut): AppLaunch = open(app.packageName)

    override suspend fun open(packageName: String): AppLaunch = commands.inOrder {
        val tv = client() ?: return@inOrder AppLaunch.Failed
        val kept = known.value?.takeIf { it.tv === tv && !it.stale }?.apps?.find(packageName)
        // Not in the kept list: ask again, it may have been installed since.
        val found = kept ?: run {
            val apps = load(tv) ?: return@inOrder AppLaunch.Failed
            apps.find(packageName) ?: return@inOrder AppLaunch.NotInstalled
        }
        if (tv.launch(found.intent) is TvResult.Success) {
            AppLaunch.Opened
        } else {
            // Still shown, but the next tap starts from a fresh list.
            known.value = known.value?.let { Known(it.tv, it.apps, it.read, stale = true) }
            AppLaunch.Failed
        }
    }

    private fun List<TvApp>.find(packageName: String) = find { it.intent.component.packageName == packageName }

    private companion object {
        val MAX_AGE = 10.minutes
        val RETRY = 5.seconds
    }
}
