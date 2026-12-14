package com.gym.app.core.push

import android.content.Context
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.UUID

@Serializable
data class DeviceTokenBody(val platform: String, val token: String)

/** PUT /device-tokens/{token_id}: 201 the first time, 200 on a replay. */
interface DeviceTokensApi {
    @PUT("device-tokens/{id}")
    suspend fun put(
        @Path("id") id: String,
        @Body body: DeviceTokenBody,
    )
}

interface DeviceIdStore {
    fun get(): String?

    fun save(id: String)
}

class PrefsDeviceIdStore(context: Context) : DeviceIdStore {
    private val prefs = context.getSharedPreferences("gym_device", Context.MODE_PRIVATE)

    override fun get(): String? = prefs.getString(KEY, null)

    override fun save(id: String) {
        prefs.edit().putString(KEY, id).apply()
    }

    private companion object {
        const val KEY = "device_id"
    }
}

/** Tells the backend which phone to alert. The phone keeps one id for good, so repeating the call is safe. */
class DeviceRegistrar(private val api: DeviceTokensApi, private val ids: DeviceIdStore) {
    private fun deviceId(): String = ids.get() ?: UUID.randomUUID().toString().also(ids::save)

    suspend fun register(token: String) {
        api.put(deviceId(), DeviceTokenBody("android", token))
    }
}
