package com.bank.mobile.data

import com.bank.mobile.core.error.UiError
import com.bank.mobile.core.network.ApiClient
import com.bank.mobile.core.network.toUiError
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repo: ClientRepository

    @Before fun setUp() { server = MockWebServer().also { it.start() }; repo = ClientRepository(ApiClient.create(server.url("/").toString())) }
    @After fun tearDown() = server.shutdown()

    @Test fun listParsesClients() = runBlocking {
        server.enqueue(MockResponse().setBody("""[{"id":1,"persona":{"nombre":"Jose Lema","genero":"Masculino","edad":32,"identificacion":"1234567890","direccion":"Otavalo","telefono":"098254785"},"estado":"true"}]"""))
        val r = repo.list().getOrThrow()
        assertEquals("Jose Lema", r.single().persona.nombre)
        assertEquals("/api/clientes", server.takeRequest().path)
    }

    @Test fun gatewayFallback503IsServiceUnavailable() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(UiError.ServiceUnavailable, repo.list().exceptionOrNull()!!.toUiError())
    }

    @Test fun clientError400IsRejected() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400))
        assertTrue(repo.list().exceptionOrNull()!!.toUiError() is UiError.Rejected)
    }

    @Test fun unreachableHostIsOffline() = runBlocking {
        server.shutdown()
        assertEquals(UiError.Offline, repo.list().exceptionOrNull()!!.toUiError())
    }
}
