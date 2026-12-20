package com.lucaquaglio.glowpad.core.data

import com.lucaquaglio.glowpad.core.data.install.AdbKeyStore
import com.lucaquaglio.glowpad.core.data.install.startsLikeApk
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AdbKeyStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "key.bin") }

    @Test
    fun `the key survives a restart, encrypted`() = runTest {
        val key = AdbKeyStore(file, TestCipher()).key().encoded()
        assertArrayEquals(key, AdbKeyStore(file, TestCipher()).key().encoded())
        assertArrayEquals(key, TestCipher().decrypt(file.readBytes()))
    }

    @Test
    fun `a key that can't be opened is replaced`() = runTest {
        val old = AdbKeyStore(file, TestCipher()).key().encoded()
        val other = TestCipher(ByteArray(32) { 7 })
        val new = AdbKeyStore(file, other).key().encoded()
        assertFalse(old.contentEquals(new))
        assertArrayEquals(new, AdbKeyStore(file, other).key().encoded())
    }

    @Test
    fun `only a ZIP file can be an APK`() {
        assertTrue("PK\u0003\u0004rest".byteInputStream().startsLikeApk())
        assertFalse("%PDF-1.7".byteInputStream().startsLikeApk())
        assertFalse("PK".byteInputStream().startsLikeApk())
    }
}
