package com.lokeepace.app.model

enum class AppTab(val title: String) {
    WORKOUT("Тренировка"),
    PLANS("Планы"),
    CHALLENGES("Вызовы"),
    STATS("Статистика")
}

enum class AppIconStyle(
    val title: String,
    val subtitle: String,
    val aliasClassName: String
) {
    TRACK_PULSE(
        title = "Трек и Пульс",
        subtitle = "Овал дорожки и пик пульса (мята → циан)",
        aliasClassName = "com.lokeepace.app.LauncherTrackPulse"
    ),
    KINETIC_TRACK(
        title = "Кинетический трек",
        subtitle = "Двойная лента скорости со стрелками",
        aliasClassName = "com.lokeepace.app.LauncherKineticTrack"
    ),
    RUNNER_PULSE(
        title = "Бегун и Импульс",
        subtitle = "Силуэт бегуна над дугой дорожки",
        aliasClassName = "com.lokeepace.app.LauncherRunnerPulse"
    )
}

enum class HapticStrength(val baseScale: Float, val label: String) {
    OFF(0f, "Выкл"),
    LIGHT(0.38f, "Лёгкий"),
    COMFORTABLE(0.55f, "Комфорт"),
    CRISP(0.72f, "Чёткий");

    val tapScale: Float
        get() = if (this == OFF) 0f else (baseScale + 0.12f).coerceAtMost(0.85f)
}

enum class NavCapsuleStyle(val title: String) {
    LIQUID_GLASS("Liquid Glass"),
    TONAL_FALLBACK("Tonal (энергосбережение)")
}

enum class WorkoutPhase {
    IDLE,
    RUNNING,
    PAUSED
}

enum class RemoteUiMode {
    NONE,
    TOP_THIRD_DOCK,
    FULLSCREEN_HUD
}

enum class TreadmillSpeedMode(
    val label: String,
    val minKmh: Double,
    val maxKmh: Double
) {
    PANEL_1_6("Панель 1–6", 1.0, 6.0),
    RUNNING_1_14("Бег 1–14", 1.0, 14.0)
}

enum class LinkHealth {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    STALE,
    RECONNECTING,
    LOST,
    DEMO
}

data class DeviceLinkStatus(
    val health: LinkHealth = LinkHealth.DISCONNECTED,
    val label: String = "Не подключено",
    val protocol: String? = null,
    val lastPacketAgeMs: Long? = null,
    val reconnectAttempt: Int = 0,
    val rssiDbm: Int? = null,
    val isControlGranted: Boolean = false
)

data class ConnectionStatusState(
    val treadmill: DeviceLinkStatus = DeviceLinkStatus(label = "Беговая дорожка"),
    val heartRate: DeviceLinkStatus = DeviceLinkStatus(label = "Часы не подключены"),
    val isDemoMode: Boolean = false,
    val safetyKeyTripped: Boolean = false
)

enum class GoalType(val label: String, val unit: String) {
    TIME("Время", "мин"),
    DISTANCE("Дистанция", "км"),
    CALORIES("Калории", "ккал"),
    STEPS("Шаги", "шаг.")
}

data class WorkoutGoal(
    val type: GoalType,
    val targetValue: Double,
    val autoSlowdownOnFinish: Boolean = true
)

data class IntervalBlock(
    val title: String,
    val durationSec: Int,
    val speedKmh: Double
)

data class CustomWorkoutPreset(
    val id: String,
    val name: String,
    val speedMode: TreadmillSpeedMode,
    val blocks: List<IntervalBlock>,
    val repeats: Int = 1
) {
    fun flattenedBlocks(): List<IntervalBlock> = buildList {
        repeat(repeats.coerceAtLeast(1)) { r ->
            blocks.forEach { b ->
                val suffix = if (repeats > 1) " (${r + 1}/$repeats)" else ""
                add(b.copy(title = b.title + suffix))
            }
        }
    }

    val totalSeconds: Int get() = blocks.sumOf { it.durationSec } * repeats.coerceAtLeast(1)
}

data class WalkPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val totalMinutes: Int,
    val estimatedSteps: Int,
    val blocks: List<IntervalBlock>
)

data class FaqItem(
    val id: String,
    val category: String,
    val title: String,
    val body: String
)

data class WorkoutSessionRecord(
    val id: String,
    val isDemo: Boolean,
    val title: String,
    val startedAtEpochMs: Long,
    val durationSec: Long,
    val distanceKm: Double,
    val steps: Int,
    val caloriesKcal: Int,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val avgHeartRateBpm: Int,
    val maxHeartRateBpm: Int,
    val protocolLabel: String,
    val hcSyncState: String
)

data class WeeklyDayPoint(
    val dayLabel: String,
    val kcal: Int,
    val steps: Int,
    val distanceKm: Double,
    val minutes: Int
)

data class BleDeviceInfo(
    val address: String,
    val name: String,
    val rssi: Int,
    val isTreadmillCandidate: Boolean,
    val isHrCandidate: Boolean
)

data class WorkoutState(
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val demoMode: Boolean = false,
    val title: String = "Быстрый старт",
    val elapsedSeconds: Long = 0L,
    val targetMinutes: Int = 30,
    val speedKmh: Double = 0.0,
    val targetSpeedKmh: Double = 0.0,
    val distanceKm: Double = 0.0,
    val steps: Int = 0,
    val caloriesKcal: Int = 0,
    val heartRateBpm: Int = 0,
    val hrSensorContact: Boolean = true,
    val treadmillConnected: Boolean = false,
    val treadmillName: String = "RFX T340F",
    val protocolLabel: String = "Не подключена",
    val hrConnected: Boolean = false,
    val hrDeviceName: String = "Часы не подключены",
    val speedMode: TreadmillSpeedMode = TreadmillSpeedMode.RUNNING_1_14,
    val connectionStatus: ConnectionStatusState = ConnectionStatusState(),
    val activeGoal: WorkoutGoal? = null,
    val goalReached: Boolean = false,
    val activeBlockTitle: String? = null,
    val activeBlockIndex: Int = 0,
    val activeBlockTotal: Int = 0,
    val activeBlockRemainingSec: Int = 0,
    val lastHealthSyncMessage: String? = null
)
