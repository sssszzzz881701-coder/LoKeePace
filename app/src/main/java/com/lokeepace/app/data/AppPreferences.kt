package com.lokeepace.app.data

import android.content.Context
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.NavCapsuleStyle

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("lokeepace_prefs", Context.MODE_PRIVATE)

    fun getIconStyle(): AppIconStyle {
        val raw = prefs.getString("icon_style", AppIconStyle.TRACK_PULSE.name)
        return AppIconStyle.entries.firstOrNull { it.name == raw } ?: AppIconStyle.TRACK_PULSE
    }

    fun setIconStyle(style: AppIconStyle) {
        prefs.edit().putString("icon_style", style.name).apply()
    }

    fun getSplashStyle(): AppIconStyle {
        val raw = prefs.getString("splash_style", AppIconStyle.TRACK_PULSE.name)
        return AppIconStyle.entries.firstOrNull { it.name == raw } ?: AppIconStyle.TRACK_PULSE
    }

    fun setSplashStyle(style: AppIconStyle) {
        prefs.edit().putString("splash_style", style.name).apply()
    }

    fun isSplashAnimationEnabled(): Boolean = prefs.getBoolean("splash_enabled", true)

    fun setSplashAnimationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("splash_enabled", enabled).apply()
    }

    fun getNavCapsuleStyle(): NavCapsuleStyle {
        val raw = prefs.getString("nav_style", NavCapsuleStyle.LIQUID_GLASS.name)
        return NavCapsuleStyle.entries.firstOrNull { it.name == raw } ?: NavCapsuleStyle.LIQUID_GLASS
    }

    fun setNavCapsuleStyle(style: NavCapsuleStyle) {
        prefs.edit().putString("nav_style", style.name).apply()
    }
}
