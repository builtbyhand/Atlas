package com.mizan.atlas.ui.map

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import com.mizan.atlas.R
import com.mizan.atlas.data.model.MapFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

fun formatEventShareText(feature: MapFeature): String = buildString {
    append(feature.title)
    append("\nSeverity: S").append(feature.severity).append(" • Layer: ").append(feature.layer)
    if (feature.magnitude != null) {
        append(String.format(Locale.US, " • M%.1f", feature.magnitude))
    }
    if (feature.timeIso.isNotBlank()) {
        append("\nTime (UTC): ").append(feature.timeIso)
    }
    append("\nSource: ").append(feature.source)
    val url = feature.url
    if (!url.isNullOrBlank()) {
        append("\n").append(url)
    } else {
        append(String.format(Locale.US, "\nCoordinates: %.3f, %.3f", feature.lat, feature.lon))
    }
}

fun shareEventText(context: Context, feature: MapFeature) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, feature.title)
        putExtra(Intent.EXTRA_TEXT, formatEventShareText(feature))
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.map_share_event)),
    )
}

suspend fun shareMapSnapshot(context: Context, sourceBitmap: Bitmap, attributionText: String) {
    val uri = withContext(Dispatchers.Default) {
        val annotated = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(annotated)
        val textSizePx = (annotated.width * 0.024f).coerceIn(22f, 36f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = textSizePx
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

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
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
