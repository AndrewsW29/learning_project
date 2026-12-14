package com.gym.app.core.auth

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64

private val NOW = Instant.parse("2026-12-13T10:00:00Z")
private val CLOCK = Clock.fixed(NOW, ZoneOffset.UTC)

private fun token(vararg claims: Pair<String, String>): String {
    fun enc(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
    val body = claims.joinToString(",", "{", "}") { "\"${it.first}\":${it.second}" }
    return "${enc("""{"alg":"RS256"}""")}.${enc(body)}.signature"
}

private fun validToken(roles: String = """["client"]""") =
    token("exp" to "${NOW.epochSecond + 3600}", "realm_access" to """{"roles":$roles}""", "gym_ids" to """["gym-a"]""")

class AccessTokenTest {
    @Test
    fun readsRolesGymIdsAndExpiry() {
        val parsed = AccessToken.parse(validToken())

        assertNotNull(parsed)
        assertEquals(listOf("client"), parsed!!.roles)
        assertEquals(listOf("gym-a"), parsed.gymIds)
        assertFalse(parsed.isExpired(NOW))
    }

    @Test
    fun anExpiredTokenIsExpired() {
        val parsed = AccessToken.parse(token("exp" to "${NOW.epochSecond - 10}"))

        assertTrue(parsed!!.isExpired(NOW))
    }

    @Test
    fun aGarbledTokenIsRejected() {
        assertNull(AccessToken.parse("not.a.jwt"))
        assertNull(AccessToken.parse("onlyonepart"))
    }
}

class PkceTest {
    @Test
    fun matchesTheRfc7636Example() {
        // RFC 7636, Appendix B.
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            Pkce.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        )
    }

    @Test
    fun verifiersAreLongRandomAndUrlSafe() {
        val first = Pkce.newVerifier()

        assertTrue(first.length >= 43)
        assertNotEquals(first, Pkce.newVerifier())
        assertFalse(first.contains('+') || first.contains('/') || first.contains('='))
    }
}

class AuthSessionTest {
    @Test
    fun isSignedOutWithoutAToken() {
        val session = AuthSession(InMemoryTokenStore(), CLOCK)

        assertFalse(session.isSignedIn())
        assertNull(session.accessToken())
    }

    @Test
    fun isSignedInWithAValidTokenAndExposesRoles() {
        val store = InMemoryTokenStore().apply { save(validToken()) }
        val session = AuthSession(store, CLOCK)

        assertTrue(session.isSignedIn())
        assertEquals(listOf("client"), session.roles())
        assertNotNull(session.accessToken())
    }

    @Test
    fun anExpiredTokenMeansSignedOut() {
        val store = InMemoryTokenStore().apply { save(token("exp" to "${NOW.epochSecond - 5}")) }

        assertFalse(AuthSession(store, CLOCK).isSignedIn())
    }

    @Test
    fun theActiveGymIsTheFirstOfThePerson() {
        val store = InMemoryTokenStore().apply { save(validToken()) }

        assertEquals("gym-a", AuthSession(store, CLOCK).activeGymId())
        assertNull(AuthSession(InMemoryTokenStore(), CLOCK).activeGymId())
    }

    @Test
    fun signOutClearsTheTokenAndTellsObservers() {
        val store = InMemoryTokenStore().apply { save(validToken()) }
        val session = AuthSession(store, CLOCK)
        assertTrue(session.signedIn.value)

        session.signOut()

        assertFalse(session.isSignedIn())
        assertFalse(session.signedIn.value)
        assertNull(store.load())
    }
}

class OidcClientTest {
    private val config = OidcConfig("http://localhost:8180/realms/gym", "gym-app", "com.gym.app://auth/callback")

    private fun query(url: String) =
        url.substringAfter('?').split('&').associate { it.substringBefore('=') to it.substringAfter('=') }

    @Test
    fun authorizationUrlCarriesPkceAndState() {
        val url = OidcClient(config, OkHttpClient()) { _, _ -> "" }.authorizationUrl("CHALLENGE", "STATE")

        assertTrue(url.startsWith("http://localhost:8180/realms/gym/protocol/openid-connect/auth?"))
        val params = query(url)
        assertEquals("code", params["response_type"])
        assertEquals("S256", params["code_challenge_method"])
        assertEquals("CHALLENGE", params["code_challenge"])
        assertEquals("STATE", params["state"])
        assertEquals("gym-app", params["client_id"])
    }

    @Test
    fun signInExchangesTheCodeForATokenAndStoresIt() =
        runBlocking {
            MockWebServer().use { server ->
                server.start()
                val access = validToken()
                server.enqueue(MockResponse().setBody("""{"access_token":"$access","refresh_token":"r"}"""))
                val issuer = server.url("/realms/gym").toString().trimEnd('/')
                val client =
                    OidcClient(config.copy(issuer = issuer), OkHttpClient()) { url, _ ->
                        "com.gym.app://auth/callback?code=CODE123&state=${query(url)["state"]}"
                    }
                val store = InMemoryTokenStore()

                client.signIn(store)

                assertEquals(access, store.load())
                val sent = server.takeRequest()
                assertEquals("/realms/gym/protocol/openid-connect/token", sent.path)
                val body = sent.body.readUtf8()
                assertTrue(body.contains("grant_type=authorization_code"))
                assertTrue(body.contains("code=CODE123"))
                assertTrue(body.contains("code_verifier="))
            }
        }

    @Test
    fun refusesAReplyWithTheWrongState() =
        runBlocking {
            val client = OidcClient(config, OkHttpClient()) { _, _ -> "com.gym.app://auth/callback?code=C&state=WRONG" }

            try {
                client.signIn(InMemoryTokenStore())
                fail("expected a failure")
            } catch (e: OidcException) {
                assertEquals(OidcException.Reason.STATE_MISMATCH, e.reason)
            }
        }
}
