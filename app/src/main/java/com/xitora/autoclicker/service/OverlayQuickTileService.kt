package com.xitora.autoclicker.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xitora.autoclicker.R
import com.xitora.autoclicker.data.AutoClickerStateHolder
import com.xitora.autoclicker.util.AppLocaleHelper

/**
 * Quick Settings tile toggling the floating AutoClicker overlay show/hide state.
 * Opens Accessibility settings when the accessibility service is not yet enabled.
 */
class OverlayQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val service = AutoClickAccessibilityService.instance
        if (service == null) {
            openAccessibilitySettings()
            updateTileState()
            return
        }
        val stateHolder = AutoClickerStateHolder.getInstance(applicationContext)
        stateHolder.loadSync()
        val rt = stateHolder.runtime.value
        if (rt.isOverlayVisible) {
            service.hideOverlay()
        } else {
            service.showOverlay(rt.activeMode)
        }
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val localized = AppLocaleHelper.wrapContext(this)
        val service = AutoClickAccessibilityService.instance
        val stateHolder = AutoClickerStateHolder.getInstance(applicationContext)
        val isOverlayVisible = service != null && stateHolder.runtime.value.isOverlayVisible

        tile.label = localized.getString(R.string.tile_overlay_label)
        tile.state = when {
            service == null -> Tile.STATE_INACTIVE
            isOverlayVisible -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                service == null -> localized.getString(R.string.tile_overlay_need_permission)
                isOverlayVisible -> localized.getString(R.string.tile_overlay_active)
                else -> localized.getString(R.string.tile_overlay_inactive)
            }
        }
        tile.updateTile()
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
