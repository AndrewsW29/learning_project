package com.gym.app

import com.gym.app.features.notifications.NotificationsApi
import com.gym.app.features.profile.ProfileApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

/** One Retrofit service per part of the API contract. */
@Module
@InstallIn(SingletonComponent::class)
object ApiModule {
    @Provides @Singleton
    fun notificationsApi(retrofit: Retrofit): NotificationsApi = retrofit.create(NotificationsApi::class.java)

    @Provides @Singleton
    fun profileApi(retrofit: Retrofit): ProfileApi = retrofit.create(ProfileApi::class.java)
}
