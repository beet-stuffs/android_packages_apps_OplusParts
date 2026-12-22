/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.power

import android.content.SharedPreferences
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import org.lineageos.settings.utils.PreferenceUtils

class PerformanceModeTileService : TileService() {
    // Battery saver can turn performance mode off while the tile is showing.
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PowerModes.KEY_PERFORMANCE_MODE) refresh()
    }

    override fun onStartListening() {
        PreferenceUtils.getSharedPreferences(this)
            .registerOnSharedPreferenceChangeListener(prefListener)
        refresh()
    }

    override fun onStopListening() {
        PreferenceUtils.getSharedPreferences(this)
            .unregisterOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onClick() {
        PowerModes.setPerformanceEnabled(this, !PowerModes.isPerformanceEnabled(this))
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state =
            if (PowerModes.isPerformanceEnabled(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
