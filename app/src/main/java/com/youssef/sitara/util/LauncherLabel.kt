package com.youssef.sitara.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Two launcher entries point at the same activity: the app's own name and a neutral one.
 * Exactly one is enabled, so the label under the icon is a choice rather than a fixed fact,
 * and nothing else about the app changes when it flips.
 *
 * The launcher re-reads the components immediately, which can close the app; that is why the
 * Settings row says so before it runs.
 */
object LauncherLabel {

    private const val MAIN = "com.youssef.sitara.ui.MainActivity"
    private const val NEUTRAL = "com.youssef.sitara.ui.MainActivityNeutral"

    fun apply(context: Context, neutral: Boolean) {
        val manager = context.packageManager
        val enable = ComponentName(context.packageName, if (neutral) NEUTRAL else MAIN)
        val disable = ComponentName(context.packageName, if (neutral) MAIN else NEUTRAL)
        runCatching {
            // Enable the one that should show first, so the launcher never loses the app.
            manager.setComponentEnabledSetting(
                enable,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            manager.setComponentEnabledSetting(
                disable,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
