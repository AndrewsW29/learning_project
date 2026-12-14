package com.gym.app.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ApiErrorMapperTest {
    @Test
    fun mapsPlainStatusCodes() {
        assertEquals(ApiError.Unauthorized, ApiErrorMapper.map(401, null, null))
        assertEquals(ApiError.Forbidden, ApiErrorMapper.map(403, null, null))
        assertEquals(ApiError.NotFound, ApiErrorMapper.map(404, null, null))
        assertEquals(ApiError.Unavailable, ApiErrorMapper.map(503, null, null))
    }

    @Test
    fun readsTheRequestIdOfAServerError() {
        val error = ApiErrorMapper.map(500, """{"type":"t","title":"x","status":500,"request_id":"req_9"}""", null)

        assertEquals(ApiError.Server("req_9"), error)
        assertEquals("Something went wrong. Try again.", error.message)
    }

    @Test
    fun aServerErrorNeverLeaksInternals() {
        val error = ApiErrorMapper.map(500, """{"detail":"NullPointerException at Db.java:42"}""", null)

        assertFalse(error.message.contains("Db.java"))
    }

    @Test
    fun rateLimitedKeepsTheWaitAndAPlainMessage() {
        val error = ApiErrorMapper.map(429, null, "30")

        assertEquals(ApiError.RateLimited(30), error)
        assertEquals("Too many requests, try again in a moment", error.message)
    }

    @Test
    fun aBodyThatIsNotJsonStillGivesAnError() {
        assertEquals(ApiError.Unknown, ApiErrorMapper.map(418, "<html>", null))
    }
}
