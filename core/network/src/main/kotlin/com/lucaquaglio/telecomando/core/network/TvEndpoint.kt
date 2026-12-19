package com.lucaquaglio.telecomando.core.network

/** Where a Philips Android TV answers JointSPACE requests. */
data class TvEndpoint(val host: String, val port: Int = HTTPS_PORT, val apiVersion: Int = API_VERSION) {
    val baseUrl: String get() = "https://$host:$port/$apiVersion/"

    companion object {
        /** JointSPACE API version of Philips Android TVs from 2016 to 2018, such as the 65OLED803. */
        const val API_VERSION = 6

        /** Android TVs serve the API over HTTPS on this port (plain HTTP on 1925 is read-only). */
        const val HTTPS_PORT = 1926
    }
}

/** HTTP digest credentials the TV issues at pairing: the device id as user name and the TV's auth key. */
data class TvCredentials(val username: String, val password: String) {
    override fun toString(): String = "TvCredentials(username=$username, password=***)"
}
