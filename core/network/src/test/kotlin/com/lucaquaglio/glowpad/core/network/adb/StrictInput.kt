package com.lucaquaglio.glowpad.core.network.adb

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Passes packets on only if their checksum is right. */
internal class StrictInput(input: InputStream) : InputStream() {
    private val input = DataInputStream(input)
    private var packet = ByteArrayInputStream(ByteArray(0))

    override fun read(): Int {
        if (packet.available() == 0) packet = ByteArrayInputStream(next())
        return packet.read()
    }

    private fun next(): ByteArray {
        val header = ByteArray(24).also(input::readFully)
        val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val payload = ByteArray(fields.getInt(12)).also(input::readFully)
        if (fields.getInt(16) != payload.sumOf { it.toInt() and 0xff }) throw IOException("Bad checksum")
        return header + payload
    }
}
