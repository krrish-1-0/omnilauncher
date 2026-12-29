package com.omnilauncher.app

import android.app.Application
import com.omnilauncher.app.core.update.UpdateCheckWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OmniLauncherApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UpdateCheckWorker.schedulePeriodicCheck(this)
    }
}
