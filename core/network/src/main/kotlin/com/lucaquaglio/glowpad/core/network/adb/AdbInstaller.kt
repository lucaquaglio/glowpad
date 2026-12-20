package com.lucaquaglio.glowpad.core.network.adb

import com.lucaquaglio.glowpad.core.network.abandonable
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Installs apps through the debugging service (adbd) of an Android TV, which its user has to turn on. It speaks only
 * the part of the ADB protocol that this takes: one connection, one stream.
 */
class AdbInstaller(private val adbPort: Int = DEFAULT_PORT, private val approvalTimeout: Duration = APPROVAL_TIMEOUT) {
    suspend fun install(host: String, key: AdbKey, apk: ApkSource, onStep: (InstallStep) -> Unit): InstallResult =
        coroutineScope {
            val socket = Socket()
            // Through a channel, so that no step is reported once this call has ended.
            val steps = Channel<InstallStep>(Channel.UNLIMITED)
            val reporter = launch { for (step in steps) onStep(step) }
            val writes = WriteWatch(WRITE_TIMEOUT)
            val watchdog = launch {
                writes.awaitStuck()
                socket.close()
            }
            try {
                val result = abandonable {
                    try {
                        socket.install(host, key, apk, writes) { steps.trySend(it) }
                    } finally {
                        steps.close()
                    }
                }
                reporter.join()
                result
            } finally {
                // Also ends the reads and writes of a cancelled installation.
                socket.close()
                watchdog.cancel()
            }
        }

    private fun Socket.install(
        host: String,
        key: AdbKey,
        apk: ApkSource,
        writes: WriteWatch,
        onStep: (InstallStep) -> Unit,
    ): InstallResult {
        onStep(InstallStep.Connecting)
        return try {
            open(host)
            val wire = AdbWire(getInputStream(), getOutputStream(), writes)
            val tv = logIn(wire, key, onStep)
            if (CMD_FEATURE !in tv.features) throw InstallException(InstallError.Unsupported)
            resultOf(send(wire, tv, apk, onStep))
        } catch (e: InstallException) {
            InstallResult.Failed(e.error)
        } catch (_: IOException) {
            InstallResult.Failed(InstallError.Interrupted)
        }
    }

    private fun Socket.open(host: String) {
        try {
            connect(InetSocketAddress(host, adbPort), CONNECT_TIMEOUT.millis)
        } catch (e: IOException) {
            throw InstallException(InstallError.Unreachable, e)
        }
        tcpNoDelay = true
        soTimeout = ANSWER_TIMEOUT.millis
    }

    /** Signs the TV's challenge. A TV that doesn't know the key yet gets it, and asks its user. */
    private fun Socket.logIn(wire: AdbWire, key: AdbKey, onStep: (InstallStep) -> Unit): Adbd {
        wire.send(AdbMessage(AdbWire.CONNECT, VERSION, AdbWire.MAX_PAYLOAD, BANNER.toByteArray()))
        var answer = wire.receive()
        if (answer.command == AdbWire.AUTH) {
            if (answer.arg0 != AUTH_TOKEN || answer.payload.size != TOKEN_BYTES) {
                throw InstallException(InstallError.Unsupported)
            }
            wire.send(AdbMessage(AdbWire.AUTH, AUTH_SIGNATURE, 0, key.sign(answer.payload)))
            answer = wire.receive()
        }
        if (answer.command == AdbWire.AUTH) {
            onStep(InstallStep.WaitingForApproval)
            answer = askForApproval(wire, key)
        }
        // Debugging with a pairing code (Android 11 and later) asks for TLS here.
        if (answer.command != AdbWire.CONNECT) throw InstallException(InstallError.Unsupported)
        soTimeout = TRANSFER_TIMEOUT.millis
        return Adbd(
            maxPayload = answer.arg1.coerceIn(1, AdbWire.MAX_PAYLOAD),
            features = answer.payload.decodeToString().trimEnd('\u0000')
                .substringAfter("features=", "").substringBefore(';').split(',').toSet(),
        )
    }

