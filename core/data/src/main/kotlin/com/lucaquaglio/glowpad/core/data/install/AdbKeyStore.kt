package com.lucaquaglio.glowpad.core.data.install

import com.lucaquaglio.glowpad.core.data.store.SecretCipher
import com.lucaquaglio.glowpad.core.network.adb.AdbKey
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Keeps the key that TVs are asked to trust, encrypted in [file]. It is made the first time it's needed. */
internal class AdbKeyStore(private val file: File, private val cipher: SecretCipher) {
    private val mutex = Mutex()

    /** Throws [IOException] or [GeneralSecurityException] if a new key can't be saved. */
    suspend fun key(): AdbKey = mutex.withLock { withContext(Dispatchers.IO) { read() ?: create() } }

    /** Null if there is no key, or if it can't be opened any more: with a new one the TV just asks again. */
    private fun read(): AdbKey? = try {
        if (file.exists()) AdbKey.decode(cipher.decrypt(file.readBytes())) else null
    } catch (_: GeneralSecurityException) {
        null
    }

    private fun create(): AdbKey {
        val key = AdbKey.generate()
        file.delete()
        val draft = File(file.path + ".new")
        draft.writeBytes(cipher.encrypt(key.encoded()))
        if (!draft.renameTo(file)) throw IOException("Can't save the key")
        return key
    }
}
