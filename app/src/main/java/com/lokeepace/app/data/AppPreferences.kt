package com.lokeepace.app.data

import android.content.Context
import com.lokeepace.app.model.AppIconStyle
import com.lokeepace.app.model.CoachVoiceGender
import com.lokeepace.app.model.GoalType
import com.lokeepace.app.model.MusicGenre
import com.lokeepace.app.model.NavCapsuleStyle
import com.lokeepace.app.model.TreadmillSpeedMode

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("lokeepace_prefs", Context.MODE_PRIVATE)

    fun getIconStyle(): AppIconStyle {
        val raw = prefs.getString("icon_style", AppIconStyle.TRACK_PULSE.name)
        return AppIconStyle.entries.firstOrNull { it.name == raw } ?: AppIconStyle.TRACK_PULSE
    }

    fun setIconStyle(style: AppIconStyle) {
        prefs.edit().putString("icon_style", style.name).apply()
    }

    fun getPendingIconStyle(): AppIconStyle? {
        val raw = prefs.getString("pending_icon_style", null) ?: return null
        return AppIconStyle.entries.firstOrNull { it.name == raw }
    }

    fun setPendingIconStyle(style: AppIconStyle?) {
        if (style == null) {
            prefs.edit().remove("pending_icon_style").apply()
        } else {
            prefs.edit().putString("pending_icon_style", style.name).apply()
        }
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

    /** Zero-Write Guard: OFF by default until Sergey explicitly enables Health Connect write. */
    fun isHealthConnectWriteEnabled(): Boolean = prefs.getBoolean("hc_write_enabled", false)

    fun setHealthConnectWriteEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("hc_write_enabled", enabled).apply()
    }

    fun isBlePacketLoggerEnabled(): Boolean = prefs.getBoolean("ble_packet_logger", false)

    fun setBlePacketLoggerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("ble_packet_logger", enabled).apply()
    }

    fun getTreadmillSpeedMode(): TreadmillSpeedMode {
        val raw = prefs.getString("speed_mode", TreadmillSpeedMode.RUNNING_1_14.name)
        return TreadmillSpeedMode.entries.firstOrNull { it.name == raw } ?: TreadmillSpeedMode.RUNNING_1_14
    }

    fun setTreadmillSpeedMode(mode: TreadmillSpeedMode) {
        prefs.edit().putString("speed_mode", mode.name).apply()
    }

    fun getLastGoalType(): GoalType {
        val raw = prefs.getString("last_goal_type", GoalType.TIME.name)
        return GoalType.entries.firstOrNull { it.name == raw } ?: GoalType.TIME
    }

    fun getLastGoalValue(): Double = prefs.getFloat("last_goal_value", 20f).toDouble()

    fun setLastGoal(type: GoalType, value: Double) {
        prefs.edit()
            .putString("last_goal_type", type.name)
            .putFloat("last_goal_value", value.toFloat())
            .apply()
    }

    fun isAutoSlowdownOnGoal(): Boolean = prefs.getBoolean("auto_slowdown_goal", true)

    fun setAutoSlowdownOnGoal(enabled: Boolean) {
        prefs.edit().putBoolean("auto_slowdown_goal", enabled).apply()
    }

    fun getLubricationResetEpochMs(): Long = prefs.getLong("lube_reset_ms", 0L)

    fun markLubricatedNow() {
        prefs.edit().putLong("lube_reset_ms", System.currentTimeMillis()).apply()
    }

    fun getDailyKcalGoal(): Int = prefs.getInt("daily_kcal_goal", 500)

    // --- Музыка, голосовой тренер и карта вкусов (v0.3.0) ---
    fun isMusicEnabled(): Boolean = prefs.getBoolean("music_enabled", true)
    fun setMusicEnabled(enabled: Boolean) { prefs.edit().putBoolean("music_enabled", enabled).apply() }

    fun getMusicGenre(): MusicGenre {
        val raw = prefs.getString("music_genre", MusicGenre.ROCK.name)
        return MusicGenre.entries.firstOrNull { it.name == raw } ?: MusicGenre.ROCK
    }
    fun setMusicGenre(genre: MusicGenre) { prefs.edit().putString("music_genre", genre.name).apply() }

    fun isMusicVocalEnabled(): Boolean = prefs.getBoolean("music_vocal_enabled", true)
    fun setMusicVocalEnabled(enabled: Boolean) { prefs.edit().putBoolean("music_vocal_enabled", enabled).apply() }

    fun getMusicVolume(): Float = prefs.getFloat("music_volume", 0.72f).coerceIn(0.1f, 1.0f)
    fun setMusicVolume(volume: Float) { prefs.edit().putFloat("music_volume", volume.coerceIn(0.1f, 1.0f)).apply() }

    fun isCoachEnabled(): Boolean = prefs.getBoolean("coach_enabled", true)
    fun setCoachEnabled(enabled: Boolean) { prefs.edit().putBoolean("coach_enabled", enabled).apply() }

    fun getCoachVoiceGender(): CoachVoiceGender {
        val raw = prefs.getString("coach_gender", CoachVoiceGender.FEMALE.name)
        return CoachVoiceGender.entries.firstOrNull { it.name == raw } ?: CoachVoiceGender.FEMALE
    }
    fun setCoachVoiceGender(gender: CoachVoiceGender) { prefs.edit().putString("coach_gender", gender.name).apply() }

    fun getCoachHrLimitBpm(): Int = prefs.getInt("coach_hr_limit_bpm", 160).coerceIn(115, 195)
    fun setCoachHrLimitBpm(bpm: Int) { prefs.edit().putInt("coach_hr_limit_bpm", bpm.coerceIn(115, 195)).apply() }

    fun isNightMusicGenEnabled(): Boolean = prefs.getBoolean("night_music_gen", true)
    fun setNightMusicGenEnabled(enabled: Boolean) { prefs.edit().putBoolean("night_music_gen", enabled).apply() }

    fun getGenreTasteScores(): Map<MusicGenre, Int> =
        MusicGenre.entries.associateWith { prefs.getInt("taste_genre_${it.name}", 0) }

    fun adjustGenreTaste(genre: MusicGenre, delta: Int) {
        val cur = prefs.getInt("taste_genre_${genre.name}", 0)
        prefs.edit().putInt("taste_genre_${genre.name}", (cur + delta).coerceIn(-20, 50)).apply()
    }

    fun getVocalTasteBalance(): Int = prefs.getInt("taste_vocal_balance", 0)
    fun adjustVocalTaste(delta: Int) {
        val cur = prefs.getInt("taste_vocal_balance", 0)
        prefs.edit().putInt("taste_vocal_balance", (cur + delta).coerceIn(-20, 50)).apply()
    }
}
