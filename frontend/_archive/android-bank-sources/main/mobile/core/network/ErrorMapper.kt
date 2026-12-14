package com.bank.mobile.core.network

import com.bank.mobile.core.error.UiError
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException

/** Maps transport failures to the states the UI shows: offline, service unavailable (gateway fallbacks), or a rejection message. */
fun Throwable.toUiError(): UiError = when (this) {
    is UnknownHostException, is ConnectException -> UiError.Offline
    is SocketTimeoutException -> UiError.ServiceUnavailable
    is HttpException -> when (code()) {
        502, 503, 504 -> UiError.ServiceUnavailable
        in 400..499 -> UiError.Rejected(message().ifBlank { "La solicitud fue rechazada." })
        else -> UiError.ServiceUnavailable
    }
    is IOException -> UiError.Offline
    else -> UiError.ServiceUnavailable
}

suspend fun <T> safeCall(block: suspend () -> T): Result<T> =
    try { Result.success(block()) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { Result.failure(e) }
