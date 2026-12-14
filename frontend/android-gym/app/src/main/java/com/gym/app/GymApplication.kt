package com.gym.app

import android.app.Application
import com.gym.app.core.sync.SyncQueue
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GymApplication : Application() {
    /** Used by the background sync worker. */
    @Inject lateinit var syncQueue: SyncQueue
}
