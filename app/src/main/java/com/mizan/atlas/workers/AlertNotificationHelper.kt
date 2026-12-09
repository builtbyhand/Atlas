package com.mizan.atlas.workers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mizan.atlas.MainActivity
import com.mizan.atlas.R
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.DailyDigestSummary
import com.mizan.atlas.data.model.MapFeature

object AlertNotificationHelper {
    const val CHANNEL_ID = "atlas_hazard_alerts"
    const val DIGEST_CHANNEL_ID = "atlas_daily_digest"
    const val EXTRA_OPEN_EVENTS = "atlas_open_events"
    private const val MAX_INDIVIDUAL_NOTIFICATIONS = 5
    private const val DIGEST_NOTIFICATION_ID = 41001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.alerts_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.alerts_channel_desc)
        }
        manager.createNotificationChannel(channel)
        if (manager.getNotificationChannel(DIGEST_CHANNEL_ID) == null) {
            val digestChannel = NotificationChannel(
                DIGEST_CHANNEL_ID,
                context.getString(R.string.alerts_digest_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.alerts_digest_channel_desc)
            }
            manager.createNotificationChannel(digestChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    @Suppress("MissingPermission")
    fun postAlerts(context: Context, events: List<MapFeature>) {
        if (events.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        events.take(MAX_INDIVIDUAL_NOTIFICATIONS).forEach { feature ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("${feature.source} (S${feature.severity})")
                .setContentText(feature.title)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            manager.notify(feature.id.hashCode(), notification)
        }
    }

    @Suppress("MissingPermission")
    fun postDailyDigest(context: Context, summary: DailyDigestSummary) {
        if (summary.totalMatchingEvents <= 0 || !hasNotificationPermission(context)) return
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_EVENTS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            DIGEST_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val layerCountsText = summary.countsByLayer.entries
            .sortedByDescending { it.value }
            .joinToString(", ") { (layer, count) ->
                "${context.getString(digestLayerLabelRes(layer))}: $count"
            }
        val topTitles = summary.topEvents.joinToString(" • ") { "S${it.severity} ${it.title}" }
        val bodyText = if (topTitles.isNotBlank()) "$layerCountsText — $topTitles" else layerCountsText
        val notification = NotificationCompat.Builder(context, DIGEST_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.alerts_digest_notif_title, summary.totalMatchingEvents))
            .setContentText(layerCountsText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        NotificationManagerCompat.from(context).notify(DIGEST_NOTIFICATION_ID, notification)
    }

    private fun digestLayerLabelRes(layer: AlertLayer): Int = when (layer) {
        AlertLayer.EARTHQUAKES -> R.string.layer_earthquakes
        AlertLayer.WILDFIRES -> R.string.layer_wildfires
        AlertLayer.DISASTERS -> R.string.layer_disasters
        AlertLayer.WEATHER_ALERTS -> R.string.layer_weather_alerts
        AlertLayer.CONFLICT -> R.string.layer_conflict
        AlertLayer.EONET -> R.string.layer_eonet
    }
}
