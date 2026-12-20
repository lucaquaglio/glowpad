package com.lucaquaglio.glowpad.core.network.adb

import java.io.ByteArrayOutputStream
import java.io.IOException

/** The connection's only stream. Each side confirms each piece of data before it gets the next one. */
internal class AdbStream private constructor(private val wire: AdbWire, private val remoteId: Int) {
    private val output = ByteArrayOutputStream()

    /** True once the TV has ended the stream. */
    var closed = false
        private set

    fun write(data: ByteArray) {
        wire.send(AdbMessage(AdbWire.WRITE, LOCAL_ID, remoteId, data))
        do {
            val answer = receive()
        } while (!closed && answer != AdbWire.OKAY)
    }

    fun readToEnd(): String {
        while (!closed) receive()
        return output.toByteArray().decodeToString()
    }

    private fun receive(): Int {
        val message = wire.receive()
        when (message.command) {
            AdbWire.WRITE -> {
                if (output.size() + message.payload.size > MAX_OUTPUT) throw IOException("Too much output")
                output.write(message.payload, 0, message.payload.size)
                wire.send(AdbMessage(AdbWire.OKAY, LOCAL_ID, remoteId))
            }
            AdbWire.CLOSE -> closed = true
        }
        return message.command
    }

    companion object {
        private const val LOCAL_ID = 1

        /** The package manager prints a line or two; whatever answers instead can't fill the memory. */
        private const val MAX_OUTPUT = 64 * 1024

        /** Null if the TV doesn't offer [service]. */
        fun open(wire: AdbWire, service: String): AdbStream? {
            wire.send(AdbMessage(AdbWire.OPEN, LOCAL_ID, 0, "$service\u0000".toByteArray()))
            val answer = wire.receive()
            return if (answer.command == AdbWire.OKAY) AdbStream(wire, remoteId = answer.arg0) else null
        }
    }
}
