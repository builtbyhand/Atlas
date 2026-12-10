package com.mizan.atlas.di

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.room.Room
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.alerts.DataStoreAlertPreferencesRepository
import com.mizan.atlas.data.local.AlertHistoryDao
import com.mizan.atlas.data.local.AtlasDao
import com.mizan.atlas.data.local.AtlasDatabase
import com.mizan.atlas.data.map.DataStoreMapFilterRepository
import com.mizan.atlas.data.map.MapFilterRepository
import com.mizan.atlas.data.repository.DefaultLayerRepository
import com.mizan.atlas.data.repository.DefaultMarketsRepository
import com.mizan.atlas.data.repository.DefaultNewsRepository
import com.mizan.atlas.data.repository.DefaultTelemetryStatusRepository
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.repository.MarketsRepository
import com.mizan.atlas.data.repository.NewsRepository
import com.mizan.atlas.data.repository.TelemetryStatusRepository
import com.mizan.atlas.data.settings.DataStoreSettingsRepository
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.widget.AtlasWidget
import com.mizan.atlas.widget.WidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @Named("defaultDispatcher")
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Named("mapClockTicker")
    fun provideMapClockTicker(): Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideHttpClient(json: Json): HttpClient = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(10, TimeUnit.SECONDS)
                readTimeout(15, TimeUnit.SECONDS)
            }
        }
        install(ContentNegotiation) {
            json(json)
        }
    }

    @Provides
    @Singleton
    fun provideAtlasDatabase(@ApplicationContext context: Context): AtlasDatabase =
        Room.databaseBuilder(
            context,
            AtlasDatabase::class.java,
            "atlas.db",
        ).addMigrations(
            AtlasDatabase.MIGRATION_1_2,
            AtlasDatabase.MIGRATION_2_3,
            AtlasDatabase.MIGRATION_3_4,
        )
            .build()

    @Provides
    fun provideAtlasDao(database: AtlasDatabase): AtlasDao = database.atlasDao()

    @Provides
    fun provideAlertHistoryDao(database: AtlasDatabase): AlertHistoryDao = database.alertHistoryDao()

    @Provides
    @Singleton
    fun provideWidgetUpdater(@ApplicationContext context: Context): WidgetUpdater =
        WidgetUpdater { AtlasWidget().updateAll(context) }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindLayerRepository(
        impl: DefaultLayerRepository,
    ): LayerRepository

    @Binds
    @Singleton
    abstract fun bindNewsRepository(
        impl: DefaultNewsRepository,
    ): NewsRepository

    @Binds
    @Singleton
    abstract fun bindAlertPreferencesRepository(
        impl: DataStoreAlertPreferencesRepository,
    ): AlertPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindMarketsRepository(
        impl: DefaultMarketsRepository,
    ): MarketsRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: DataStoreSettingsRepository,
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindMapFilterRepository(
        impl: DataStoreMapFilterRepository,
    ): MapFilterRepository

    @Binds
    @Singleton
    abstract fun bindTelemetryStatusRepository(
        impl: DefaultTelemetryStatusRepository,
    ): TelemetryStatusRepository
}
