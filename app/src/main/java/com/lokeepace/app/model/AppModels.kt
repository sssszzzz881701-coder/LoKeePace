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

enum class NavCapsuleStyle(val title: String) {
    LIQUID_GLASS("Liquid Glass"),
    TONAL_FALLBACK("Tonal (энергосбережение)")
}

enum class WorkoutPhase {
    IDLE,
    RUNNING,
    PAUSED
}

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
    val elapsedSeconds: Long = 0L,
    val targetMinutes: Int = 30,
    val speedKmh: Double = 0.0,
    val distanceKm: Double = 0.0,
    val steps: Int = 0,
    val caloriesKcal: Int = 0,
    val heartRateBpm: Int = 0,
    val hrSamples: List<Pair<Long, Long>> = emptyList(),
    val treadmillConnected: Boolean = false,
    val treadmillName: String = "RFX T340F",
    val protocolLabel: String = "Не подключена",
    val hrConnected: Boolean = false,
    val hrDeviceName: String = "Часы не подключены",
    val lastHealthSyncMessage: String? = null
)
