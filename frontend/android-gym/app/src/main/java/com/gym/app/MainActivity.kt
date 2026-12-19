package com.gym.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.gym.app.core.auth.AuthRedirectBus
import com.gym.app.core.auth.AuthSession
import com.gym.app.core.auth.OidcClient
import com.gym.app.core.auth.TokenStore
import com.gym.app.features.notifications.NotificationsApi
import com.gym.app.features.notifications.NotificationsViewModel
import com.gym.app.features.profile.ProfileApi
import com.gym.app.features.profile.ProfileViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var session: AuthSession

    @Inject lateinit var oidc: OidcClient

    @Inject lateinit var tokenStore: TokenStore

    @Inject lateinit var redirects: AuthRedirectBus

    @Inject lateinit var notificationsApi: NotificationsApi

    @Inject lateinit var profileApi: ProfileApi

    private val profile: ProfileViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ProfileViewModel(profileApi) as T
        }
    }

    private val notifications: NotificationsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                NotificationsViewModel(notificationsApi) { session.activeGymId() } as T
        }
    }

    private var signInMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val signedIn by session.signedIn.collectAsState()
            if (signedIn) RootScreen(notifications, profile) else SignInScreen(signInMessage, onSignIn = ::signIn)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let(redirects::deliver)
    }

    private fun signIn() {
        signInMessage = null
        lifecycleScope.launch {
            runCatching { oidc.signIn(tokenStore) }
                .onSuccess { session.refresh() }
                .onFailure { signInMessage = "We could not sign you in. Try again." }
        }
    }
}
