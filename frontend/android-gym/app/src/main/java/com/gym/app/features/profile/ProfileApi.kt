package com.gym.app.features.profile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH

@Serializable
data class ProfileUser(
    @SerialName("full_name") val fullName: String,
    @SerialName("preferred_name") val preferredName: String? = null,
    val phone: String? = null,
    @SerialName("display_units") val displayUnits: String? = null,
)

@Serializable
data class ProfileMembership(val role: String)

@Serializable
data class MyProfile(
    val user: ProfileUser,
    val memberships: List<ProfileMembership> = emptyList(),
) {
    val roleSummary: String get() = memberships.joinToString(" · ") { it.role.replace('_', ' ') }
}

/** GET and PATCH /me (docs/swagger/openapi.yaml). */
interface ProfileApi {
    @GET("me")
    suspend fun me(): MyProfile

    @PATCH("me")
    suspend fun update(
        @Body body: JsonObject,
    ): ProfileUser
}
