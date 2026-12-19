package com.lucaquaglio.telecomando.core.network

/** Everything that can go wrong talking to the TV, as the UI needs to tell them apart. */
sealed interface TvError {
    /** The TV rejected our credentials: pairing was revoked or never completed. */
    data object Unauthorized : TvError

    /** Nothing answers at the TV's address: it is in deep standby, off the network, or the address changed. */
    data object Offline : TvError

    /** The TV accepted the connection but did not answer in time. */
    data object Timeout : TvError

    /** The TV presented a different certificate from the one seen at pairing. */
    data object CertificateMismatch : TvError

    /** The PIN typed at pairing doesn't match the one on the TV. */
    data object WrongPin : TvError

    /** The TV refused to pair, with its own error code (for example the PIN timed out). */
    data class PairingRefused(val code: String) : TvError

    /** This phone couldn't read or write the pairing (disk full, Keystore unavailable). */
    data object Storage : TvError

    /** The TV answered with an unexpected HTTP status. */
    data class Http(val status: Int) : TvError

    /** The TV answered, but not in the shape we expected. */
    data class Protocol(val detail: String) : TvError
}

/** The result of a call to the TV. */
sealed interface TvResult<out T> {
    data class Success<T>(val value: T) : TvResult<T>

    data class Failure(val error: TvError) : TvResult<Nothing>
}

inline fun <T, R> TvResult<T>.map(transform: (T) -> R): TvResult<R> = when (this) {
    is TvResult.Success -> TvResult.Success(transform(value))
    is TvResult.Failure -> this
}

fun <T> TvResult<T>.getOrNull(): T? = (this as? TvResult.Success)?.value

/** Thrown internally and mapped to [TvError]; never escapes [JointSpaceClient]. */
class TvException(val error: TvError, cause: Throwable? = null) : Exception(error.toString(), cause)
