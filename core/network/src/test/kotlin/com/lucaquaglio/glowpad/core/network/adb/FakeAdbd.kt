package com.lucaquaglio.glowpad.core.network.adb

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.math.BigInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import javax.crypto.Cipher
import kotlin.concurrent.thread

/** The debugging service of a TV, as strict as Android 8's: a packet with a wrong checksum ends the connection. */
class FakeAdbd : AutoCloseable {
    private val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val trusted = CopyOnWriteArrayList<RSAPublicKey>()

    val port: Int = server.localPort

    @Volatile var token = ByteArray(20) { (it * 11).toByte() }
    val services = CopyOnWriteArrayList<String>()

    @Volatile var approves = true

    @Volatile var features = "cmd,shell_v2"

    @Volatile var answer = "Success\n"

    /** Answers after this many bytes, without waiting for the rest. */
    @Volatile var refusesAfter = Int.MAX_VALUE

    /** Takes this many bytes and then says nothing more. */
    @Volatile var stallsAfter = Int.MAX_VALUE

    @Volatile var received = ByteArray(0)

    @Volatile var hungUp = false

    init {
        thread(isDaemon = true) {
            try {
                while (true) server.accept().use { serveQuietly(it) }
            } catch (_: IOException) {
                // Closed by the test.
            }
        }
    }

    private fun serveQuietly(socket: Socket) {
        try {
            serve(AdbWire(StrictInput(socket.getInputStream()), socket.getOutputStream()))
        } catch (_: IOException) {
            hungUp = true
        }
    }

    private fun serve(wire: AdbWire) {
        check(wire.receive().command == AdbWire.CONNECT)
        wire.send(AdbMessage(AdbWire.AUTH, 1, 0, token))
        val signature = wire.receive().payload
        if (trusted.none { verifies(it, signature) }) {
            wire.send(AdbMessage(AdbWire.AUTH, 1, 0, token))
            val key = parse(wire.receive().payload)
            if (!approves) {
                wire.receive()
                return
            }
            trusted += key
        }
        val banner = "device::ro.product.model=TV;features=$features"
        wire.send(AdbMessage(AdbWire.CONNECT, 0x01000000, 64 * 1024, banner.toByteArray()))
        install(wire)
        // Until the phone hangs up.
        while (true) wire.receive()
    }

    private fun install(wire: AdbWire) {
        val service = wire.receive().payload.decodeToString().trimEnd('\u0000')
        services += service
        val size = service.substringAfterLast(' ').toInt()
        wire.send(AdbMessage(AdbWire.OKAY, REMOTE_ID, 1))
        val apk = ByteArrayOutputStream()
        while (apk.size() < minOf(size, refusesAfter)) {
            apk.write(wire.receive().payload)
            if (apk.size() < stallsAfter) wire.send(AdbMessage(AdbWire.OKAY, REMOTE_ID, 1))
        }
        received = apk.toByteArray()
        wire.send(AdbMessage(AdbWire.WRITE, REMOTE_ID, 1, answer.toByteArray()))
        wire.send(AdbMessage(AdbWire.CLOSE, REMOTE_ID, 1))
    }

    private fun verifies(key: RSAPublicKey, signature: ByteArray): Boolean =
        Cipher.getInstance("RSA/ECB/PKCS1Padding").run {
            init(Cipher.DECRYPT_MODE, key)
            val digestInfo = "3021300906052b0e03021a05000414".chunked(2).map { it.toInt(16).toByte() }
            doFinal(signature).toList() == digestInfo + token.toList()
        }

    /** Reads Android's key layout, and checks the values in it that adbd relies on. */
    private fun parse(sent: ByteArray): RSAPublicKey {
        check(sent.last() == 0.toByte())
        val layout = ByteBuffer.wrap(Base64.getDecoder().decode(sent.decodeToString().substringBefore(' ')))
            .order(ByteOrder.LITTLE_ENDIAN)
        check(layout.getInt() == 64)
        val inverse = layout.getInt()
        val modulus = layout.number()
        check(inverse * modulus.toInt() == -1)
        check(layout.number() == BigInteger.ONE.shiftLeft(4096).mod(modulus))
        val spec = RSAPublicKeySpec(modulus, BigInteger.valueOf(layout.getInt().toLong()))
        return KeyFactory.getInstance("RSA").generatePublic(spec) as RSAPublicKey
    }

    private fun ByteBuffer.number(): BigInteger {
        val bytes = ByteArray(256)
        get(bytes)
        return BigInteger(1, bytes.reversedArray())
    }

    override fun close() = server.close()

    private companion object {
        const val REMOTE_ID = 7
    }
}
