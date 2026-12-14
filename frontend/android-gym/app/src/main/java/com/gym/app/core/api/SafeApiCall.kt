package com.gym.app.core.api

import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

/** Runs a call and returns a typed [ApiError] instead of throwing, so screens can show a plain message. */
suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        Result.failure<T>(ApiErrorMapper.map(e.code(), body, e.response()?.headers()?.get("Retry-After")))
    } catch (
        @Suppress("SwallowedException") e: IOException,
    ) {
        Result.failure<T>(ApiError.Network)
    }
