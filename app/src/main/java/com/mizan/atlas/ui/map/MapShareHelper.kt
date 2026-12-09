package com.mizan.atlas.ui.map

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.model.formatReadableIsoDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val READABLE_UTC_PATTERN = "EEE d MMM, HH:mm 'UTC'"

data class RelativeTimeStrings(
    val justNow: String,
    val minutesAgo: (Long) -> String,
    val hoursAgo: (Long) -> String,
    val daysAgo: (Long) -> String,
)

data class ShareTextStrings(
    val layerLabel: String,
    val severityLine: String,
    val magnitudeSuffix: String?,
    val timeLine: String?,
    val sourceLine: String,
    val coordinatesLine: String,
)

fun formatRelativeAndAbsoluteTime(
    timeEpochMs: Long,
    timeIso: String,
    nowEpochMs: Long,
    strings: RelativeTimeStrings,
    locale: Locale = Locale.getDefault(),
    includeIso: Boolean = BuildConfig.DEBUG,
): String {
    val absolute = formatAbsoluteUtc(timeEpochMs, timeIso, locale, includeIso)
    if (timeEpochMs <= 0L || nowEpochMs < timeEpochMs) {
        return absolute
    }
    val diffMs = nowEpochMs - timeEpochMs
    val relative = when {
        diffMs < 60_000L -> strings.justNow
        diffMs < 3_600_000L -> strings.minutesAgo(diffMs / 60_000L)
        diffMs < 86_400_000L -> strings.hoursAgo(diffMs / 3_600_000L)
        else -> strings.daysAgo(diffMs / 86_400_000L)
    }
    return if (absolute.isNotBlank()) "$relative ($absolute)" else relative
}

internal fun formatAbsoluteUtc(
    timeEpochMs: Long,
    timeIso: String,
    locale: Locale = Locale.getDefault(),
    includeIso: Boolean = BuildConfig.DEBUG,
): String =
    if (timeEpochMs > 0L) {
        DateTimeFormatter.ofPattern(READABLE_UTC_PATTERN, locale)
            .withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochMilli(timeEpochMs))
    } else {
        formatReadableIsoDateTime(timeIso, locale, includeIso = includeIso)
    }

internal fun contextRelativeTimeStrings(context: Context): RelativeTimeStrings =
    RelativeTimeStrings(
        justNow = context.getString(R.string.time_just_now),
        minutesAgo = { mins -> context.getString(R.string.time_minutes_ago, mins) },
        hoursAgo = { hrs -> context.getString(R.string.time_hours_ago, hrs) },
        daysAgo = { days -> context.getString(R.string.time_days_ago, days) },
    )

@Composable
internal fun formatEventTimestamp(
    timeEpochMs: Long,
    timeIso: String,
    nowEpochMs: Long = System.currentTimeMillis(),
): String {
    val context = LocalContext.current
    return formatRelativeAndAbsoluteTime(
        timeEpochMs = timeEpochMs,
        timeIso = timeIso,
        nowEpochMs = nowEpochMs,
        strings = contextRelativeTimeStrings(context),
    )
}

internal fun resolveLayerLabelRes(layerId: String): Int? =
    MapLayer.entries.firstOrNull { it.id == layerId }?.labelRes

internal fun resolveLayerLabel(context: Context, layerId: String): String {
    val resId = resolveLayerLabelRes(layerId)
    return if (resId != null) context.getString(resId) else layerId
}

fun formatEventShareText(
    feature: MapFeature,
    strings: ShareTextStrings,
): String = buildString {
    append(feature.title)
    append('\n').append(strings.severityLine)
    if (!strings.magnitudeSuffix.isNullOrBlank()) {
        append(strings.magnitudeSuffix)
    }
    if (!strings.timeLine.isNullOrBlank()) {
        append('\n').append(strings.timeLine)
    }
    append('\n').append(strings.sourceLine)
    val url = feature.url
    if (!url.isNullOrBlank()) {
        append('\n').append(url)
    } else {
        append('\n').append(strings.coordinatesLine)
    }
}

fun formatEventShareText(
    context: Context,
    feature: MapFeature,
    nowEpochMs: Long = System.currentTimeMillis(),
): String {
    val layerLabel = resolveLayerLabel(context, feature.layer)
    val formattedTime = formatRelativeAndAbsoluteTime(
        timeEpochMs = feature.timeEpochMs,
        timeIso = feature.timeIso,
        nowEpochMs = nowEpochMs,
        strings = contextRelativeTimeStrings(context),
    )
    val strings = ShareTextStrings(
        layerLabel = layerLabel,
        severityLine = context.getString(R.string.map_share_severity_line, feature.severity, layerLabel),
        magnitudeSuffix = feature.magnitude?.let {
            context.getString(R.string.map_share_magnitude_suffix, it)
        },
        timeLine = formattedTime.takeIf { it.isNotBlank() }?.let {
            context.getString(R.string.map_share_time_line, it)
        },
        sourceLine = context.getString(R.string.map_share_source_line, feature.source),
        coordinatesLine = context.getString(R.string.map_share_coordinates_line, feature.lat, feature.lon),
    )
    return formatEventShareText(feature, strings)
}

fun shareEventText(context: Context, feature: MapFeature) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, feature.title)
        putExtra(Intent.EXTRA_TEXT, formatEventShareText(context, feature))
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.map_share_event)),
    )
}

suspend fun shareMapSnapshot(context: Context, sourceBitmap: Bitmap, attributionText: String) {
    val uri = withContext(Dispatchers.Default) {
        val annotated = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)
        drawSnapshotAttribution(annotated, attributionText)

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { old -> if (old.isFile) old.delete() }
        val file = File(dir, "atlas_map_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            annotated.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        annotated.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.map_share_snapshot)),
    )
}

private fun drawSnapshotAttribution(annotated: Bitmap, attributionText: String) {
    val canvas = Canvas(annotated)
    var textSizePx = (annotated.width * 0.020f).coerceIn(18f, 30f)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = textSizePx
    }
    val maxTextWidth = (annotated.width * 0.90f).coerceAtLeast(120f)
    val measured = textPaint.measureText(attributionText)
    if (measured > maxTextWidth && measured > 0f) {
        textSizePx = (textSizePx * (maxTextWidth / measured)).coerceAtLeast(12f)
        textPaint.textSize = textSizePx
    }
    val pad = textSizePx * 0.6f
    val textWidth = textPaint.measureText(attributionText)
    val bgRect = RectF(
        pad,
        annotated.height - textSizePx - pad * 2.4f,
        (pad * 3f + textWidth).coerceAtMost(annotated.width - pad),
        annotated.height - pad,
    )
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(196, 11, 18, 25)
    }
    canvas.drawRoundRect(bgRect, 12f, 12f, bgPaint)
    canvas.drawText(
        attributionText,
        bgRect.left + pad,
        bgRect.bottom - pad * 0.7f,
        textPaint,
    )
}
