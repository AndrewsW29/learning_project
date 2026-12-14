package com.gym.app.core.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first

/** MainActivity hands the redirect it receives to this bus; the launcher is waiting for it. */
class AuthRedirectBus {
    private val redirects = MutableSharedFlow<String>(extraBufferCapacity = 1)

    fun deliver(url: String) {
        redirects.tryEmit(url)
    }

    suspend fun next(): String = redirects.first()
}

/** Opens the sign-in page in a Custom Tab and waits for the app to be reopened by the redirect. */
class CustomTabAuthLauncher(private val context: Context, private val bus: AuthRedirectBus) : WebAuthLauncher {
    override suspend fun authenticate(
        url: String,
        callbackScheme: String,
    ): String {
        val intent = CustomTabsIntent.Builder().build().apply { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        intent.launchUrl(context, Uri.parse(url))
        return bus.next()
    }
}
