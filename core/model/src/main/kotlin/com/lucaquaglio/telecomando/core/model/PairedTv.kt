package com.lucaquaglio.telecomando.core.model

import java.security.MessageDigest

/**
 * A TV this phone has paired with: where it is, the digest credentials it issued, and the fingerprint of its
 * certificate, which every later connection must match.
 */
data class PairedTv(
    val host: String,
    val name: String,
    val deviceId: String,
    val authKey: String,
    val certificateSha256: String,
    /** When the pairing finished, in epoch milliseconds. */
    val pairedAtMillis: Long = 0,
) {
    /**
     * Tells pairings apart whatever their address or name, and safe to keep outside the encrypted store: the key
     * can't be recovered from it.
     */
    val id: String
        get() = MessageDigest.getInstance("SHA-256").digest("$deviceId:$authKey".toByteArray())
            .joinToString("") { "%02x".format(it) }

    override fun toString() =
        "PairedTv(host=$host, name=$name, deviceId=$deviceId, authKey=***, cert=$certificateSha256)"
}
