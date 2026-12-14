package com.gym.app.core.api

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

/** Adds the token to every call and tells the app when the server says the sign-in is no longer valid. */
class AuthInterceptor(
    private val tokenProvider: () -> String?,
    private val onUnauthorized: () -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenProvider()
        val request =
            if (token == null) {
                chain.request()
            } else {
                chain.request().newBuilder().header(
                    "Authorization",
                    "Bearer $token",
                ).build()
            }
        val response = chain.proceed(request)
        if (response.code == HTTP_UNAUTHORIZED) onUnauthorized()
        return response
    }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
    }
}

/** On a 429, waits for Retry-After and tries again, a couple of times, before giving up. */
class RateLimitInterceptor(private val sleeper: (Long) -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        var retries = 0
        while (response.code == HTTP_TOO_MANY && retries < MAX_RETRIES) {
            val seconds = response.header("Retry-After")?.toLongOrNull()?.takeIf { it > 0 } ?: DEFAULT_SECONDS
            response.close()
            sleeper(TimeUnit.SECONDS.toMillis(seconds))
            retries++
            response = chain.proceed(chain.request())
        }
        return response
    }

    private companion object {
        const val HTTP_TOO_MANY = 429
        const val MAX_RETRIES = 2
        const val DEFAULT_SECONDS = 1L
    }
}

object ApiClientFactory {
    private val json = Json { ignoreUnknownKeys = true }

    fun httpClient(
        tokenProvider: () -> String?,
        onUnauthorized: () -> Unit,
        sleeper: (Long) -> Unit = { Thread.sleep(it) },
    ): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(RateLimitInterceptor(sleeper))
            .addInterceptor(AuthInterceptor(tokenProvider, onUnauthorized))
            .build()

    fun retrofit(
        baseUrl: String,
        client: OkHttpClient,
    ): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
}
