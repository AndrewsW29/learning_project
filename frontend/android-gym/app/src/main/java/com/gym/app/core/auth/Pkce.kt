package com.gym.app.core.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Proof Key for Code Exchange (RFC 7636): a stolen redirect cannot be turned into a token. */
object Pkce {
    private const val VERIFIER_BYTES = 32
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    fun newVerifier(): String = encoder.encodeToString(ByteArray(VERIFIER_BYTES).also(random::nextBytes))

    fun challenge(verifier: String): String =
        encoder.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
}
