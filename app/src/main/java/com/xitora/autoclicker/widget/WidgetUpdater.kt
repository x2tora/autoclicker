package com.xitora.autoclicker.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/**
 * Coordinates updates for both AutoClicker home screen widgets.
 */
object WidgetUpdater {
    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return

        val presetIds = runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, PresetLaunchWidgetProvider::class.java))
        }.getOrNull() ?: IntArray(0)
        if (presetIds.isNotEmpty()) {
            runCatching { PresetLaunchWidgetProvider.updateWidgets(appContext, manager, presetIds) }
        }

        val statusIds = runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, OverlayStatusWidgetProvider::class.java))
        }.getOrNull() ?: IntArray(0)
        if (statusIds.isNotEmpty()) {
            runCatching { OverlayStatusWidgetProvider.updateWidgets(appContext, manager, statusIds) }
        }
    }
}
