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
 * is slow to get, so it is kept while the connection's client is the same, for [MAX_AGE] at most.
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

    /** Held while the list is read or an app is opened, so they don't undo each other's [known]. */
    private val access = Mutex()

    override val all: Flow<List<TvApp>> = connection
        .map { (it as? ConnectionState.Connected)?.tv?.id }
        .distinctUntilChanged()
        .flatMapLatest { tv -> if (tv != null) loaded() else flowOf(emptyList()) }
        .distinctUntilChanged()

    private fun loaded(): Flow<List<TvApp>> = channelFlow {
        launch {
            while (true) {
                access.withLock { client()?.let { tv -> recent(tv) ?: load(tv) } }
                delay(CHECK)
            }
        }
        known.collect { send(it?.takeIf { known -> known.tv === client() }?.apps.orEmpty()) }
    }

    private fun recent(tv: JointSpaceClient): List<TvApp>? =
        known.value?.takeIf { it.tv === tv && !it.stale && it.read.elapsedNow() < MAX_AGE }?.apps

    private suspend fun load(tv: JointSpaceClient): List<TvApp>? =
        tv.applications().getOrNull()?.also { known.value = Known(tv, it, time.markNow()) }

    override suspend fun launch(app: AppShortcut): AppLaunch = open(app.packageName)

    override suspend fun open(packageName: String): AppLaunch = commands.inOrder(client, AppLaunch.Failed) { tv ->
        access.withLock { if (client() === tv) open(tv, packageName) else AppLaunch.Failed }
    }

    private suspend fun open(tv: JointSpaceClient, packageName: String): AppLaunch {
        // Not in the kept list: ask again, it may have been installed since.
        val apps = recent(tv)?.takeIf { it.find(packageName) != null } ?: load(tv)
        val found = apps?.find(packageName)
            ?: return if (apps == null) AppLaunch.Failed else AppLaunch.NotInstalled
        return if (tv.launch(found.intent) is TvResult.Success) {
            AppLaunch.Opened
        } else {
            // Still shown until it is read again, which the next tap does if nobody else has.
            known.value = known.value?.let { Known(it.tv, it.apps, it.read, stale = true) }
            AppLaunch.Failed
        }
    }

    private fun List<TvApp>.find(packageName: String) = find { it.intent.component.packageName == packageName }

    private companion object {
        val MAX_AGE = 10.minutes

        /** How soon an observer gets a list that failed, expired or went stale. */
        val CHECK = 5.seconds
    }
}
