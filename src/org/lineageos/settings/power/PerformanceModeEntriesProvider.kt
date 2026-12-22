/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.power

import android.content.Context
import com.android.settingslib.drawer.CategoryKey
import com.android.settingslib.drawer.EntriesProvider
import com.android.settingslib.drawer.EntryController
import com.android.settingslib.drawer.ProviderSwitch
import org.lineageos.settings.R

/** Performance mode switch in Settings > Battery. */
class PerformanceModeEntriesProvider : EntriesProvider() {
    override fun createEntryControllers(): List<EntryController> =
        listOf(PerformanceModeSwitch(getContext()!!))

    private class PerformanceModeSwitch(private val context: Context) : EntryController(),
        ProviderSwitch {
        override fun getKey() = PowerModes.KEY_PERFORMANCE_MODE

        override fun getMetaData() = MetaData(CategoryKey.CATEGORY_BATTERY)
            .setTitle(R.string.performance_mode_title)
            .setSummary(R.string.performance_mode_summary)

        override fun isSwitchChecked() = PowerModes.isPerformanceEnabled(context)

        override fun onSwitchCheckedChanged(checked: Boolean) =
            PowerModes.setPerformanceEnabled(context, checked)

        override fun getSwitchErrorMessage(attemptedChecked: Boolean): String =
            context.getString(R.string.performance_mode_error)
    }
}
