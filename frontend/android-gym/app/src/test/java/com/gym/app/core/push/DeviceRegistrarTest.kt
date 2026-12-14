package com.gym.app.core.push

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceRegistrarTest {
    private class FakeApi : DeviceTokensApi {
        val calls = mutableListOf<Pair<String, DeviceTokenBody>>()

        override suspend fun put(
            id: String,
            body: DeviceTokenBody,
        ) {
            calls += id to body
        }
    }

    private class MemoryIds : DeviceIdStore {
        private var id: String? = null

        override fun get(): String? = id

        override fun save(id: String) {
            this.id = id
        }
    }

    @Test
    fun registersThePhoneAsAndroidWithItsToken() =
        runTest {
            val api = FakeApi()

            DeviceRegistrar(api, MemoryIds()).register("fcm-token-123")

            assertEquals(DeviceTokenBody("android", "fcm-token-123"), api.calls.single().second)
        }

    @Test
    fun theSameDeviceKeepsTheSameIdSoAReplayIsSafe() =
        runTest {
            val api = FakeApi()
            val registrar = DeviceRegistrar(api, MemoryIds())

            registrar.register("a")
            registrar.register("b")

            assertEquals(api.calls[0].first, api.calls[1].first)
        }
}
