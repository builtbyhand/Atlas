package com.mizan.atlas.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mizan.atlas.data.alerts.AlertEvaluator
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.local.AlertHistoryDao
import com.mizan.atlas.data.local.AlertHistoryEntity
import com.mizan.atlas.data.repository.LayerRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.ZoneId

class AtlasAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun layerRepository(): LayerRepository
        fun alertPreferencesRepository(): AlertPreferencesRepository
        fun alertHistoryDao(): AlertHistoryDao
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerEntryPoint::class.java,
        )
        val prefsRepo = entryPoint.alertPreferencesRepository()
        val prefs = prefsRepo.preferences.first()
        if (!prefs.backgroundChecksEnabled) {
            return Result.success()
        }

        val layerRepo = entryPoint.layerRepository()
        val pushLayers = AlertLayer.entries.filter { it.supportsPushAlerts }
        for (layer in pushLayers) {
            layerRepo.refreshLayer(layer.id)
        }

        val allFeatures = layerRepo.observeFeatures(pushLayers.map { it.id }.toSet()).first()
        val notifiedIds = prefsRepo.notifiedEventIds.first()
        val nowMs = System.currentTimeMillis()

        val triggered = AlertEvaluator.filterTriggeredEvents(
            features = allFeatures,
            prefs = prefs,
            notifiedIds = notifiedIds,
            epochMs = nowMs,
            zoneId = ZoneId.systemDefault(),
        )

        if (triggered.isNotEmpty()) {
            val historyEntities = triggered.map { feature ->
                AlertHistoryEntity(
                    id = feature.id,
                    layer = feature.layer,
                    title = feature.title,
                    severity = feature.severity,
                    source = feature.source,
                    triggeredAtEpochMs = nowMs,
                )
            }
            entryPoint.alertHistoryDao().insertAlertHistory(historyEntities)
            prefsRepo.recordNotifiedIds(triggered.map { it.id }.toSet())
            AlertNotificationHelper.postAlerts(applicationContext, triggered)
        }

        return Result.success()
    }
}
