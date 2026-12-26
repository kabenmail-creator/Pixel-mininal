package com.pixelminimal.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.appwidget.AppWidgetManager
import android.content.ComponentName

class MinuteTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PixelMinimalWidget::class.java))
        PixelMinimalWidget.updateAll(context, manager, ids)
        PixelMinimalWidget.scheduleNextMinute(context)
    }
    companion object { const val ACTION_TICK = "com.pixelminimal.widget.MINUTE_TICK" }
}
