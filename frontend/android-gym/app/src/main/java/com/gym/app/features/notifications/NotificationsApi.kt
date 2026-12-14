package com.gym.app.features.notifications

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class AppNotification(
    val id: String,
    val kind: String,
    val title: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("read_at") val readAt: String? = null,
) {
    val isUnread: Boolean get() = readAt == null
}

@Serializable
data class NotificationPage(val data: List<AppNotification>)

/** GET and POST under /gyms/{gym_id}/notifications (docs/swagger/openapi.yaml). */
interface NotificationsApi {
    @GET("gyms/{gym}/notifications")
    suspend fun list(
        @Path("gym") gym: String,
        @Query("limit") limit: Int = PAGE_SIZE,
    ): NotificationPage

    @POST("gyms/{gym}/notifications/{id}/read")
    suspend fun markRead(
        @Path("gym") gym: String,
        @Path("id") id: String,
    ): AppNotification

    companion object {
        const val PAGE_SIZE = 25
    }
}
