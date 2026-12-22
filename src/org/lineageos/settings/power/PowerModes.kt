/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.RemoteException
import android.os.ServiceManager
import android.util.Log
import google.hardware.power.extension.pixel.IPowerExt
import org.lineageos.settings.utils.PreferenceUtils

/**
 * Performance mode, and telling the power HAL about Extreme Battery Saver. Android itself tells it
 * about the normal battery saver. The limits of each mode are in the device's powerhint.json.
 */
object PowerModes {
    private const val TAG = "PowerModes"
    private const val POWER_HAL = "android.hardware.power.IPower/default"
    private const val HINT_PERFORMANCE = "PERFORMANCE"
    private const val HINT_EXTREME_SAVER = "Flipendo"

    private const val EXTREME_SAVER_AUTHORITY = "com.google.android.flipendo.api"
    private const val EXTREME_SAVER_METHOD = "get_flipendo_state"
    private const val EXTREME_SAVER_KEY = "is_flipendo_aggressive"

    const val KEY_PERFORMANCE_MODE = "performance_mode"

    private fun powerExt() =
        IPowerExt.Stub.asInterface(ServiceManager.getService(POWER_HAL)?.getExtension())

    fun isSupported() = try {
        powerExt()?.isModeSupported(HINT_PERFORMANCE) ?: false
    } catch (e: RemoteException) {
        Log.e(TAG, "Failed to query the power HAL", e)
        false
    }

    fun isPerformanceEnabled(context: Context) =
        PreferenceUtils.getSharedPreferences(context).getBoolean(KEY_PERFORMANCE_MODE, false)

    /** Turning it on turns battery saver off, see [update] for the other way round. */
    fun setPerformanceEnabled(context: Context, enabled: Boolean): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java)!!
        if (enabled && powerManager.isPowerSaveMode
            && !powerManager.setPowerSaveModeEnabled(false)
        ) {
            return false
        }
        if (!setHint(HINT_PERFORMANCE, enabled)) return false
        PreferenceUtils.getSharedPreferences(context).edit()
            .putBoolean(KEY_PERFORMANCE_MODE, enabled).apply()
        return true
    }

    // shortcut: a power HAL that crashes loses its hints until the next change, link to its death
    // if that ever happens in practice.
    @JvmStatic
    fun start(context: Context) {
        if (!isSupported()) return
        val app = context.applicationContext
        val handler = Handler(HandlerThread(TAG).apply { start() }.looper)

        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = update(app)
        }, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), null, handler)
        try {
            app.contentResolver.registerContentObserver(
                Uri.parse("content://$EXTREME_SAVER_AUTHORITY/$EXTREME_SAVER_METHOD"), false,
                object : ContentObserver(handler) {
                    override fun onChange(selfChange: Boolean) = update(app)
                })
        } catch (e: RuntimeException) {
            Log.w(TAG, "Extreme Battery Saver is not available", e)
        }

        handler.post {
            if (isPerformanceEnabled(app)) setHint(HINT_PERFORMANCE, true)
            update(app)
        }
    }

    private fun update(context: Context) {
        val saverOn = context.getSystemService(PowerManager::class.java)!!.isPowerSaveMode
        if (saverOn && isPerformanceEnabled(context)) setPerformanceEnabled(context, false)
        setHint(HINT_EXTREME_SAVER, saverOn && isExtremeSaver(context))
    }

    private fun isExtremeSaver(context: Context) = try {
        context.contentResolver.call(EXTREME_SAVER_AUTHORITY, EXTREME_SAVER_METHOD, null, null)
            ?.getBoolean(EXTREME_SAVER_KEY) ?: false
    } catch (e: RuntimeException) {
        Log.w(TAG, "Failed to read the Extreme Battery Saver state", e)
        false
    }

    private fun setHint(hint: String, enabled: Boolean): Boolean {
        try {
            val ext = powerExt() ?: return false
            ext.setMode(hint, enabled)
            return true
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to set $hint to $enabled", e)
            return false
        }
    }
}
