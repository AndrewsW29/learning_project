package com.gym.app.core.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock

/** Who is signed in right now, read from the stored access token. */
class AuthSession(private val store: TokenStore, private val clock: Clock = Clock.systemUTC()) {
    private val state = MutableStateFlow(isSignedIn())

    /** Screens watch this: a 401 or a sign-out flips it and the app shows the sign-in page. */
    val signedIn: StateFlow<Boolean> = state

    private fun token(): AccessToken? = store.load()?.let(AccessToken::parse)

    fun isSignedIn(): Boolean = token()?.isExpired(clock.instant()) == false

    fun accessToken(): String? = if (isSignedIn()) token()?.raw else null

    fun roles(): List<String> = token()?.roles.orEmpty()

    fun gymIds(): List<String> = token()?.gymIds.orEmpty()

    /** The gym the app works in. For now the first of the person; a gym picker comes with multi-gym support. */
    fun activeGymId(): String? = gymIds().firstOrNull()

    /** Call after the token store changed (for example after a sign-in). */
    fun refresh() {
        state.value = isSignedIn()
    }

    fun signOut() {
        store.clear()
        state.value = false
    }
}
