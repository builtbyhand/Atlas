package com.mizan.atlas.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mizan.atlas.MainActivity
import com.mizan.atlas.R
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.workers.AlertNotificationHelper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AtlasWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun layerRepository(): LayerRepository
        fun alertPreferencesRepository(): AlertPreferencesRepository
        fun settingsRepository(): SettingsRepository
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(COMPACT_SIZE, WIDE_SIZE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = withContext(Dispatchers.IO) {
            val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
            val layerRepo = entryPoint.layerRepository()
            val layerIds = AlertLayer.entries.map { it.id }.toSet()
            val features = layerRepo.observeFeatures(layerIds).first()
            val meta = layerRepo.observeAllLayerMeta().first()
            val lastUpdated = meta.values.mapNotNull { it.updatedAtEpochMs.takeIf { ts -> ts > 0L } }.maxOrNull()
            val prefs = entryPoint.alertPreferencesRepository().preferences.first()
            val dataSaver = entryPoint.settingsRepository().settings.first().dataSaverEnabled
            AtlasWidgetDataBuilder.build(
                features = features,
                lastUpdatedEpochMs = lastUpdated,
                prefs = prefs,
                dataSaverEnabled = dataSaver,
                nowEpochMs = System.currentTimeMillis(),
            )
        }
        provideContent {
            AtlasWidgetTheme {
                AtlasWidgetContent(state = state)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_FEATURE_ID = "atlas_open_feature_id"
        private val COMPACT_SIZE = DpSize(110.dp, 110.dp)
        private val WIDE_SIZE = DpSize(250.dp, 110.dp)
    }
}

@Composable
private fun AtlasWidgetContent(state: AtlasWidgetState) {
    val context = LocalContext.current
    val isWide = LocalSize.current.width >= 200.dp
    val nowMs = System.currentTimeMillis()
    val timeStrings = relativeTimeStrings(context)
    val updatedLabel = state.lastUpdatedEpochMs?.let {
        AtlasWidgetDataBuilder.formatRelativeAge(it, nowMs, timeStrings)
    } ?: context.getString(R.string.widget_not_synced)
    val openEventsIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        data = Uri.parse(AtlasWidgetDataBuilder.EVENTS_DEEP_LINK_URI)
        putExtra(AlertNotificationHelper.EXTRA_OPEN_EVENTS, true)
    }
    val openEventsDesc = context.getString(R.string.widget_open_events_desc)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(12.dp)
            .background(GlanceTheme.colors.surface)
            .padding(12.dp),
    ) {
        WidgetHeader(
            state = state,
            isWide = isWide,
            updatedLabel = updatedLabel,
            openEventsDesc = openEventsDesc,
            openEventsIntent = openEventsIntent,
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        if (state.events.isEmpty()) {
            val emptyText = if (state.totalCachedCount == 0) {
                context.getString(R.string.widget_empty_sync)
            } else {
                context.getString(R.string.widget_empty_filtered)
            }
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity(openEventsIntent))
                    .semantics { contentDescription = openEventsDesc },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = emptyText,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                    maxLines = 2,
                )
            }
        } else {
            val maxRows = if (isWide) 3 else 2
            state.events.take(maxRows).forEach { event ->
                WidgetEventRow(event = event, isWide = isWide, nowMs = nowMs, timeStrings = timeStrings)
            }
        }
    }
}

@Composable
private fun WidgetHeader(
    state: AtlasWidgetState,
    isWide: Boolean,
    updatedLabel: String,
    openEventsDesc: String,
    openEventsIntent: Intent,
) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(actionStartActivity(openEventsIntent))
            .semantics { contentDescription = openEventsDesc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = context.getString(R.string.widget_title),
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        if (isWide) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = regionSummaryText(context, state),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            if (state.dataSaverEnabled) {
                Text(
                    text = context.getString(R.string.widget_data_saver),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
            }
        } else {
            Spacer(modifier = GlanceModifier.defaultWeight())
        }
        Text(
            text = updatedLabel,
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetEventRow(
    event: WidgetEventItem,
    isWide: Boolean,
    nowMs: Long,
    timeStrings: RelativeTimeStrings,
) {
    val context = LocalContext.current
    val eventIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        data = Uri.parse(AtlasWidgetDataBuilder.eventDeepLinkUri(event.id))
        putExtra(AtlasWidget.EXTRA_OPEN_FEATURE_ID, event.id)
    }
    val rowDesc = context.getString(R.string.widget_open_event_desc, event.title)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clickable(actionStartActivity(eventIntent))
            .semantics { contentDescription = rowDesc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .cornerRadius(4.dp)
                .background(ColorProvider(widgetSeverityColor(event.severity)))
                .padding(horizontal = 5.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "S${event.severity}",
                style = TextStyle(
                    color = ColorProvider(widgetSeverityOnColor(event.severity)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = event.title,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        if (isWide) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = AtlasWidgetDataBuilder.formatRelativeAge(event.timeEpochMs, nowMs, timeStrings),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp),
                maxLines = 1,
            )
        }
    }
}

private fun relativeTimeStrings(context: Context): RelativeTimeStrings = RelativeTimeStrings(
    justNow = context.getString(R.string.widget_time_just_now),
    minutesAgo = { mins -> context.resources.getQuantityString(R.plurals.widget_time_minutes_ago, mins, mins) },
    hoursAgo = { hours -> context.resources.getQuantityString(R.plurals.widget_time_hours_ago, hours, hours) },
)

private fun regionSummaryText(context: Context, state: AtlasWidgetState): String = when {
    state.isWorldwide -> context.getString(R.string.widget_worldwide)
    state.selectedRegionCount > 0 -> context.getString(R.string.widget_regions_count, state.selectedRegionCount)
    state.hasCustomRegion -> context.getString(R.string.widget_custom_region)
    else -> context.getString(R.string.widget_worldwide)
}
