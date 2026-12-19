package com.lucaquaglio.telecomando.core.data

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.lucaquaglio.telecomando.core.data.store.DataStorePairingStore
import com.lucaquaglio.telecomando.core.data.store.EncryptedPairingsSerializer
import com.lucaquaglio.telecomando.core.data.store.StoredPairings
import com.lucaquaglio.telecomando.core.model.PairedTv
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PairingStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private val tv =
        PairedTv("192.168.1.20", "Philips 65OLED803", "abcdef0123456789", "s3cr3t-auth-key", "ab".repeat(32))

    /** A fresh store over the same file, as after an app restart: the previous one is shut down first. */
    private suspend fun store(file: File, cipher: TestCipher = TestCipher()): DataStorePairingStore {
        scopes.forEach { it.coroutineContext[Job]!!.cancelAndJoin() }
        scopes.clear()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also(scopes::add)
        val dataStore = DataStoreFactory.create(
            serializer = EncryptedPairingsSerializer(cipher),
            corruptionHandler = ReplaceFileCorruptionHandler { StoredPairings() },
            scope = scope,
            produceFile = { file },
        )
        return DataStorePairingStore(dataStore)
    }

    @After
    fun closeStores() = scopes.forEach { it.cancel() }

    @Test
    fun `pairing survives a restart`() = runTest {
        val file = File(folder.root, "a.bin")
        store(file).save(tv)
        assertEquals(tv, store(file).currentTv.first())
    }

    @Test
    fun `credentials are not stored in clear`() = runTest {
        val file = File(folder.root, "b.bin")
        store(file).save(tv)
        val raw = file.readBytes().decodeToString()
        assertFalse(raw.contains("s3cr3t-auth-key"))
        assertFalse(raw.contains("192.168.1.20"))
    }

    @Test
    fun `the device id is created once`() = runTest {
        val file = File(folder.root, "c.bin")
        val first = store(file).deviceId()
        assertEquals(16, first.length)
        assertEquals(first, store(file).deviceId())
    }

    @Test
    fun `a file the key can't open starts over`() = runTest {
        val file = File(folder.root, "d.bin")
        store(file).save(tv)
        assertNull(store(file, TestCipher(ByteArray(32) { 7 })).currentTv.first())
    }
}
