package com.gym.app

import android.content.Context
import androidx.room.Room
import com.gym.app.core.api.ApiClientFactory
import com.gym.app.core.auth.AuthRedirectBus
import com.gym.app.core.auth.AuthSession
import com.gym.app.core.auth.CustomTabAuthLauncher
import com.gym.app.core.auth.KeystoreTokenStore
import com.gym.app.core.auth.OidcClient
import com.gym.app.core.auth.OidcConfig
import com.gym.app.core.auth.TokenStore
import com.gym.app.core.push.DeviceRegistrar
import com.gym.app.core.push.DeviceTokensApi
import com.gym.app.core.push.PrefsDeviceIdStore
import com.gym.app.core.sync.GymDatabase
import com.gym.app.core.sync.OutboxSender
import com.gym.app.core.sync.RoomOutboxStore
import com.gym.app.core.sync.SyncQueue
import com.gym.app.features.notifications.NotificationsApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    private val apiBase = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/"

    @Provides @Singleton
    fun tokenStore(
        @ApplicationContext context: Context,
    ): TokenStore = KeystoreTokenStore(context)

    @Provides @Singleton
    fun session(store: TokenStore) = AuthSession(store)

    @Provides @Singleton
    fun httpClient(session: AuthSession): OkHttpClient =
        ApiClientFactory.httpClient(tokenProvider = { session.accessToken() }, onUnauthorized = { session.signOut() })

    @Provides @Singleton
    fun retrofit(http: OkHttpClient): Retrofit = ApiClientFactory.retrofit(apiBase, http)

    @Provides @Singleton
    fun redirectBus() = AuthRedirectBus()

    @Provides @Singleton
    fun oidcClient(
        @ApplicationContext context: Context,
        bus: AuthRedirectBus,
    ) = OidcClient(OidcConfig.development, OkHttpClient(), CustomTabAuthLauncher(context, bus))

    @Provides @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): GymDatabase = Room.databaseBuilder(context, GymDatabase::class.java, "gym.db").build()

    @Provides @Singleton
    fun syncQueue(
        db: GymDatabase,
        http: OkHttpClient,
    ): SyncQueue = SyncQueue(RoomOutboxStore(db.outbox()), OutboxSender(http, apiBase)::send)

    @Provides @Singleton
    fun notificationsApi(retrofit: Retrofit): NotificationsApi = retrofit.create(NotificationsApi::class.java)

    @Provides @Singleton
    fun deviceRegistrar(
        retrofit: Retrofit,
        @ApplicationContext context: Context,
    ) = DeviceRegistrar(retrofit.create(DeviceTokensApi::class.java), PrefsDeviceIdStore(context))
}
