package com.gym.app.features.notifications

import com.gym.app.core.api.ApiError
import com.gym.app.designsystem.ViewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {
    private fun note(
        id: String,
        read: Boolean,
    ) = AppNotification(
        id,
        "injury_recorded",
        "Title $id",
        "Body $id",
        "2026-12-13T10:00:00Z",
        if (read) "2026-12-13T11:00:00Z" else null,
    )

    private class FakeApi(var pages: MutableList<() -> NotificationPage>) : NotificationsApi {
        val marked = mutableListOf<String>()
        var gymSeen: String? = null

        override suspend fun list(
            gym: String,
            limit: Int,
        ): NotificationPage {
            gymSeen = gym
            return pages.removeAt(0)()
        }

        override suspend fun markRead(
            gym: String,
            id: String,
        ): AppNotification {
            marked += id
            return AppNotification(
                id,
                "injury_recorded",
                "Title $id",
                "Body $id",
                "2026-12-13T10:00:00Z",
                "2026-12-13T12:00:00Z",
            )
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        api: FakeApi,
        gym: String? = "gym-a",
    ) = NotificationsViewModel(api) { gym }

    @Test
    fun loadsTheListAndCountsUnread() =
        runTest {
            val api =
                FakeApi(
                    mutableListOf({ NotificationPage(listOf(note("1", false), note("2", true), note("3", false))) }),
                )
            val model = viewModel(api)

            model.load()

            assertTrue(model.state.value is ViewState.Success)
            assertEquals(2, model.unreadCount())
            assertEquals("gym-a", api.gymSeen)
        }

    @Test
    fun anEmptyListIsTheEmptyState() =
        runTest {
            val model = viewModel(FakeApi(mutableListOf({ NotificationPage(emptyList()) })))

            model.load()

            assertEquals(ViewState.Empty, model.state.value)
        }

    @Test
    fun aServerFailureIsTheErrorStateAndRetryWorks() =
        runTest {
            val failure = { throw HttpException(Response.error<Any>(500, "{}".toResponseBody())) }
            val model = viewModel(FakeApi(mutableListOf(failure, { NotificationPage(listOf(note("1", false))) })))

            model.load()
            assertTrue((model.state.value as ViewState.Error).error is ApiError.Server)

            model.load()
            assertTrue(model.state.value is ViewState.Success)
        }

    @Test
    fun markingReadUpdatesTheItemAndTheCount() =
        runTest {
            val api = FakeApi(mutableListOf({ NotificationPage(listOf(note("1", false))) }))
            val model = viewModel(api)
            model.load()

            model.markRead("1")

            assertEquals(0, model.unreadCount())
            assertEquals(listOf("1"), api.marked)
        }

    @Test
    fun markAllReadOnlyTouchesUnreadOnes() =
        runTest {
            val api =
                FakeApi(
                    mutableListOf({ NotificationPage(listOf(note("1", false), note("2", true), note("3", false))) }),
                )
            val model = viewModel(api)
            model.load()

            model.markAllRead()

            assertEquals(listOf("1", "3"), api.marked)
            assertEquals(0, model.unreadCount())
        }

    @Test
    fun noActiveGymMeansNothingIsLoaded() =
        runTest {
            val api = FakeApi(mutableListOf())
            val model = viewModel(api, gym = null)

            model.load()

            assertEquals(ViewState.Empty, model.state.value)
            assertEquals(null, api.gymSeen)
        }

    @Test
    fun theAccessibleLabelSaysHowManyAreUnread() {
        assertEquals("Notifications, none unread", NotificationsViewModel.bellLabel(0))
        assertEquals("Notifications, 3 unread", NotificationsViewModel.bellLabel(3))
    }
}
