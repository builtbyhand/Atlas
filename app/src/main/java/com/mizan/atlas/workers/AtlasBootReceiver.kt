package com.mizan.atlas.workers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AtlasBootReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootEntryPoint {
        fun alertPreferencesRepository(): AlertPreferencesRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(appContext, BootEntryPoint::class.java)
                val prefs = entryPoint.alertPreferencesRepository().preferences.first()
                AlertScheduler.ensurePeriodicChecks(appContext, prefs.backgroundChecksEnabled)
                AlertScheduler.ensureDailyDigest(
                    context = appContext,
                    enabled = prefs.dailyDigestEnabled,
                    hourLocal = prefs.dailyDigestHourLocal,
                    minuteLocal = prefs.dailyDigestMinuteLocal,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
