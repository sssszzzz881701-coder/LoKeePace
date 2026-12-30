package com.lokeepace.app.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Velocity
import com.lokeepace.app.model.WeeklyDayPoint
import com.lokeepace.app.model.WorkoutState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset

class HealthConnectManager(private val context: Context) {
    val writePermissions = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(SpeedRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class)
    )

    val readPermissions = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )

    val permissions = writePermissions + readPermissions

    fun isAvailable(): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasWritePermissions(): Boolean {
        if (!isAvailable()) return false
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        return granted.containsAll(writePermissions)
    }

    suspend fun hasReadPermissions(): Boolean {
        if (!isAvailable()) return false
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        return granted.containsAll(readPermissions)
    }

    suspend fun hasAllPermissions(): Boolean = hasWritePermissions() && hasReadPermissions()

    suspend fun readCurrentWeekTotals(): List<WeeklyDayPoint>? = runCatching {
        if (!isAvailable() || !hasReadPermissions()) return@runCatching null
        val client = HealthConnectClient.getOrCreate(context)
        val today = LocalDate.now()
        val monday = today.with(DayOfWeek.MONDAY)
        val labels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

        val response = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(
                    TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                    StepsRecord.COUNT_TOTAL,
                    DistanceRecord.DISTANCE_TOTAL
                ),
                timeRangeFilter = TimeRangeFilter.between(
                    monday.atStartOfDay(),
                    monday.plusDays(7).atStartOfDay()
                ),
                timeRangeSlicer = Period.ofDays(1)
            )
        )
        val byDate = response.associateBy { it.startTime.toLocalDate() }
        (0..6).map { offset ->
            val d = monday.plusDays(offset.toLong())
            val bucket = byDate[d]
            WeeklyDayPoint(
                dayLabel = labels[offset],
                kcal = bucket?.result?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories?.toInt() ?: 0,
                steps = bucket?.result?.get(StepsRecord.COUNT_TOTAL)?.toInt() ?: 0,
                distanceKm = bucket?.result?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers ?: 0.0,
                minutes = 0
            )
        }
    }.getOrNull()

    private fun clampInstant(epochMs: Long, min: Instant, max: Instant): Instant {
        val inst = Instant.ofEpochMilli(epochMs)
        return when {
            inst.isBefore(min) -> min
            inst.isAfter(max) -> max
            else -> inst
        }
    }

    suspend fun writeWorkout(
        state: WorkoutState,
        hrSamples: List<Pair<Long, Long>>,
        speedSamples: List<Pair<Long, Double>> = emptyList(),
        startTime: Instant,
        endTime: Instant,
        writeEnabledByUser: Boolean
    ): Result<String> = runCatching {
        // Hard Zero-Write Guard for DEMO mode
        if (state.demoMode) {
            return@runCatching "Демо завершено (в Здоровье не пишется)"
        }
        if (!writeEnabledByUser) {
            return@runCatching "Сохранено локально (запись в Здоровье выключена)"
        }
        if (!isAvailable()) error("недоступен на устройстве")
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        if (!granted.containsAll(writePermissions)) error("нет разрешений на запись")

        val safeEnd = if (endTime.isAfter(startTime)) endTime else startTime.plusSeconds(1)
        val zoneOffset = ZoneOffset.systemDefault().rules.getOffset(startTime)
        val sessionKey = "lokeepace_${startTime.epochSecond}"
        val metadata = Metadata.autoRecorded(
            device = Device(type = Device.TYPE_FITNESS_BAND),
            clientRecordId = sessionKey
        )

        val computedAvgSpeedKmh = if (state.elapsedSeconds > 0L && state.distanceKm > 0.0) {
            state.distanceKm / (state.elapsedSeconds / 3600.0)
        } else 0.0
        val effectiveSpeedKmh = if (computedAvgSpeedKmh > 0.0) computedAvgSpeedKmh else state.speedKmh
        val exerciseType = if (effectiveSpeedKmh >= 6.2) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
        } else {
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        }

        val records = mutableListOf<androidx.health.connect.client.records.Record>(
            ExerciseSessionRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                exerciseType = exerciseType,
                title = "LoKeePace · ${state.treadmillName}",
                metadata = metadata
            )
        )

        if (state.steps > 0) {
            records += StepsRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                count = state.steps.toLong(),
                metadata = metadata
            )
        }
        if (state.distanceKm > 0.0) {
            records += DistanceRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                distance = Length.kilometers(state.distanceKm),
                metadata = metadata
            )
        }
        if (state.caloriesKcal > 0) {
            records += TotalCaloriesBurnedRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                energy = Energy.kilocalories(state.caloriesKcal.toDouble()),
                metadata = metadata
            )
        }

        val validSpeedSamples = speedSamples.filter { it.second > 0.0 }
        if (validSpeedSamples.isNotEmpty()) {
            val downsampled = validSpeedSamples.filterIndexed { idx, _ ->
                idx % 5 == 0 || idx == validSpeedSamples.lastIndex
            }
            records += SpeedRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                samples = downsampled.map { (epochMs, kmh) ->
                    SpeedRecord.Sample(
                        time = clampInstant(epochMs, startTime, safeEnd),
                        speed = Velocity.kilometersPerHour(kmh)
                    )
                },
                metadata = metadata
            )
        } else if (effectiveSpeedKmh > 0.0) {
            records += SpeedRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                samples = listOf(
                    SpeedRecord.Sample(
                        time = safeEnd,
                        speed = Velocity.kilometersPerHour(effectiveSpeedKmh)
                    )
                ),
                metadata = metadata
            )
        }

        if (hrSamples.isNotEmpty()) {
            // Downsample to <= 1 sample per 5 sec
            val downsampled = hrSamples.filterIndexed { idx, _ ->
                idx % 5 == 0 || idx == hrSamples.lastIndex
            }
            records += HeartRateRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                samples = downsampled.map { (epochMs, bpm) ->
                    HeartRateRecord.Sample(
                        time = clampInstant(epochMs, startTime, safeEnd),
                        beatsPerMinute = bpm
                    )
                },
                metadata = metadata
            )
        }

        client.insertRecords(records)
        "Сохранено в Здоровье (${state.steps} шаг., %.2f км, %.1f км/ч)".format(state.distanceKm, effectiveSpeedKmh)
    }
}
