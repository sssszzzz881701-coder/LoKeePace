package com.lokeepace.app.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.lokeepace.app.model.AppIconStyle

object IconSwitcher {
    fun applyLauncherIcon(context: Context, target: AppIconStyle) {
        val pm = context.packageManager
        AppIconStyle.entries.forEach { style ->
            val state = if (style == target) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, style.aliasClassName),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
