package com.lucaquaglio.telecomando.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Response of `GET /6/system`, trimmed to what the app uses. */
@Serializable
data class JointSpaceSystem(
    val name: String? = null,
    val country: String? = null,
    @SerialName("api_version") val apiVersion: ApiVersion? = null,
    @SerialName("serialnumber_encrypted") val serialNumberEncrypted: String? = null,
    @SerialName("model_encrypted") val modelEncrypted: String? = null,
    val featuring: Featuring? = null,
) {
    @Serializable
    data class ApiVersion(
        @SerialName("Major") val major: Int,
        @SerialName("Minor") val minor: Int = 0,
        @SerialName("Patch") val patch: Int = 0,
    )

    @Serializable
    data class Featuring(@SerialName("systemfeatures") val systemFeatures: SystemFeatures? = null)

    @Serializable
    data class SystemFeatures(
        @SerialName("pairing_type") val pairingType: String? = null,
        @SerialName("tvtype") val tvType: String? = null,
        @SerialName("os_type") val osType: String? = null,
    )

    /** Android TVs announce digest pairing; they need PIN pairing and HTTPS on 1926. */
    val needsPairing: Boolean get() = featuring?.systemFeatures?.pairingType == "digest_auth_pairing"
}

/** Body of `POST /6/input/key`. */
@Serializable
data class KeyRequest(val key: String)
