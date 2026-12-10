package com.mizan.atlas.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mizan.atlas.data.alerts.AlertEvaluator
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.alerts.DailyDigestBuilder
import com.mizan.atlas.data.repository.LayerRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.ZoneId

class AtlasDailyDigestWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun layerRepository(): LayerRepository
        fun alertPreferencesRepository(): AlertPreferencesRepository
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerEntryPoint::class.java,
        )
        val prefs = entryPoint.alertPreferencesRepository().preferences.first()
        val nowMs = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        if (prefs.dailyDigestEnabled) {
            val wasQuietDeferred = inputData.getBoolean(AlertScheduler.KEY_QUIET_DEFERRED, false)
            if (AlertEvaluator.isWithinQuietHours(prefs, nowMs, zoneId)) {
                val quietDelayMs = DailyDigestBuilder.computeQuietHoursEndDelayMillis(prefs, nowMs, zoneId)
                AlertScheduler.scheduleDailyDigestAtDelay(applicationContext, quietDelayMs, quietDeferred = true)
            } else {
                val layerRepo = entryPoint.layerRepository()
                if (!prefs.backgroundChecksEnabled) {
                    for (layer in AlertLayer.entries) {
                        layerRepo.refreshLayer(layer.id)
                    }
                }
                if (AlertNotificationHelper.hasNotificationPermission(applicationContext)) {
                    val cachedFeatures = layerRepo
                        .observeFeatures(AlertLayer.entries.map { it.id }.toSet())
                        .first()
                    val summary = DailyDigestBuilder.build(
                        features = cachedFeatures,
                        prefs = prefs,
                        nowEpochMs = nowMs,
                    )
                    if (summary.totalMatchingEvents > 0) {
                        AlertNotificationHelper.postDailyDigest(applicationContext, summary)
                    }
                }
                AlertScheduler.ensureDailyDigest(
                    context = applicationContext,
                    enabled = true,
                    hourLocal = prefs.dailyDigestHourLocal,
                    minuteLocal = prefs.dailyDigestMinuteLocal,
                    forceNextDay = wasQuietDeferred,
                )
            }
        }
        return Result.success()
    }
}
