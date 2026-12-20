package com.lucaquaglio.glowpad.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.lucaquaglio.glowpad.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.glowpad.core.data.ambilight.ConnectionAmbilightRepository
import com.lucaquaglio.glowpad.core.data.connection.ConnectionScope
import com.lucaquaglio.glowpad.core.data.connection.DefaultTvClientFactory
import com.lucaquaglio.glowpad.core.data.connection.NetworkTvFinder
import com.lucaquaglio.glowpad.core.data.connection.TvClientFactory
import com.lucaquaglio.glowpad.core.data.connection.TvFinder
import com.lucaquaglio.glowpad.core.data.discovery.LanScan
import com.lucaquaglio.glowpad.core.data.discovery.NetworkTvAnnouncements
import com.lucaquaglio.glowpad.core.data.discovery.NetworkTvDiscovery
import com.lucaquaglio.glowpad.core.data.discovery.SocketLanScan
import com.lucaquaglio.glowpad.core.data.discovery.TvAnnouncements
import com.lucaquaglio.glowpad.core.data.discovery.TvDiscovery
import com.lucaquaglio.glowpad.core.data.install.AdbApkInstaller
import com.lucaquaglio.glowpad.core.data.install.ApkInstaller
import com.lucaquaglio.glowpad.core.data.pairing.DefaultPairingClientFactory
import com.lucaquaglio.glowpad.core.data.pairing.DefaultPairingRepository
import com.lucaquaglio.glowpad.core.data.pairing.PairingClientFactory
import com.lucaquaglio.glowpad.core.data.pairing.PairingRepository
import com.lucaquaglio.glowpad.core.data.remote.AppLauncher
import com.lucaquaglio.glowpad.core.data.remote.ConnectionAppLauncher
import com.lucaquaglio.glowpad.core.data.remote.ConnectionInputSelector
import com.lucaquaglio.glowpad.core.data.remote.ConnectionKeySender
import com.lucaquaglio.glowpad.core.data.remote.InputSelector
import com.lucaquaglio.glowpad.core.data.remote.KeySender
import com.lucaquaglio.glowpad.core.data.remote.MagicPacketWaker
import com.lucaquaglio.glowpad.core.data.remote.TvApps
import com.lucaquaglio.glowpad.core.data.remote.TvWaker
import com.lucaquaglio.glowpad.core.data.store.DataStorePairingStore
import com.lucaquaglio.glowpad.core.data.store.EncryptedPairingsSerializer
import com.lucaquaglio.glowpad.core.data.store.KeystoreSecretCipher
import com.lucaquaglio.glowpad.core.data.store.PairedTvs
import com.lucaquaglio.glowpad.core.data.store.PairingStore
import com.lucaquaglio.glowpad.core.data.store.SecretCipher
import com.lucaquaglio.glowpad.core.data.store.StoredPairings
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hilt bindings for what the phone remembers. */
@Module
@InstallIn(SingletonComponent::class)
internal interface StoreModule {
    @Binds
    fun secretCipher(impl: KeystoreSecretCipher): SecretCipher

    @Binds
    fun pairingStore(impl: DataStorePairingStore): PairingStore

    @Binds
    fun pairedTvs(impl: DataStorePairingStore): PairedTvs
}

/** Hilt bindings for finding TVs. */
@Module
@InstallIn(SingletonComponent::class)
internal interface DiscoveryModule {
    @Binds
    fun tvDiscovery(impl: NetworkTvDiscovery): TvDiscovery

    @Binds
    fun tvAnnouncements(impl: NetworkTvAnnouncements): TvAnnouncements

    @Binds
    fun lanScan(impl: SocketLanScan): LanScan
}

/** Hilt bindings for the data layer. */
@Module
@InstallIn(SingletonComponent::class)
internal interface DataModule {
    @Binds
    fun tvFinder(impl: NetworkTvFinder): TvFinder

    @Binds
    fun pairingClientFactory(impl: DefaultPairingClientFactory): PairingClientFactory

    @Binds
    fun pairingRepository(impl: DefaultPairingRepository): PairingRepository

    @Binds
    fun tvClientFactory(impl: DefaultTvClientFactory): TvClientFactory

    @Binds
    fun keySender(impl: ConnectionKeySender): KeySender

    @Binds
    fun tvWaker(impl: MagicPacketWaker): TvWaker

    @Binds
    fun appLauncher(impl: ConnectionAppLauncher): AppLauncher

    @Binds
    fun tvApps(impl: ConnectionAppLauncher): TvApps

    @Binds
    fun inputSelector(impl: ConnectionInputSelector): InputSelector

    @Binds
    fun apkInstaller(impl: AdbApkInstaller): ApkInstaller

    @Binds
    fun ambilightRepository(impl: ConnectionAmbilightRepository): AmbilightRepository

    companion object {
        @Provides
        @Singleton
        @ConnectionScope
        fun connectionScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Provides
        @Singleton
        fun pairingDataStore(@ApplicationContext context: Context, cipher: SecretCipher): DataStore<StoredPairings> =
            DataStoreFactory.create(
                serializer = EncryptedPairingsSerializer(cipher),
                // A Keystore key lost with a backup restore or OS reset makes the file unreadable: start over.
                corruptionHandler = ReplaceFileCorruptionHandler { StoredPairings() },
                // noBackupFilesDir: the Keystore key isn't backed up, so a backed-up file would be useless anyway.
                produceFile = { File(context.noBackupFilesDir, "pairings.bin") },
            )
    }
}
