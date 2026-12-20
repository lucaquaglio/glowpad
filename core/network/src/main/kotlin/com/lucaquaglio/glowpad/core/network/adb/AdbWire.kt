package com.lucaquaglio.glowpad.core.network.adb

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.time.Duration

internal class AdbMessage(val command: Int, val arg0: Int, val arg1: Int, val payload: ByteArray = ByteArray(0))

/** Reads and writes ADB packets: a header of six little-endian numbers, then the payload. */
internal class AdbWire(
    input: InputStream,
    private val output: OutputStream,
    private val writes: WriteWatch = WriteWatch(Duration.INFINITE),
) {
    private val input = DataInputStream(input)

    fun send(message: AdbMessage) {
        val packet = ByteBuffer.allocate(HEADER_BYTES + message.payload.size).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(message.command)
            .putInt(message.arg0)
            .putInt(message.arg1)
            .putInt(message.payload.size)
            // Android 8, which the 65OLED803 runs, drops the connection over a wrong checksum. Newer ones ignore it.
            .putInt(checksum(message.payload))
            .putInt(message.command.inv())
            .put(message.payload)
        writes.write {
            output.write(packet.array())
            output.flush()
        }
    }

    fun receive(): AdbMessage {
        val header = ByteArray(HEADER_BYTES).also(input::readFully)
        val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val command = fields.getInt()
        val arg0 = fields.getInt()
        val arg1 = fields.getInt()
        val size = fields.getInt()
        fields.getInt()
        if (fields.getInt() != command.inv() || size !in 0..MAX_PAYLOAD) throw IOException("Not an ADB packet")
        return AdbMessage(command, arg0, arg1, ByteArray(size).also(input::readFully))
    }

    companion object {
        const val CONNECT = 0x4e584e43
        const val AUTH = 0x48545541
        const val OPEN = 0x4e45504f
        const val OKAY = 0x59414b4f
        const val WRITE = 0x45545257
        const val CLOSE = 0x45534c43

        const val MAX_PAYLOAD = 256 * 1024
        private const val HEADER_BYTES = 24

        fun checksum(payload: ByteArray): Int = payload.sumOf { it.toUByte().toInt() }
    }
}
