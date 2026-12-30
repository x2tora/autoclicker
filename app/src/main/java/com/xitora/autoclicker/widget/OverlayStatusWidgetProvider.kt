package com.xitora.autoclicker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.RemoteViews
import com.xitora.autoclicker.MainActivity
import com.xitora.autoclicker.R
import com.xitora.autoclicker.data.AutoClickerStateHolder
import com.xitora.autoclicker.service.AutoClickAccessibilityService
import com.xitora.autoclicker.util.AppLocaleHelper

/**
 * Widget 2: Compact Status / Toggle Widget.
 * Shows live Accessibility + Overlay status and offers a 1-tap toggle or Accessibility settings shortcut.
 */
class OverlayStatusWidgetProvider : AppWidgetProvider() {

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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_OVERLAY) {
            val service = AutoClickAccessibilityService.instance
            if (service == null) {
                val settingsIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(settingsIntent) }
            } else {
                val holder = AutoClickerStateHolder.getInstance(context.applicationContext)
                holder.loadSync()
                val rt = holder.runtime.value
                if (rt.isOverlayVisible) {
                    service.hideOverlay()
                } else {
                    service.showOverlay(rt.activeMode)
                }
            }
            WidgetUpdater.refreshAll(context)
        }
    }

    companion object {
        const val ACTION_TOGGLE_OVERLAY = "com.xitora.autoclicker.widget.ACTION_TOGGLE_OVERLAY"
        private const val REQ_OPEN_SETTINGS = 2001
        private const val REQ_TOGGLE_OVERLAY = 2002
        private const val REQ_OPEN_MAIN = 2003

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val localized = AppLocaleHelper.wrapContext(context)
            val holder = AutoClickerStateHolder.getInstance(context)
            holder.loadSync()
            val service = AutoClickAccessibilityService.instance
            val accEnabled = service != null || holder.checkAccessibilityServiceEnabled()
            val rt = holder.runtime.value
            val isOverlayVisible = service != null && rt.isOverlayVisible
            val isClicking = isOverlayVisible && rt.isClicking

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_overlay_status)
                views.setTextViewText(
                    R.id.widget_status_acc,
                    localized.getString(
                        if (accEnabled) R.string.widget_status_acc_on else R.string.widget_status_acc_off,
                    ),
                )
                views.setTextViewText(
                    R.id.widget_status_overlay,
                    localized.getString(
                        when {
                            isClicking -> R.string.widget_status_running
                            isOverlayVisible -> R.string.widget_status_shown
                            else -> R.string.widget_status_hidden
                        },
                    ),
                )

                val actionPi = if (!accEnabled) {
                    views.setTextViewText(
                        R.id.widget_status_action_btn,
                        localized.getString(R.string.widget_status_btn_perm),
                    )
                    views.setInt(
                        R.id.widget_status_action_btn,
                        "setBackgroundResource",
                        R.drawable.widget_btn_warning,
                    )
                    val settingsIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    PendingIntent.getActivity(
                        context,
                        REQ_OPEN_SETTINGS + widgetId,
                        settingsIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                } else {
                    views.setTextViewText(
                        R.id.widget_status_action_btn,
                        localized.getString(
                            if (isOverlayVisible) R.string.widget_status_btn_hide else R.string.widget_status_btn_show,
                        ),
                    )
                    views.setInt(
                        R.id.widget_status_action_btn,
                        "setBackgroundResource",
                        if (isOverlayVisible) R.drawable.widget_btn_success else R.drawable.widget_btn_primary,
                    )
                    val toggleIntent = Intent(context, OverlayStatusWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_OVERLAY
                    }
                    PendingIntent.getBroadcast(
                        context,
                        REQ_TOGGLE_OVERLAY + widgetId,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                }
                views.setOnClickPendingIntent(R.id.widget_status_action_btn, actionPi)

                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val openAppPi = PendingIntent.getActivity(
                    context,
                    REQ_OPEN_MAIN + widgetId,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_status_info, openAppPi)
                views.setOnClickPendingIntent(R.id.widget_status_icon, openAppPi)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
