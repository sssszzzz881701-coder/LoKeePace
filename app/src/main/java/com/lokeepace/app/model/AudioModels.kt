package com.lokeepace.app.model

enum class MusicGenre(
    val title: String,
    val subtitle: String,
    val defaultBpm: Int
) {
    ROCK("Рок", "Драйвовые гитары и плотный ритм", 128),
    HARD_ROCK("Хард-рок", "Мощный перегруз и двойная бочка", 142),
    POP("Поп", "Лёгкий светлый бит и тёплый бас", 122),
    DRUM_AND_BASS("Drum & Bass", "Быстрый брейкбит и глубокий саб-бас", 168)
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

data class AudioEngineState(
    val musicEnabled: Boolean = true,
    val musicPlaying: Boolean = false,
    val genre: MusicGenre = MusicGenre.ROCK,
    val vocalMelodyEnabled: Boolean = true,
    val musicVolume: Float = 0.72f,
    val currentBpm: Int = 128,
    val hrZone: Int = 2,
    val isDucked: Boolean = false,
    val currentTrackLabel: String = "Рок · Адаптивный ритм",
    val currentFeedback: TrackFeedback = TrackFeedback.NONE,
    val coachEnabled: Boolean = true,
    val coachGender: CoachVoiceGender = CoachVoiceGender.FEMALE,
    val coachHrLimitBpm: Int = 160,
    val coachSpeaking: Boolean = false,
    val lastCoachCue: String? = null,
    val nightGenerationOnCharge: Boolean = true,
    val genreScores: Map<MusicGenre, Int> = emptyMap(),
    val vocalLikesBalance: Int = 0
)
