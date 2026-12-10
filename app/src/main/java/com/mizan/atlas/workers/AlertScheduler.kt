package com.mizan.atlas.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mizan.atlas.data.alerts.DailyDigestBuilder
import java.util.concurrent.TimeUnit

object AlertScheduler {
    private const val PERIODIC_WORK_NAME = "atlas_background_hazard_checks"
    private const val DAILY_DIGEST_WORK_NAME = "atlas_daily_digest"
    private const val WIDGET_REFRESH_WORK_NAME = "atlas_widget_refresh"
    const val KEY_QUIET_DEFERRED = "quiet_deferred"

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
        forceNextDay: Boolean = false,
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
            forceNextDay = forceNextDay,
        )
        scheduleDailyDigestAtDelay(context, initialDelayMs, quietDeferred = false)
    }

    fun scheduleDailyDigestAtDelay(
        context: Context,
        delayMs: Long,
        quietDeferred: Boolean = false,
    ) {
        val request = OneTimeWorkRequestBuilder<AtlasDailyDigestWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_QUIET_DEFERRED to quietDeferred))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DAILY_DIGEST_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun ensureWidgetRefresh(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WIDGET_REFRESH_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<AtlasWidgetWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            WIDGET_REFRESH_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
