package com.gym.app.core.api

import kotlinx.serialization.json.Json

object ApiErrorMapper {
    private const val DEFAULT_RETRY_SECONDS = 1L
    private val json = Json { ignoreUnknownKeys = true }

    fun map(
        status: Int,
        body: String?,
        retryAfter: String?,
    ): ApiError {
        val problem = body?.let { runCatching { json.decodeFromString<Problem>(it) }.getOrNull() }
        return when (status) {
            HTTP_UNAUTHORIZED -> ApiError.Unauthorized
            HTTP_FORBIDDEN -> ApiError.Forbidden
            HTTP_NOT_FOUND -> ApiError.NotFound
            HTTP_CONFLICT -> ApiError.Conflict(problem?.detail)
            HTTP_TOO_MANY -> ApiError.RateLimited(retryAfter?.toLongOrNull() ?: DEFAULT_RETRY_SECONDS)
            HTTP_BAD_GATEWAY, HTTP_UNAVAILABLE, HTTP_GATEWAY_TIMEOUT -> ApiError.Unavailable
            HTTP_BAD_REQUEST, HTTP_UNPROCESSABLE ->
                ApiError.Validation(
                    problem?.detail ?: "Check the highlighted fields and try again.",
                    problem?.errors.orEmpty(),
                )
            else -> if (status >= HTTP_SERVER_ERROR) ApiError.Server(problem?.requestId) else ApiError.Unknown
        }
    }

    private const val HTTP_BAD_REQUEST = 400
    private const val HTTP_UNAUTHORIZED = 401
    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_NOT_FOUND = 404
    private const val HTTP_CONFLICT = 409
    private const val HTTP_UNPROCESSABLE = 422
    private const val HTTP_TOO_MANY = 429
    private const val HTTP_SERVER_ERROR = 500
    private const val HTTP_BAD_GATEWAY = 502
    private const val HTTP_UNAVAILABLE = 503
    private const val HTTP_GATEWAY_TIMEOUT = 504
}
