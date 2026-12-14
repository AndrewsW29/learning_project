package com.gym.app.features.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gym.app.core.api.ApiError
import com.gym.app.core.api.safeApiCall
import com.gym.app.designsystem.ViewState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The signed-in person's notifications in the active gym: the in-app list and the bell count. */
class NotificationsViewModel(
    private val api: NotificationsApi,
    private val gymId: () -> String?,
) : ViewModel() {
    private val mutableState = MutableStateFlow<ViewState<List<AppNotification>>>(ViewState.Loading)
    val state: StateFlow<ViewState<List<AppNotification>>> = mutableState

    fun unreadCount(): Int = (mutableState.value as? ViewState.Success)?.value?.count { it.isUnread } ?: 0

    suspend fun load() {
        val gym = gymId()
        if (gym == null) {
            mutableState.value = ViewState.Empty
            return
        }
        mutableState.value = ViewState.Loading
        mutableState.value =
            safeApiCall { api.list(gym) }.fold(
                onSuccess = { ViewState.fromList(it.data) },
                onFailure = { ViewState.Error(it as? ApiError ?: ApiError.Unknown) },
            )
    }

    suspend fun markRead(id: String) {
        val gym = gymId() ?: return
        val current = (mutableState.value as? ViewState.Success)?.value ?: return
        safeApiCall { api.markRead(gym, id) }.onSuccess { updated ->
            mutableState.value = ViewState.Success(current.map { if (it.id == id) updated else it })
        }
    }

    suspend fun markAllRead() {
        val unread = (mutableState.value as? ViewState.Success)?.value?.filter { it.isUnread }.orEmpty()
        unread.forEach { markRead(it.id) }
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    companion object {
        fun bellLabel(unread: Int) = "Notifications, ${if (unread == 0) "none" else unread.toString()} unread"
    }
}
