package com.xitora.autoclicker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.xitora.autoclicker.MainActivity
import com.xitora.autoclicker.R
import com.xitora.autoclicker.data.AutoClickerStateHolder
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.util.AppLocaleHelper

/**
 * Widget 1: 1-Tap Preset Launch Widget.
 * Launches the pinned preset (or first active preset) directly into the floating overlay.
 */
class PresetLaunchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                updateWidgets(appContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    companion object {
        private const val REQ_LAUNCH_PRESET = 1001
        private const val REQ_OPEN_APP = 1002

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val localized = AppLocaleHelper.wrapContext(context)
            val holder = AutoClickerStateHolder.getInstance(context)
            holder.loadSync()
            val activePresets = holder.state.value.presets.filterNot { it.isArchived }
            val chosen = activePresets.firstOrNull { it.isPinned } ?: activePresets.firstOrNull()

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_preset_launch)
                if (chosen != null) {
                    val modeLabel = localized.getString(
                        when (chosen.mode) {
                            ClickMode.SINGLE -> R.string.mode_single_title
                            ClickMode.MULTI -> R.string.mode_multi_title
                            ClickMode.SCENARIO -> R.string.mode_scenario_title
                        },
                    )
                    val intervalMs = ClickEngineCalculator.resolveIntervalMs(
                        chosen.timing.intervalValue,
                        chosen.timing.intervalUnit,
                    )
                    views.setTextViewText(R.id.widget_preset_title, chosen.name)
                    views.setTextViewText(R.id.widget_preset_subtitle, "$modeLabel · ${intervalMs}ms")
                } else {
                    views.setTextViewText(
                        R.id.widget_preset_title,
                        localized.getString(R.string.widget_preset_empty),
                    )
                    views.setTextViewText(
                        R.id.widget_preset_subtitle,
                        localized.getString(R.string.widget_preset_empty_sub),
                    )
                }
                views.setTextViewText(
                    R.id.widget_preset_launch_btn,
                    localized.getString(R.string.widget_preset_launch_btn),
                )

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    if (chosen != null) {
                        action = MainActivity.ACTION_LAUNCH_PRESET
                        putExtra(MainActivity.EXTRA_PRESET_ID, chosen.id)
                    } else {
                        action = MainActivity.ACTION_SINGLE_OVERLAY
                    }
                }
                val launchPi = PendingIntent.getActivity(
                    context,
                    REQ_LAUNCH_PRESET + widgetId,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_preset_launch_btn, launchPi)

                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    action = MainActivity.ACTION_OPEN_PRESETS
                }
                val openAppPi = PendingIntent.getActivity(
                    context,
                    REQ_OPEN_APP + widgetId,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_preset_info, openAppPi)
                views.setOnClickPendingIntent(R.id.widget_preset_icon, openAppPi)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
