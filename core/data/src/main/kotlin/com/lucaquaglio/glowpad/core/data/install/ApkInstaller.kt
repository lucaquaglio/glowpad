package com.lucaquaglio.glowpad.core.data.install

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.lucaquaglio.glowpad.core.data.connection.BackgroundAccess
import com.lucaquaglio.glowpad.core.data.store.SecretCipher
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.adb.AdbInstaller
import com.lucaquaglio.glowpad.core.network.adb.AdbKey
import com.lucaquaglio.glowpad.core.network.adb.ApkSource
import com.lucaquaglio.glowpad.core.network.adb.InstallError
import com.lucaquaglio.glowpad.core.network.adb.InstallResult
import com.lucaquaglio.glowpad.core.network.adb.InstallStep
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A file picked on the phone. */
data class ApkFile(val uri: Uri, val name: String, val size: Long)

/** Installs an APK from this phone on a TV that has debugging turned on. */
interface ApkInstaller {
    /** Null if the file can't be read or isn't an APK. */
    suspend fun inspect(uri: Uri): ApkFile?

    suspend fun install(apk: ApkFile, tv: PairedTv, onStep: (InstallStep) -> Unit): InstallResult
}

@Singleton
internal class AdbApkInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val background: BackgroundAccess,
    cipher: SecretCipher,
) : ApkInstaller {
    private val keys = AdbKeyStore(File(context.noBackupFilesDir, "adb-key.bin"), cipher)
    private val adb = AdbInstaller()

    override suspend fun inspect(uri: Uri): ApkFile? = withContext(Dispatchers.IO) {
        try {
            val size = size(uri)
            if (size > 0 && open(uri).use { it.startsLikeApk() }) ApkFile(uri, name(uri), size) else null
        } catch (e: IOException) {
            Log.w(TAG, "Can't read the picked file", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't read the picked file", e)
            null
        }
    }

    override suspend fun install(apk: ApkFile, tv: PairedTv, onStep: (InstallStep) -> Unit): InstallResult {
        val key = key() ?: return InstallResult.Failed(InstallError.Storage)
        // Sending can take minutes, and the user may look at something else meanwhile.
        val result = background.request {
            adb.install(tv.host, key, ApkSource(apk.size) { open(apk.uri) }, onStep)
        }
        Log.i(TAG, "Installation: $result")
        return result
    }

    private suspend fun key(): AdbKey? = try {
        keys.key()
    } catch (e: IOException) {
        Log.w(TAG, "Can't save the debugging key", e)
        null
    } catch (e: GeneralSecurityException) {
        Log.w(TAG, "Can't save the debugging key", e)
        null
    }

    private fun open(uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri) ?: throw IOException("Nothing at the picked address")

    /** The TV has to know the size before the first byte. Cloud storage may not tell it: then it's counted. */
    private fun size(uri: Uri): Long {
        val declared = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1
        return if (declared > 0) declared else open(uri).use(::count)
    }

    private fun count(input: InputStream): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        return generateSequence { input.read(buffer).takeIf { it >= 0 } }.sumOf { it.toLong() }
    }

    private fun name(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()

    private companion object {
        const val TAG = "ApkInstaller"
    }
}

private const val ZIP_START = "PK\u0003\u0004"

/** An APK is a ZIP file. The TV checks the rest. */
internal fun InputStream.startsLikeApk(): Boolean = ZIP_START.all { read() == it.code }
