package com.lokeepace.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.lokeepace.app.model.CustomWorkoutPreset
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.TreadmillSpeedMode
import com.lokeepace.app.model.WeeklyDayPoint
import com.lokeepace.app.model.WorkoutSessionRecord
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LocalWorkoutDb(context: Context) : SQLiteOpenHelper(context, "lokeepace.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS workout_sessions (
                id TEXT PRIMARY KEY,
                is_demo INTEGER NOT NULL,
                title TEXT NOT NULL,
                started_at_ms INTEGER NOT NULL,
                duration_sec INTEGER NOT NULL,
                distance_km REAL NOT NULL,
                steps INTEGER NOT NULL,
                calories_kcal INTEGER NOT NULL,
                avg_speed_kmh REAL NOT NULL,
                max_speed_kmh REAL NOT NULL,
                avg_hr_bpm INTEGER NOT NULL,
                max_hr_bpm INTEGER NOT NULL,
                protocol_label TEXT NOT NULL,
                hc_sync_state TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS custom_presets (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                speed_mode TEXT NOT NULL,
                repeats INTEGER NOT NULL,
                blocks_json TEXT NOT NULL,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_started ON workout_sessions(started_at_ms DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 initial schema
    }

    fun insertSession(record: WorkoutSessionRecord) {
        val cv = ContentValues().apply {
            put("id", record.id)
            put("is_demo", if (record.isDemo) 1 else 0)
            put("title", record.title)
            put("started_at_ms", record.startedAtEpochMs)
            put("duration_sec", record.durationSec)
            put("distance_km", record.distanceKm)
            put("steps", record.steps)
            put("calories_kcal", record.caloriesKcal)
            put("avg_speed_kmh", record.avgSpeedKmh)
            put("max_speed_kmh", record.maxSpeedKmh)
            put("avg_hr_bpm", record.avgHeartRateBpm)
            put("max_hr_bpm", record.maxHeartRateBpm)
            put("protocol_label", record.protocolLabel)
            put("hc_sync_state", record.hcSyncState)
        }
        writableDatabase.insertWithOnConflict("workout_sessions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getRecentSessions(limit: Int = 20): List<WorkoutSessionRecord> {
        val list = mutableListOf<WorkoutSessionRecord>()
        readableDatabase.rawQuery(
            "SELECT id, is_demo, title, started_at_ms, duration_sec, distance_km, steps, calories_kcal, avg_speed_kmh, max_speed_kmh, avg_hr_bpm, max_hr_bpm, protocol_label, hc_sync_state FROM workout_sessions ORDER BY started_at_ms DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += WorkoutSessionRecord(
                    id = c.getString(0),
                    isDemo = c.getInt(1) == 1,
                    title = c.getString(2),
                    startedAtEpochMs = c.getLong(3),
                    durationSec = c.getLong(4),
                    distanceKm = c.getDouble(5),
                    steps = c.getInt(6),
                    caloriesKcal = c.getInt(7),
                    avgSpeedKmh = c.getDouble(8),
                    maxSpeedKmh = c.getDouble(9),
                    avgHeartRateBpm = c.getInt(10),
                    maxHeartRateBpm = c.getInt(11),
                    protocolLabel = c.getString(12),
                    hcSyncState = c.getString(13)
                )
            }
        }
        return list
    }

    fun getRealHoursSince(sinceEpochMs: Long): Double {
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(duration_sec), 0) FROM workout_sessions WHERE is_demo = 0 AND started_at_ms >= ?",
            arrayOf(sinceEpochMs.toString())
        ).use { c ->
            return if (c.moveToFirst()) c.getLong(0) / 3600.0 else 0.0
        }
    }

    fun getTodayTotals(includeDemoIfEmpty: Boolean = false): WeeklyDayPoint {
        val zone = ZoneId.systemDefault()
        val todayStartMs = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val row = querySum(todayStartMs, Long.MAX_VALUE, onlyReal = true)
        if (includeDemoIfEmpty && row.kcal == 0 && row.steps == 0) {
            return querySum(todayStartMs, Long.MAX_VALUE, onlyReal = false)
        }
        return row
    }

    fun getCurrentWeekPoints(): List<WeeklyDayPoint> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val monday = today.with(DayOfWeek.MONDAY)
        val labels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        val all = (0..6).map { offset ->
            val d = monday.plusDays(offset.toLong())
            val startMs = d.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            querySum(startMs, endMs, onlyReal = true).copy(dayLabel = labels[offset])
        }
        return all
    }

    private fun querySum(startMs: Long, endMs: Long, onlyReal: Boolean): WeeklyDayPoint {
        val filter = if (onlyReal) "AND is_demo = 0" else ""
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(calories_kcal),0), COALESCE(SUM(steps),0), COALESCE(SUM(distance_km),0.0), COALESCE(SUM(duration_sec),0) FROM workout_sessions WHERE started_at_ms >= ? AND started_at_ms < ? $filter",
            arrayOf(startMs.toString(), endMs.toString())
        ).use { c ->
            return if (c.moveToFirst()) {
                WeeklyDayPoint(
                    dayLabel = "",
                    kcal = c.getInt(0),
                    steps = c.getInt(1),
                    distanceKm = c.getDouble(2),
                    minutes = (c.getLong(3) / 60L).toInt()
                )
            } else {
                WeeklyDayPoint("", 0, 0, 0.0, 0)
            }
        }
    }

    fun saveCustomPreset(preset: CustomWorkoutPreset) {
        val arr = JSONArray()
        preset.blocks.forEach { b ->
            arr.put(
                JSONObject()
                    .put("title", b.title)
                    .put("durationSec", b.durationSec)
                    .put("speedKmh", b.speedKmh)
            )
        }
        val cv = ContentValues().apply {
            put("id", preset.id)
            put("name", preset.name)
            put("speed_mode", preset.speedMode.name)
            put("repeats", preset.repeats)
            put("blocks_json", arr.toString())
            put("updated_at_ms", Instant.now().toEpochMilli())
        }
        writableDatabase.insertWithOnConflict("custom_presets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteCustomPreset(id: String) {
        writableDatabase.delete("custom_presets", "id = ?", arrayOf(id))
    }

    fun getCustomPresets(): List<CustomWorkoutPreset> {
        val list = mutableListOf<CustomWorkoutPreset>()
        readableDatabase.rawQuery(
            "SELECT id, name, speed_mode, repeats, blocks_json FROM custom_presets ORDER BY updated_at_ms DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val modeRaw = c.getString(2)
                val mode = TreadmillSpeedMode.entries.firstOrNull { it.name == modeRaw } ?: TreadmillSpeedMode.RUNNING_1_14
                val arr = runCatching { JSONArray(c.getString(4)) }.getOrDefault(JSONArray())
                val blocks = mutableListOf<IntervalBlock>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    blocks += IntervalBlock(
                        title = o.optString("title", "Интервал"),
                        durationSec = o.optInt("durationSec", 60),
                        speedKmh = o.optDouble("speedKmh", 6.0)
                    )
                }
                if (blocks.isNotEmpty()) {
                    list += CustomWorkoutPreset(
                        id = c.getString(0),
                        name = c.getString(1),
                        speedMode = mode,
                        repeats = c.getInt(3).coerceAtLeast(1),
                        blocks = blocks
                    )
                }
            }
        }
        return list
    }
}
