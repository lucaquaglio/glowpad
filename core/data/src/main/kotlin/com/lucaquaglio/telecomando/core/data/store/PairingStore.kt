package com.lucaquaglio.telecomando.core.data.store

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import com.lucaquaglio.telecomando.core.model.PairedTv
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Where pairing results live between app launches. */
interface PairingStore {
    /** The TV the remote talks to, or null before the first pairing. */
    val currentTv: Flow<PairedTv?>

    /** This phone's id towards every TV, created once and kept. */
    suspend fun deviceId(): String

    /** Saves [tv] (replacing an earlier pairing with the same host) and makes it the current TV. */
    suspend fun save(tv: PairedTv)
}

/** Everything the store keeps, serialized to JSON and then encrypted as one blob. */
@Serializable
internal data class StoredPairings(
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("tvs") val tvs: List<StoredTv> = emptyList(),
    @SerialName("current") val currentHost: String? = null,
)

@Serializable
internal data class StoredTv(
    @SerialName("host") val host: String,
    @SerialName("name") val name: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("auth_key") val authKey: String,
    @SerialName("cert_sha256") val certificateSha256: String,
    @SerialName("paired_at") val pairedAtMillis: Long = 0,
)

/** Turns the stored state into an encrypted file and back. A file that can't be decrypted counts as corrupt. */
internal class EncryptedPairingsSerializer(private val cipher: SecretCipher) : Serializer<StoredPairings> {
    override val defaultValue = StoredPairings()

    override suspend fun readFrom(input: InputStream): StoredPairings {
        val sealed = input.readBytes()
        if (sealed.isEmpty()) return defaultValue
        return try {
            JSON.decodeFromString(StoredPairings.serializer(), cipher.decrypt(sealed).decodeToString())
        } catch (e: GeneralSecurityException) {
            throw CorruptionException("Pairing data can't be decrypted", e)
        } catch (e: SerializationException) {
            throw CorruptionException("Pairing data is unreadable", e)
        }
    }

    override suspend fun writeTo(t: StoredPairings, output: OutputStream) {
        output.write(cipher.encrypt(JSON.encodeToString(StoredPairings.serializer(), t).encodeToByteArray()))
    }

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

@Singleton
internal class DataStorePairingStore @Inject constructor(private val dataStore: DataStore<StoredPairings>) :
    PairingStore,
    PairedTvs {
    override val currentTv: Flow<PairedTv?> = dataStore.data.map { stored ->
        stored.tvs.firstOrNull { it.host == stored.currentHost }?.toModel()
    }

    // DataStore skips the write when the value is unchanged, so this only writes the first time.
    override suspend fun deviceId(): String =
        dataStore.updateData { if (it.deviceId != null) it else it.copy(deviceId = newDeviceId()) }.deviceId!!

    override suspend fun save(tv: PairedTv) {
        dataStore.updateData { stored ->
            stored.copy(tvs = stored.tvs.filterNot { it.host == tv.host } + tv.toStored(), currentHost = tv.host)
        }
    }

    override val all: Flow<List<PairedTv>> = dataStore.data.map { stored -> stored.tvs.map { it.toModel() } }

    override suspend fun select(host: String) = update { it.select(host) }

    override suspend fun rename(host: String, name: String) = update { it.rename(host, name) }

    override suspend fun forget(host: String) = update { it.forget(host) }

    override suspend fun move(tv: PairedTv, host: String) = update { it.move(tv, host) }

    private suspend fun update(change: (StoredPairings) -> StoredPairings) {
        dataStore.updateData { change(it) }
    }

    private fun newDeviceId() = UUID.randomUUID().toString().replace("-", "").take(DEVICE_ID_LENGTH)

    private companion object {
        const val DEVICE_ID_LENGTH = 16
    }
}

private fun StoredTv.toModel() = PairedTv(host, name, deviceId, authKey, certificateSha256, pairedAtMillis)

private fun PairedTv.toStored() = StoredTv(host, name, deviceId, authKey, certificateSha256, pairedAtMillis)
