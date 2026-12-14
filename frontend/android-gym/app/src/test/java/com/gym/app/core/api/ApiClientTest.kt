package com.gym.app.core.api

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiClientTest {
    private lateinit var server: MockWebServer
    private val sleeps = mutableListOf<Long>()
    private var signedOut = false

    @Before
    fun start() {
        server = MockWebServer().also { it.start() }
        sleeps.clear()
        signedOut = false
    }

    @After
    fun stop() = server.shutdown()

    private fun client(token: String? = "abc"): OkHttpClient =
        ApiClientFactory.httpClient(
            tokenProvider = { token },
            onUnauthorized = { signedOut = true },
            sleeper = { sleeps += it },
        )

    private fun get(
        client: OkHttpClient,
        path: String = "/me",
    ) = client.newCall(Request.Builder().url(server.url(path)).build()).execute()

    @Test
    fun sendsTheBearerToken() {
        server.enqueue(MockResponse().setBody("{}"))

        get(client()).close()

        assertEquals("Bearer abc", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun sendsNoTokenWhenSignedOut() {
        server.enqueue(MockResponse().setBody("{}"))

        get(client(token = null)).close()

        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun retriesA429AfterRetryAfterAndThenSucceeds() {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "2"))
        server.enqueue(MockResponse().setBody("{}"))

        val response = get(client())

        assertEquals(200, response.code)
        assertEquals(listOf(2_000L), sleeps)
        assertEquals(2, server.requestCount)
        response.close()
    }

    @Test
    fun givesUpAfterRepeated429s() {
        repeat(3) { server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "1")) }

        val response = get(client())

        assertEquals(429, response.code)
        assertEquals(3, server.requestCount)
        response.close()
    }

    @Test
    fun a401SignsTheUserOut() {
        server.enqueue(MockResponse().setResponseCode(401))

        get(client()).close()

        assertTrue(signedOut)
    }

    @Test
    fun safeCallMapsAServerProblemToATypedError() =
        runBlocking {
            server.enqueue(
                MockResponse().setResponseCode(422).setBody(
                    """{"type":"t","title":"x","status":422,"detail":"A field is not valid.","request_id":"r1",
                   "errors":[{"field":"height_cm","code":"min","message":"too low"}]}""",
                ),
            )
            val api = ApiClientFactory.retrofit(server.url("/").toString(), client()).create(MeApi::class.java)

            val result = safeApiCall { api.me() }

            val error = result.exceptionOrNull() as ApiError.Validation
            assertEquals("A field is not valid.", error.message)
            assertEquals("height_cm", error.fields.first().field)
        }

    @Test
    fun safeCallMapsNoConnectionToNetworkError() =
        runBlocking {
            val api = ApiClientFactory.retrofit(server.url("/").toString(), client()).create(MeApi::class.java)
            server.shutdown()

            val result = safeApiCall { api.me() }

            assertEquals(ApiError.Network, result.exceptionOrNull())
        }
}
