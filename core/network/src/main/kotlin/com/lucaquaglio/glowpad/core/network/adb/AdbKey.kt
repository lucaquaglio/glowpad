package com.lucaquaglio.glowpad.core.network.adb

import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher

/** The RSA key this phone shows to a TV's debugging service. The TV asks its user once whether to trust it. */
class AdbKey private constructor(private val privateKey: RSAPrivateCrtKey) {
    /** The private key, to be stored encrypted. */
    fun encoded(): ByteArray = privateKey.encoded

    /** Answers the TV's challenge. The token stands in for a SHA-1 digest, so it isn't hashed again. */
    internal fun sign(token: ByteArray): ByteArray = Cipher.getInstance("RSA/ECB/PKCS1Padding").run {
        init(Cipher.ENCRYPT_MODE, privateKey)
        doFinal(SHA1_DIGEST_INFO + token)
    }

    /** What adb keeps in `adbkey.pub`: Android's own key layout in Base64, a name, and a closing zero. */
    internal fun publicKey(): ByteArray =
        (Base64.getEncoder().encodeToString(androidLayout()) + " $NAME\u0000").toByteArray()

    /** The `RSAPublicKey` struct of Android's libmincrypt: little-endian, with two values computed in advance. */
    private fun androidLayout(): ByteArray {
        val modulus = privateKey.modulus
        val word = BigInteger.ONE.shiftLeft(Int.SIZE_BITS)
        val montgomery = BigInteger.ONE.shiftLeft(2 * KEY_BITS).mod(modulus)
        return ByteBuffer.allocate(LAYOUT_BYTES).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(KEY_BYTES / Int.SIZE_BYTES)
            .putInt(modulus.modInverse(word).negate().toInt())
            .put(modulus.littleEndian())
            .put(montgomery.littleEndian())
            .putInt(privateKey.publicExponent.toInt())
            .array()
    }

    private fun BigInteger.littleEndian(): ByteArray = toByteArray().reversedArray().copyOf(KEY_BYTES)

    companion object {
        private const val KEY_BITS = 2048
        private const val KEY_BYTES = KEY_BITS / Byte.SIZE_BITS

        /** Three numbers and two values as long as the key. */
        private const val LAYOUT_BYTES = 3 * Int.SIZE_BYTES + 2 * KEY_BYTES
        private const val NAME = "glowpad"

        /** The fixed start of a PKCS #1 signature made with SHA-1. */
        private val SHA1_DIGEST_INFO = BigInteger("3021300906052b0e03021a05000414", 16).toByteArray()

        fun generate(): AdbKey = AdbKey(
            KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_BITS) }.generateKeyPair().private
                as RSAPrivateCrtKey,
        )

        /** Reads what [encoded] returned; throws [GeneralSecurityException] for anything else. */
        fun decode(encoded: ByteArray): AdbKey =
            AdbKey(KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(encoded)) as RSAPrivateCrtKey)
    }
}
