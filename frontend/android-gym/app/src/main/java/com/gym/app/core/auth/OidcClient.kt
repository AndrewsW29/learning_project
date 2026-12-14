package com.gym.app.core.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID

data class OidcConfig(val issuer: String, val clientId: String, val redirectUri: String) {
    companion object {
        /**
         * Local development: the Keycloak realm from backend/docker-compose.yml.
         * 10.0.2.2 is the host machine as seen from the emulator. */
        val development =
            OidcConfig("http://10.0.2.2:8180/realms/gym", "gym-app", "com.gym.app://auth/callback")
    }
}

class OidcException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { STATE_MISMATCH, MISSING_CODE, TOKEN_REQUEST_FAILED }
}

/** Opens the system sign-in page and returns the redirect URL it ends on. */
fun interface WebAuthLauncher {
    suspend fun authenticate(
        url: String,
        callbackScheme: String,
    ): String
}

@Serializable
private data class TokenReply(
    @SerialName("access_token") val accessToken: String,
)

/** Authorization code flow with PKCE against the identity provider. */
class OidcClient(
    private val config: OidcConfig,
    private val http: OkHttpClient,
    private val launcher: WebAuthLauncher,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun authorizationUrl(
        challenge: String,
        state: String,
    ): String =
        "${config.issuer}/protocol/openid-connect/auth".toHttpUrl().newBuilder()
            .addQueryParameter("response_type", "code")
            .addQueryParameter("client_id", config.clientId)
            .addQueryParameter("redirect_uri", config.redirectUri)
            .addQueryParameter("scope", "openid profile email")
            .addQueryParameter("code_challenge", challenge)
            .addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("state", state)
            .build()
            .toString()

    suspend fun signIn(store: TokenStore) {
        val verifier = Pkce.newVerifier()
        val state = UUID.randomUUID().toString()
        val scheme = config.redirectUri.substringBefore("://")

        val callback =
            launcher.authenticate(
                authorizationUrl(Pkce.challenge(verifier), state),
                scheme,
            ).toHttpUrlOrNull()
        if (callback?.queryParameter("state") != state) throw OidcException(OidcException.Reason.STATE_MISMATCH)
        val code = callback.queryParameter("code") ?: throw OidcException(OidcException.Reason.MISSING_CODE)

        store.save(exchange(code, verifier))
    }

    private suspend fun exchange(
        code: String,
        verifier: String,
    ): String =
        withContext(Dispatchers.IO) {
            val form =
                FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("client_id", config.clientId)
                    .add("redirect_uri", config.redirectUri)
                    .add("code_verifier", verifier)
                    .build()
            val request = Request.Builder().url("${config.issuer}/protocol/openid-connect/token").post(form).build()
            http.newCall(request).execute().use { response ->
                val body = response.body?.string()
                if (!response.isSuccessful || body == null) {
                    throw OidcException(
                        OidcException.Reason.TOKEN_REQUEST_FAILED,
                    )
                }
                json.decodeFromString<TokenReply>(body).accessToken
            }
        }

    private fun String.toHttpUrlOrNull() =
        // The redirect uses a custom scheme, which OkHttp does not parse; read it as https for the query only.
        runCatching { replaceFirst(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://"), "https://").toHttpUrl() }.getOrNull()
}
