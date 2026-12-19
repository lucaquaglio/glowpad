package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.NetworkTvFinder
import com.lucaquaglio.telecomando.core.data.connection.TvClientFactory
import com.lucaquaglio.telecomando.core.data.discovery.TvDiscovery
import com.lucaquaglio.telecomando.core.data.store.PairedTvs
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvCredentials
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.tls.CertificateMismatchException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TvFinderTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val asked = mutableListOf<String>()
    private val moves = mutableListOf<String>()

    private fun TestScope.finder(hosts: List<String>, sameTv: String?, open: String? = null) = NetworkTvFinder(
        discovery = object : TvDiscovery {
            /** Like the real search: a growing list, and no end. */
            override fun discover(): Flow<List<DiscoveredTv>> = flow {
                for (count in 0..hosts.size) {
                    emit(hosts.take(count).map { DiscoveredTv(it, "Philips 65OLED803", DiscoverySource.Mdns) })
                }
                awaitCancellation()
            }

            override suspend fun probe(host: String): DiscoveredTv? = null
        },
        clients = TvClientFactory { candidate ->
            JointSpaceClient(
                endpoint = TvEndpoint(candidate.host),
                engine = MockEngine.create {
                    dispatcher = StandardTestDispatcher(testScheduler)
                    addHandler {
                        asked += candidate.host
                        if (candidate.host != sameTv && candidate.host != open) {
                            throw CertificateMismatchException("ab".repeat(32), "cd".repeat(32))
                        }
                        if (candidate.host == sameTv && HttpHeaders.Authorization !in it.headers) {
                            val challenge = headersOf(HttpHeaders.WWWAuthenticate, """Digest realm="X", nonce="n"""")
                            return@addHandler respond("", HttpStatusCode.Unauthorized, challenge)
                        }
                        val json = headersOf(HttpHeaders.ContentType, "application/json")
                        respond("""{"powerstate":"On"}""", HttpStatusCode.OK, json)
                    }
                },
                credentials = { TvCredentials(candidate.deviceId, candidate.authKey) },
            )
        },
        tvs = object : PairedTvs {
            override val all = flowOf(listOf(tv))

            override suspend fun select(id: String) = Unit

            override suspend fun rename(id: String, name: String) = Unit

            override suspend fun forget(id: String) = Unit

            override suspend fun move(id: String, host: String) {
                moves += "$id $host"
            }
        },
    )

    @Test
    fun `the TV is found at its new address by its certificate`() = runTest {
        finder(listOf("192.168.1.31", "192.168.1.50", "192.168.1.60"), sameTv = "192.168.1.50").find(tv)
        assertEquals(listOf("${tv.id} 192.168.1.50"), moves)
        assertEquals(listOf("192.168.1.31", "192.168.1.50"), asked.distinct())
    }

    @Test
    fun `a device that answers without checking the credentials isn't taken for it`() = runTest {
        finder(listOf("192.168.1.31", "192.168.1.50"), sameTv = "192.168.1.50", open = "192.168.1.31").find(tv)
        assertEquals(listOf("${tv.id} 192.168.1.50"), moves)
    }

    @Test
    fun `other TVs are asked once and never taken for it`() = runTest {
        finder(listOf(tv.host, "192.168.1.31", "192.168.1.60"), sameTv = null).find(tv)
        assertEquals(emptyList<String>(), moves)
        assertEquals(listOf("192.168.1.31", "192.168.1.60"), asked)
    }
}
