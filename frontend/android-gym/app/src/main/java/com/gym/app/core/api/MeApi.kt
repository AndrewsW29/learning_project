package com.gym.app.core.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET

@Serializable
data class Me(
    @SerialName("full_name") val fullName: String = "",
)

/** First service of the contract (GET /me); each story adds its own services next to this one. */
interface MeApi {
    @GET("me")
    suspend fun me(): Me
}
