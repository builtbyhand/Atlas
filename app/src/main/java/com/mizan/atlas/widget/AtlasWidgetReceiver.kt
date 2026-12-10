package com.mizan.atlas.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.mizan.atlas.workers.AlertScheduler

class AtlasWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AtlasWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        AlertScheduler.ensureWidgetRefresh(context, enabled = true)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        AlertScheduler.ensureWidgetRefresh(context, enabled = false)
    }
}
