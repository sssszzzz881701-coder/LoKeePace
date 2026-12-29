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
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Velocity
import com.lokeepace.app.model.WorkoutState
import java.time.Instant
import java.time.ZoneOffset

class HealthConnectManager(private val context: Context) {
    val permissions = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(SpeedRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class)
    )

    fun isAvailable(): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasAllPermissions(): Boolean {
        if (!isAvailable()) return false
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        return granted.containsAll(permissions)
    }

    suspend fun writeWorkout(
        state: WorkoutState,
        hrSamples: List<Pair<Long, Long>>,
        startTime: Instant,
        endTime: Instant
    ): Result<String> = runCatching {
        if (!isAvailable()) error("Health Connect недоступен на устройстве")
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        if (!granted.containsAll(permissions)) error("Нет разрешений Health Connect")

        val safeEnd = if (endTime.isAfter(startTime)) endTime else startTime.plusSeconds(1)
        val zoneOffset = ZoneOffset.systemDefault().rules.getOffset(startTime)
        val sessionKey = "lokeepace_${startTime.epochSecond}"
        val metadata = Metadata.autoRecorded(
            device = Device(type = Device.TYPE_FITNESS_BAND),
            clientRecordId = sessionKey
        )

        val exerciseType = if (state.speedKmh >= 6.2) {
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
        if (state.speedKmh > 0.0) {
            records += SpeedRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                samples = listOf(
                    SpeedRecord.Sample(
                        time = safeEnd,
                        speed = Velocity.kilometersPerHour(state.speedKmh)
                    )
                ),
                metadata = metadata
            )
        }
        if (hrSamples.isNotEmpty()) {
            records += HeartRateRecord(
                startTime = startTime,
                startZoneOffset = zoneOffset,
                endTime = safeEnd,
                endZoneOffset = zoneOffset,
                samples = hrSamples.map { (epochMs, bpm) ->
                    HeartRateRecord.Sample(
                        time = Instant.ofEpochMilli(epochMs),
                        beatsPerMinute = bpm
                    )
                },
                metadata = metadata
            )
        }

        client.insertRecords(records)
        "Сохранено в Health Connect (${state.steps} шагов, %.2f км)".format(state.distanceKm)
    }
}
