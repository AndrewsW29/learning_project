package com.gym.app.core.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FieldError(val field: String, val code: String? = null, val message: String)

/** RFC 9457 body returned by the API (docs/swagger/openapi.yaml, schema Problem). */
@Serializable
data class Problem(
    val type: String = "",
    val title: String = "",
    val status: Int = 0,
    val detail: String? = null,
    @SerialName("request_id") val requestId: String? = null,
    val errors: List<FieldError>? = null,
)

/** Everything that can go wrong with a call, in plain words for the person using the app. */
sealed class ApiError(override val message: String) : Exception(message) {
    data object Network : ApiError("No connection. Check your network and try again.")

    data object Unavailable : ApiError("The service is not available right now. Try again in a moment.")

    data object Unauthorized : ApiError("Sign in again to continue.")

    data object Forbidden : ApiError("You are not allowed to do this.")

    data object NotFound : ApiError("We could not find that.")

    data object Unknown : ApiError("Unexpected error. Try again.")

    data class Conflict(val detail: String?) :
        ApiError(detail ?: "This already exists or has changed. Refresh and try again.")

    data class Validation(val detail: String, val fields: List<FieldError>) : ApiError(detail)

    data class RateLimited(val retryAfterSeconds: Long) : ApiError("Too many requests, try again in a moment")

    /** Quote [requestId] when contacting support. */
    data class Server(val requestId: String?) : ApiError("Something went wrong. Try again.")
}