    private fun Socket.askForApproval(wire: AdbWire, key: AdbKey): AdbMessage {
        soTimeout = approvalTimeout.millis
        wire.send(AdbMessage(AdbWire.AUTH, AUTH_PUBLIC_KEY, 0, key.publicKey()))
        val answer = try {
            wire.receive()
        } catch (e: IOException) {
            // Android 8 says nothing about a refusal; others hang up.
            throw InstallException(InstallError.NotApproved, e)
        }
        if (answer.command == AdbWire.AUTH) throw InstallException(InstallError.NotApproved)
        return answer
    }

    /** Returns what the TV's package manager printed. */
    private fun Socket.send(wire: AdbWire, tv: Adbd, apk: ApkSource, onStep: (InstallStep) -> Unit): String {
        val stream = AdbStream.open(wire, "exec:cmd package install -r -S ${apk.size}")
            ?: throw InstallException(InstallError.Unsupported)
        readingApk { apk.open() }.use { input ->
            var sent = 0L
            onStep(InstallStep.Sending(0f))
            // The TV may close early, when it already knows that it doesn't want the app.
            while (sent < apk.size && !stream.closed) {
                val wanted = minOf(tv.maxPayload.toLong(), apk.size - sent).toInt()
                stream.write(readingApk { input.readChunk(wanted) })
                sent += wanted
                onStep(InstallStep.Sending(sent.toFloat() / apk.size))
            }
        }
        onStep(InstallStep.Installing)
        soTimeout = INSTALL_TIMEOUT.millis
        return stream.readToEnd()
    }

    private fun InputStream.readChunk(size: Int): ByteArray {
        val chunk = ByteArray(size)
        var filled = 0
        while (filled < size) {
            val read = read(chunk, filled, size - filled)
            if (read < 0) throw IOException("The APK is shorter than its size")
            filled += read
        }
        return chunk
    }

    /** Keeps a file that can't be read apart from a connection that broke. */
    private inline fun <T> readingApk(block: () -> T): T = try {
        block()
    } catch (e: IOException) {
        throw InstallException(InstallError.Unreadable, e)
    } catch (e: SecurityException) {
        // The app that owns the file took the permission back.
        throw InstallException(InstallError.Unreadable, e)
    }

    /** The package manager prints `Success`, or `Failure [CODE: details]`. */
    private fun resultOf(output: String): InstallResult {
        if (output.lineSequence().any { it.trim() == "Success" }) return InstallResult.Installed
        val code = FAILURE_CODE.find(output)?.groupValues?.get(1) ?: output.trim().take(MAX_CODE_LENGTH)
        return InstallResult.Failed(if (code.isEmpty()) InstallError.Interrupted else InstallError.Refused(code))
    }

    private val Duration.millis: Int get() = inWholeMilliseconds.toInt()

    private class Adbd(val maxPayload: Int, val features: Set<String>)

    private class InstallException(val error: InstallError, cause: Throwable? = null) :
        Exception(error.toString(), cause)

    companion object {
        const val DEFAULT_PORT = 5555
        private val APPROVAL_TIMEOUT = 90.seconds
        private val CONNECT_TIMEOUT = 5.seconds
        private val ANSWER_TIMEOUT = 10.seconds
        private val TRANSFER_TIMEOUT = 60.seconds
        private val WRITE_TIMEOUT = 30.seconds
        private val INSTALL_TIMEOUT = 5.minutes

        /** The version in which packets carry checksums, which every adbd accepts. */
        private const val VERSION = 0x01000000
        private const val BANNER = "host::features=cmd\u0000"
        private const val AUTH_TOKEN = 1
        private const val TOKEN_BYTES = 20
        private const val AUTH_SIGNATURE = 2
        private const val AUTH_PUBLIC_KEY = 3

        /** Android 7 and later: the package manager takes an APK straight from the connection. */
        private const val CMD_FEATURE = "cmd"

        private const val MAX_CODE_LENGTH = 100
        private val FAILURE_CODE = Regex("""\[([A-Z][A-Z0-9_]+)""")
    }
}
