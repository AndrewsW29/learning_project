package com.bank.mobile.core.error

/** Why a request failed; drives the error and offline screens (spec FR-005, US5). */
sealed interface UiError {
    data object Offline : UiError
    data object ServiceUnavailable : UiError
    data class Rejected(val message: String) : UiError
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Failure(val error: UiError) : UiState<Nothing>
}
