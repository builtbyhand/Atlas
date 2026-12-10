package com.mizan.atlas.workers

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.widget.AtlasWidget
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

class AtlasWidgetWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun layerRepository(): LayerRepository
        fun settingsRepository(): SettingsRepository
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerEntryPoint::class.java,
        )
        val settings = entryPoint.settingsRepository().settings.first()
        if (!settings.dataSaverEnabled) {
            val layerRepo = entryPoint.layerRepository()
            for (layer in AlertLayer.entries.filter { it.supportsPushAlerts }) {
                layerRepo.refreshLayer(layer.id)
            }
        }
        AtlasWidget().updateAll(applicationContext)
        return Result.success()
    }
}
