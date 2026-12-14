package com.gym.app.core.sync

import com.gym.app.core.api.ApiError
import com.gym.app.core.api.ApiErrorMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** Sends one queued request. Anything but a 2xx is thrown as a typed [ApiError] so the queue can decide. */
class OutboxSender(private val http: OkHttpClient, private val apiBase: String) {
    suspend fun send(item: QueuedRequest) =
        withContext(Dispatchers.IO) {
            val body = item.body?.toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url(apiBase.trimEnd('/') + item.path).method(item.method, body).build()
            try {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw ApiErrorMapper.map(response.code, response.body?.string(), response.header("Retry-After"))
                    }
                }
            } catch (
                @Suppress("SwallowedException") e: IOException,
            ) {
                throw ApiError.Network
            }
        }
}
