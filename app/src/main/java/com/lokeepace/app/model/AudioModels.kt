package com.lokeepace.app.model

enum class MusicGenre(
    val title: String,
    val subtitle: String,
    val defaultBpm: Int,
    val minBpm: Int,
    val maxBpm: Int
) {
    ROCK("Рок", "Драйвовые гитары и плотный ритм", 128, 108, 152),
    HARD_ROCK("Хард-рок", "Мощный перегруз и двойная бочка", 142, 120, 166),
    POP("Поп", "Лёгкий светлый бит и тёплый бас", 122, 102, 142),
    DRUM_AND_BASS("Drum & Bass", "Быстрый брейкбит и глубокий саб-бас", 168, 156, 182)
}

enum class CoachVoiceGender(
    val title: String,
    val subtitle: String,
    val pitch: Float,
    val speechRate: Float
) {
    FEMALE("Мягкий женский", "Спокойная ровная подача", 1.06f, 0.94f),
    MALE("Мягкий мужской", "Тёплый низкий тембр", 0.84f, 0.93f)
}

enum class TrackFeedback {
    NONE,
    LIKED,
    DISLIKED
}

enum class CoachEventType {
    SAFETY_KEY_TRIPPED,
    HIGH_HEART_RATE,
    SPEED_SPIKE,
    MILESTONE_HALFWAY,
    MILESTONE_DISTANCE,
    MILESTONE_TIME,
    STEADY_PACE,
    INTERVAL_CHANGE,
    GOAL_REACHED,
    COOLDOWN_HINT,
    WORKOUT_FINISHED,
    MANUAL_PREVIEW
}

data class CoachMessage(
    val type: CoachEventType,
    val text: String,
    val interruptCurrent: Boolean = false
)

sealed interface ModelDownloadState {
    data object NotDownloaded : ModelDownloadState
    data class Paused(val downloadedBytes: Long, val totalBytes: Long) : ModelDownloadState
    data class Downloading(
        val currentFileName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val bytesPerSec: Long
    ) : ModelDownloadState
    data object Verifying : ModelDownloadState
    data class Ready(val totalBytes: Long, val modelLabel: String) : ModelDownloadState
    data class Failed(val reason: String, val resumable: Boolean) : ModelDownloadState
}

sealed interface MusicGenerationState {
    data object Idle : MusicGenerationState
    data object NeedsModel : MusicGenerationState
    data class Generating(val stage: String, val progress: Float) : MusicGenerationState
    data class Ready(val trackName: String, val filePath: String) : MusicGenerationState
    data class Error(val message: String) : MusicGenerationState
}

data class AudioEngineState(
    val musicEnabled: Boolean = true,
    val musicPlaying: Boolean = false,
    val genre: MusicGenre = MusicGenre.ROCK,
    val vocalMelodyEnabled: Boolean = true,
    val musicVolume: Float = 0.72f,
    val currentBpm: Int = 128,
    val hrZone: Int = 2,
    val isDucked: Boolean = false,
    val currentTrackLabel: String = "Рок · Stable Audio 3",
    val currentFeedback: TrackFeedback = TrackFeedback.NONE,
    val coachEnabled: Boolean = true,
    val coachGender: CoachVoiceGender = CoachVoiceGender.FEMALE,
    val coachHrLimitBpm: Int = 160,
    val coachSpeaking: Boolean = false,
    val lastCoachCue: String? = null,
    val nightGenerationOnCharge: Boolean = true,
    val genreScores: Map<MusicGenre, Int> = emptyMap(),
    val vocalLikesBalance: Int = 0,
    val modelState: ModelDownloadState = ModelDownloadState.NotDownloaded,
    val generationState: MusicGenerationState = MusicGenerationState.Idle,
    val engineNotice: String = "Локальная нейросеть Stable Audio 3 Small Music (44.1 кГц стерео, инструментал). Powered by Stability AI."
)
