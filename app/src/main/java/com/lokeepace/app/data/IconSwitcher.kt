package com.lokeepace.app.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.AppIconStyle

object IconSwitcher {
    /**
     * ColorOS-safe launcher icon switch:
     * 1) Always ENABLE the target alias first so the package never has 0 launcher activities.
     * 2) Only then DISABLE the inactive aliases.
     * 3) Call from Activity.onStop() rather than mid-click.
     */
    fun applyLauncherIcon(context: Context, target: AppIconStyle) {
        runCatching {
            val pm = context.packageManager
            val targetCn = ComponentName(context.packageName, target.aliasClassName)
            if (pm.getComponentEnabledSetting(targetCn) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetCn,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            AppIconStyle.entries
                .filter { it != target }
                .forEach { style ->
                    val cn = ComponentName(context.packageName, style.aliasClassName)
                    if (pm.getComponentEnabledSetting(cn) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            cn,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            CrashLogger.event("ICON", "Применена иконка: ${target.title}")
        }.onFailure {
            CrashLogger.logError("ICON", "Не удалось переключить иконку", it)
        }
    }
}
