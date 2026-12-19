package com.lucaquaglio.telecomando.core.model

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
    override fun toString() =
        "PairedTv(host=$host, name=$name, deviceId=$deviceId, authKey=***, cert=$certificateSha256)"
}
