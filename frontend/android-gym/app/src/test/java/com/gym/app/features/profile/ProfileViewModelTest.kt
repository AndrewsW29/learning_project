package com.gym.app.features.profile

import com.gym.app.core.api.ApiError
import com.gym.app.designsystem.ViewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val me =
        MyProfile(
            ProfileUser("Chris Client", "Chris", "+1 555 0142", "imperial"),
            listOf(ProfileMembership("client"), ProfileMembership("gym_admin")),
        )

    private class FakeApi(
        val meCalls: MutableList<() -> MyProfile>,
        val updateFails: Boolean = false,
    ) : ProfileApi {
        var sent: JsonObject? = null

        override suspend fun me(): MyProfile = meCalls.removeAt(0)()

        override suspend fun update(body: JsonObject): ProfileUser {
            if (updateFails) throw HttpException(Response.error<Any>(500, "{}".toResponseBody()))
            sent = body
            return ProfileUser("x")
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadsMyProfileAndUnits() =
        runTest {
            val model = ProfileViewModel(FakeApi(mutableListOf({ me })))

            model.load()

            assertEquals("client · gym admin", (model.state.value as ViewState.Success).value.roleSummary)
            assertEquals("Chris Client", model.form.value.fullName)
            assertEquals(UnitSystem.IMPERIAL, model.form.value.units)
        }

    @Test
    fun aFailureIsTheErrorStateAndRetryWorks() =
        runTest {
            val failure = { throw HttpException(Response.error<Any>(500, "{}".toResponseBody())) }
            val model = ProfileViewModel(FakeApi(mutableListOf(failure, { me })))

            model.load()
            assertTrue((model.state.value as ViewState.Error).error is ApiError.Server)

            model.load()
            assertTrue(model.state.value is ViewState.Success)
        }

    @Test
    fun savingSendsTheUnitsAndClearsEmptyFieldsWithNull() =
        runTest {
            val api = FakeApi(mutableListOf({ me }))
            val model = ProfileViewModel(api)
            model.load()
            model.edit { it.copy(units = UnitSystem.METRIC, phone = "  ") }

            model.save()

            assertTrue(model.saved.value)
            assertEquals("metric", api.sent?.get("display_units")?.jsonPrimitive?.content)
            assertEquals(JsonNull, api.sent?.get("phone"))
            assertEquals("Chris", api.sent?.get("preferred_name")?.jsonPrimitive?.content)
        }

    @Test
    fun aBlankNameIsNotSent() =
        runTest {
            val api = FakeApi(mutableListOf({ me }))
            val model = ProfileViewModel(api)
            model.load()
            model.edit { it.copy(fullName = "   ") }

            model.save()

            assertEquals("Enter your name.", model.problem.value)
            assertEquals(null, api.sent)
        }

    @Test
    fun aFailedSaveKeepsWhatWasTypedAndSaysWhy() =
        runTest {
            val model = ProfileViewModel(FakeApi(mutableListOf({ me }), updateFails = true))
            model.load()
            model.edit { it.copy(fullName = "New Name") }

            model.save()

            assertFalse(model.saved.value)
            assertNotNull(model.problem.value)
            assertEquals("New Name", model.form.value.fullName)
        }
}
