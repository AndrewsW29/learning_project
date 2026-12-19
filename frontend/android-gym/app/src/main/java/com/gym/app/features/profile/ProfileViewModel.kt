package com.gym.app.features.profile

import androidx.lifecycle.ViewModel
import com.gym.app.core.api.ApiError
import com.gym.app.core.api.safeApiCall
import com.gym.app.designsystem.ViewState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** What the person is typing; kept apart from the loaded profile so a failed save loses nothing. */
data class ProfileForm(
    val fullName: String = "",
    val preferredName: String = "",
    val phone: String = "",
    val units: UnitSystem = UnitSystem.METRIC,
)

/** View and update my profile and units (GET and PATCH /me). */
class ProfileViewModel(private val api: ProfileApi) : ViewModel() {
    private val mutableState = MutableStateFlow<ViewState<MyProfile>>(ViewState.Loading)
    val state: StateFlow<ViewState<MyProfile>> = mutableState

    private val mutableForm = MutableStateFlow(ProfileForm())
    val form: StateFlow<ProfileForm> = mutableForm

    private val mutableMessage = MutableStateFlow<String?>(null)
    val problem: StateFlow<String?> = mutableMessage

    private val mutableSaved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = mutableSaved

    fun edit(change: (ProfileForm) -> ProfileForm) {
        mutableForm.update(change)
        mutableSaved.value = false
    }

    suspend fun load() {
        mutableState.value = ViewState.Loading
        mutableState.value =
            safeApiCall { api.me() }.fold(
                onSuccess = {
                    mutableForm.value =
                        ProfileForm(
                            it.user.fullName,
                            it.user.preferredName.orEmpty(),
                            it.user.phone.orEmpty(),
                            UnitSystem.fromCode(it.user.displayUnits),
                        )
                    ViewState.Success(it)
                },
                onFailure = { ViewState.Error(it as? ApiError ?: ApiError.Unknown) },
            )
    }

    /** Sends every field; an empty optional field goes as null so it is cleared. */
    suspend fun save() {
        val values = mutableForm.value
        if (values.fullName.isBlank()) {
            mutableMessage.value = "Enter your name."
            return
        }
        mutableMessage.value = null
        mutableSaved.value = false
        val body =
            JsonObject(
                mapOf(
                    "full_name" to JsonPrimitive(values.fullName.trim()),
                    "preferred_name" to textOrNull(values.preferredName),
                    "phone" to textOrNull(values.phone),
                    "display_units" to JsonPrimitive(values.units.code),
                ),
            )
        safeApiCall { api.update(body) }.fold(
            onSuccess = { mutableSaved.value = true },
            onFailure = { mutableMessage.value = ((it as? ApiError) ?: ApiError.Unknown).message },
        )
    }

    private fun textOrNull(value: String) = if (value.isBlank()) JsonNull else JsonPrimitive(value.trim())
}
