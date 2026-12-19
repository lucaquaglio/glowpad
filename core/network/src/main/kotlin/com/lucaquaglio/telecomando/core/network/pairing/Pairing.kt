package com.lucaquaglio.telecomando.core.network.pairing

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How this phone introduces itself to the TV. [id] becomes the digest user name after pairing. */
@Serializable
data class PairingDevice(
    @SerialName("id") val id: String,
    @SerialName("device_name") val deviceName: String,
    @SerialName("device_os") val deviceOs: String = "Android",
    @SerialName("app_id") val appId: String = "com.lucaquaglio.telecomando",
    @SerialName("app_name") val appName: String = "Telecomando",
    @SerialName("type") val type: String = "native",
)

/** What the TV hands back when it shows a PIN: the future digest password and the moment the PIN was made. */
data class PairingChallenge(val authKey: String, val timestamp: Long, val timeoutSeconds: Int) {
    override fun toString() = "PairingChallenge(authKey=***, timestamp=$timestamp, timeoutSeconds=$timeoutSeconds)"
}

@Serializable
internal data class PairRequest(
    @SerialName("scope") val scope: List<String> = listOf("read", "write", "control"),
    @SerialName("device") val device: PairingDevice,
)

@Serializable
internal data class PairResponse(
    @SerialName("error_id") val errorId: String? = null,
    @SerialName("error_text") val errorText: String? = null,
    @SerialName("auth_key") val authKey: String? = null,
    @SerialName("timestamp") val timestamp: Long? = null,
    @SerialName("timeout") val timeout: Int? = null,
)

@Serializable
internal data class PairGrant(@SerialName("auth") val auth: GrantAuth, @SerialName("device") val device: PairingDevice)

@Serializable
internal data class GrantAuth(
    @SerialName("auth_AppId") val appId: String = "1",
    @SerialName("pin") val pin: String,
    @SerialName("auth_timestamp") val timestamp: Long,
    @SerialName("auth_signature") val signature: String,
)

/**
 * The grant signature Philips Android TVs check: HMAC-SHA1 over `timestamp + pin` with a key shared by every
 * JointSPACE client, sent as the Base64 of the lowercase hex digest. The key is public (it ships in every
 * open-source JointSPACE client); what proves the user is in the room is the PIN.
 */
object PairingSignature {
    private val SHARED_KEY = Base64.getDecoder().decode(
        "JCqdN5AcnAHgJYseUn7ER5k3qgtemfUvMRghQpTfTZq7Cvv8EPQPqfz6dDxPQPSu4gKFPWkJGw32zyASgJkHwCjU",
    )

    fun sign(timestamp: Long, pin: String): String {
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(SHARED_KEY, "HmacSHA1")) }
        val hex = mac.doFinal("$timestamp$pin".toByteArray()).joinToString("") { "%02x".format(it) }
        return Base64.getEncoder().encodeToString(hex.toByteArray())
    }
}

/** `POST pair/request`: the TV shows a 4-digit PIN and returns the key that will become our password. */
suspend fun JointSpaceClient.requestPairing(device: PairingDevice): TvResult<PairingChallenge> =
    when (val result = postForResult<PairRequest, PairResponse>("pair/request", PairRequest(device = device))) {
        is TvResult.Failure -> result
        is TvResult.Success -> result.value.toChallenge()
    }

/**
 * `POST pair/grant` with the PIN the user read off the TV. The client must already use the challenge's
 * credentials (device id and auth key), because the TV checks the grant with digest auth.
 */
suspend fun JointSpaceClient.grantPairing(
    device: PairingDevice,
    challenge: PairingChallenge,
    pin: String,
): TvResult<Unit> {
    val grant = PairGrant(
        auth = GrantAuth(
            pin = pin,
            timestamp = challenge.timestamp,
            signature = PairingSignature.sign(challenge.timestamp, pin),
        ),
        device = device,
    )
    return when (val result = postForResult<PairGrant, PairResponse>("pair/grant", grant)) {
        is TvResult.Failure -> result
        is TvResult.Success -> when (result.value.errorId) {
            SUCCESS -> TvResult.Success(Unit)
            INVALID_PIN -> TvResult.Failure(TvError.WrongPin)
            else -> TvResult.Failure(TvError.PairingRefused(result.value.errorId.orEmpty()))
        }
    }
}

private fun PairResponse.toChallenge(): TvResult<PairingChallenge> {
    val key = authKey
    val time = timestamp
    return if (errorId == SUCCESS && key != null && time != null) {
        TvResult.Success(PairingChallenge(key, time, timeout ?: DEFAULT_TIMEOUT_SECONDS))
    } else {
        TvResult.Failure(TvError.PairingRefused(errorId.orEmpty()))
    }
}

private const val SUCCESS = "SUCCESS"
private const val INVALID_PIN = "INVALID_PIN"
private const val DEFAULT_TIMEOUT_SECONDS = 60
