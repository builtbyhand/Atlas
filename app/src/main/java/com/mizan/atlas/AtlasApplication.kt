package com.mizan.atlas

import android.app.Application
import android.os.StrictMode
import com.mizan.atlas.workers.AlertNotificationHelper
import com.mizan.atlas.workers.AlertScheduler
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AtlasApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AlertNotificationHelper.ensureChannel(this)
        AlertScheduler.ensurePeriodicChecks(this, enabled = true)
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectActivityLeaks()
                    .penaltyLog()
                    .build()
            )
        }
    }
}
