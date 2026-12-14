package com.gym.app.core.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.util.Base64

/** What the app needs from the access token: who may do what, and until when. */
class AccessToken private constructor(
    val raw: String,
    val roles: List<String>,
    val gymIds: List<String>,
    private val expiresAt: Instant?,
) {
    fun isExpired(now: Instant): Boolean = expiresAt?.let { !it.isAfter(now) } ?: true

    companion object {
        private const val PARTS = 3

        fun parse(raw: String): AccessToken? {
            val parts = raw.split('.')
            if (parts.size != PARTS) return null
            return runCatching {
                val payload = String(Base64.getUrlDecoder().decode(parts[1]))
                val claims = Json.parseToJsonElement(payload).jsonObject
                AccessToken(
                    raw = raw,
                    roles = claims.objectAt("realm_access")?.stringList("roles").orEmpty(),
                    gymIds = claims.stringList("gym_ids"),
                    expiresAt = claims["exp"]?.jsonPrimitive?.longOrNull?.let(Instant::ofEpochSecond),
                )
            }.getOrNull()
        }

        private fun JsonObject.objectAt(key: String): JsonObject? = this[key] as? JsonObject

        private fun JsonObject.stringList(key: String): List<String> =
            (this[key] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
    }
}
