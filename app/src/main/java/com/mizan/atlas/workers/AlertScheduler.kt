package com.mizan.atlas.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mizan.atlas.data.alerts.DailyDigestBuilder
import java.util.concurrent.TimeUnit

object AlertScheduler {
    private const val PERIODIC_WORK_NAME = "atlas_background_hazard_checks"
    private const val DAILY_DIGEST_WORK_NAME = "atlas_daily_digest"

    fun ensurePeriodicChecks(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<AtlasAlertWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun triggerImmediateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<AtlasAlertWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    fun ensureDailyDigest(
        context: Context,
        enabled: Boolean,
        hourLocal: Int,
        minuteLocal: Int,
    ) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(DAILY_DIGEST_WORK_NAME)
            return
        }
        val initialDelayMs = DailyDigestBuilder.computeInitialDelayMillis(
            nowEpochMs = System.currentTimeMillis(),
            targetHourLocal = hourLocal,
            targetMinuteLocal = minuteLocal,
        )
        scheduleDailyDigestAtDelay(context, initialDelayMs)
    }

    fun scheduleDailyDigestAtDelay(context: Context, delayMs: Long) {
        val request = OneTimeWorkRequestBuilder<AtlasDailyDigestWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DAILY_DIGEST_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
