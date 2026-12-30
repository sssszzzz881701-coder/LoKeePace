package com.lokeepace.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.lokeepace.app.data.AppPreferences
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.AudioEngineState
import com.lokeepace.app.model.CoachEventType
import com.lokeepace.app.model.CoachMessage
import com.lokeepace.app.model.CoachVoiceGender
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.ModelDownloadState
import com.lokeepace.app.model.MusicGenerationState
import com.lokeepace.app.model.MusicGenre
import com.lokeepace.app.model.TrackFeedback
import com.lokeepace.app.model.WorkoutGoal
import com.lokeepace.app.model.WorkoutPhase
import com.lokeepace.app.model.WorkoutState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Управляет плавным приглушением музыки (Audio Ducking) на Android 14–17:
 * приглушает как встроенный StableAudio3Engine (1.0 -> 0.24),
 * так и сторонние плееры через AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK.
 */
class AudioDuckingController(
    context: Context,
    private val onDuckChanged: (Boolean) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val coachAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(coachAudioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    onDuckChanged(false)
                }
            }
            .build()

    @Synchronized
    fun requestDuckFocus(): Boolean {
        val granted = runCatching {
            audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(false)
        if (granted) {
            onDuckChanged(true)
        }
        return granted
    }

    @Synchronized
    fun abandonDuckFocus() {
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        onDuckChanged(false)
    }
}

/**
 * Голосовой движок на встроенном Android TextToSpeech (ru-RU, мягкий женский / мужской профиль).
 * Гарантирует освобождение AudioFocus в onDone / onError / onStop и по таймауту 15 сек.
 */
class CoachVoiceEngine(
    private val context: Context,
    private val ducking: AudioDuckingController,
    private val onSpeakingChanged: (Boolean, String?) -> Unit
) {
    private val mutex = Mutex()
    private val initMutex = Mutex()
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var activeUtteranceId: String? = null
    @Volatile private var activeDeferred: CompletableDeferred<Unit>? = null
    @Volatile private var currentGender: CoachVoiceGender = CoachVoiceGender.FEMALE

    suspend fun initialize(gender: CoachVoiceGender) = initMutex.withLock {
        currentGender = gender
        if (ready && tts != null) {
            applyGenderProfile(gender)
            return@withLock
        }
        val initDone = CompletableDeferred<Boolean>()
        val engine = withContext(Dispatchers.Main.immediate) {
            runCatching {
                TextToSpeech(context.applicationContext) { status ->
                    initDone.complete(status == TextToSpeech.SUCCESS)
                }
            }.getOrNull()
        } ?: return@withLock

        val ok = withTimeoutOrNull(4_000L) { initDone.await() } ?: false
        if (ok) {
            runCatching {
                engine.language = Locale.forLanguageTag("ru-RU")
                engine.setAudioAttributes(ducking.coachAudioAttributes)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = finish(utteranceId)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = finish(utteranceId)
                    override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId)
                    override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId)
                })
            }
            tts = engine
            ready = true
            applyGenderProfile(gender)
            CrashLogger.event("COACH", "TTS инициализирован (ru-RU, ${gender.name})")
        } else {
            runCatching { engine.shutdown() }
            CrashLogger.event("COACH", "TTS недоступен на устройстве")
        }
    }

    fun applyGenderProfile(gender: CoachVoiceGender) {
        currentGender = gender
        val engine = tts ?: return
        runCatching {
            engine.setPitch(gender.pitch)
            engine.setSpeechRate(gender.speechRate)
            val ruVoices = engine.voices
                ?.filter { it.locale.language.equals("ru", ignoreCase = true) && !it.isNetworkConnectionRequired }
                .orEmpty()
            val chosen = when (gender) {
                CoachVoiceGender.FEMALE -> ruVoices.firstOrNull {
                    val n = it.name.lowercase(Locale.US)
                    n.contains("ruf") || n.contains("female") || n.contains("x-ruc") || n.contains("x-rud")
                } ?: ruVoices.firstOrNull()
                CoachVoiceGender.MALE -> ruVoices.firstOrNull {
                    val n = it.name.lowercase(Locale.US)
                    n.contains("rum") || n.contains("male") || n.contains("x-rue") || n.contains("x-ruf")
                } ?: ruVoices.lastOrNull()
            }
            if (chosen != null) {
                engine.voice = chosen
            }
        }
    }

    suspend fun speak(message: CoachMessage) = withContext(Dispatchers.IO) {
        if (!ready) initialize(currentGender)
        val engine = tts ?: return@withContext

        mutex.withLock {
            if (message.interruptCurrent) {
                activeDeferred?.complete(Unit)
                runCatching { engine.stop() }
            }
            val id = UUID.randomUUID().toString()
            val done = CompletableDeferred<Unit>()
            activeUtteranceId = id
            activeDeferred = done

            ducking.requestDuckFocus()
            onSpeakingChanged(true, message.text)
            try {
                val queueMode = if (message.interruptCurrent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val rc = runCatching { engine.speak(message.text, queueMode, null, id) }.getOrDefault(TextToSpeech.ERROR)
                if (rc == TextToSpeech.SUCCESS) {
                    withTimeoutOrNull(15_000L) { done.await() }
                }
            } finally {
                if (activeUtteranceId == id) {
                    activeUtteranceId = null
                    activeDeferred = null
                }
                onSpeakingChanged(false, message.text)
                ducking.abandonDuckFocus()
            }
        }
    }

    private fun finish(utteranceId: String?) {
        if (utteranceId == null || utteranceId == activeUtteranceId) {
            activeDeferred?.complete(Unit)
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        activeDeferred?.complete(Unit)
        onSpeakingChanged(false, null)
        ducking.abandonDuckFocus()
    }

    fun release() {
        stop()
        ready = false
        runCatching { tts?.shutdown() }
        tts = null
    }
}

/**
 * Движок правил спокойного голосового тренера-наблюдателя.
 * Без медицинских диагнозов — только мягкие общеизвестные советы, защита от спама (cooldowns + удержание 15 с).
 */
class CoachRuleEngine {
    private var lastAnySpokenAtMs: Long = Long.MIN_VALUE
    private val lastEventAtMs = mutableMapOf<CoachEventType, Long>()
    private var prevSafetyTripped = false

    private var highHrSinceMs: Long? = null
    private var steadySinceMs: Long? = null
    private var steadyAnchorSpeed: Double? = null
    private val speedWindow = ArrayDeque<Pair<Long, Double>>()

    private var lastTimeBucket = 0
    private var lastDistBucket = 0
    private var halfwayAnnounced = false

    fun reset() {
        lastAnySpokenAtMs = Long.MIN_VALUE
        lastEventAtMs.clear()
        prevSafetyTripped = false
        highHrSinceMs = null
        steadySinceMs = null
        steadyAnchorSpeed = null
        speedWindow.clear()
        lastTimeBucket = 0
        lastDistBucket = 0
        halfwayAnnounced = false
    }

    fun evaluate(state: WorkoutState, hrLimitBpm: Int, nowMs: Long = System.currentTimeMillis()): CoachMessage? {
        val safety = state.connectionStatus.safetyKeyTripped
        if (safety && !prevSafetyTripped) {
            prevSafetyTripped = true
            return emit(
                nowMs,
                CoachMessage(
                    CoachEventType.SAFETY_KEY_TRIPPED,
                    "Дорожка остановлена. Убедись, что всё в порядке, переведи дыхание и при необходимости отдохни.",
                    interruptCurrent = true
                ),
                bypassGlobal = true
            )
        }
        prevSafetyTripped = safety

        if (state.phase != WorkoutPhase.RUNNING) {
            highHrSinceMs = null
            steadySinceMs = null
            speedWindow.clear()
            return null
        }

        // 1. Высокий пульс (удержание 15 сек + гистерезис 3 уд/мин)
        val hr = state.heartRateBpm
        if (hr > 0) {
            when {
                hr > hrLimitBpm -> {
                    val start = highHrSinceMs ?: nowMs.also { highHrSinceMs = it }
                    if (nowMs - start >= 15_000L) {
                        highHrSinceMs = nowMs
                        emit(
                            nowMs,
                            CoachMessage(
                                CoachEventType.HIGH_HEART_RATE,
                                "Пульс сейчас заметно высокий. Попробуй немного сбавить темп, сделай глубокий вдох и при желании передохни.",
                                interruptCurrent = true
                            )
                        )?.let { return it }
                    }
                }
                hr < hrLimitBpm - 3 -> highHrSinceMs = null
            }
        }

        // 2. Резкий скачок скорости (+2.0 км/ч за 6 сек)
        speedWindow.addLast(nowMs to state.speedKmh)
        while (speedWindow.isNotEmpty() && nowMs - speedWindow.first().first > 6_000L) {
            speedWindow.removeFirst()
        }
        val minRecent = speedWindow.minOfOrNull { it.second } ?: state.speedKmh
        if (state.speedKmh - minRecent >= 2.0) {
            speedWindow.clear()
            emit(
                nowMs,
                CoachMessage(
                    CoachEventType.SPEED_SPIKE,
                    "Скорость заметно выросла. Если чувствуешь, что тяжеловато, чуть убавь темп и выровняй шаг."
                )
            )?.let { return it }
        }

        // 3. Половина цели (по времени тренировки)
        val targetSec = state.targetMinutes * 60L
        if (!halfwayAnnounced && targetSec >= 120L && state.elapsedSeconds >= targetSec / 2L) {
            halfwayAnnounced = true
            emit(
                nowMs,
                CoachMessage(
                    CoachEventType.MILESTONE_HALFWAY,
                    "Половина пути позади. Идёшь спокойно и уверенно — продолжай в комфортном ритме."
                )
            )?.let { return it }
        }

        // 4. Веха по дистанции (каждый 1 км)
        val distBucket = state.distanceKm.toInt()
        if (distBucket > lastDistBucket && distBucket > 0) {
            lastDistBucket = distBucket
            val suffix = when {
                distBucket % 10 == 1 && distBucket % 100 != 11 -> "километр"
                distBucket % 10 in 2..4 && distBucket % 100 !in 12..14 -> "километра"
                else -> "километров"
            }
            emit(
                nowMs,
                CoachMessage(
                    CoachEventType.MILESTONE_DISTANCE,
                    "Пройдено $distBucket $suffix. Отличный спокойный прогресс."
                )
            )?.let { return it }
        }

        // 5. Веха по времени (каждые 5 минут)
        val timeBucket = (state.elapsedSeconds / 300L).toInt()
        if (timeBucket > lastTimeBucket && timeBucket > 0) {
            lastTimeBucket = timeBucket
            emit(
                nowMs,
                CoachMessage(
                    CoachEventType.MILESTONE_TIME,
                    "В пути уже ${timeBucket * 5} минут. Дыши ровно, не забывай пить воду."
                )
            )?.let { return it }
        }

        // 6. Похвала за ровный темп (3 мин)
        val anchor = steadyAnchorSpeed
        if (state.speedKmh >= 1.5 && (hr == 0 || hr <= hrLimitBpm)) {
            if (anchor == null || abs(state.speedKmh - anchor) > 0.35) {
                steadyAnchorSpeed = state.speedKmh
                steadySinceMs = nowMs
            } else if (nowMs - (steadySinceMs ?: nowMs) >= 180_000L) {
                steadySinceMs = nowMs
                return emit(
                    nowMs,
                    CoachMessage(
                        CoachEventType.STEADY_PACE,
                        "Очень ровный и комфортный темп. Так держать."
                    )
                )
            }
        } else {
            steadyAnchorSpeed = null
            steadySinceMs = null
        }

        return null
    }

    private fun emit(nowMs: Long, msg: CoachMessage, bypassGlobal: Boolean = false): CoachMessage? {
        if (!bypassGlobal && nowMs - lastAnySpokenAtMs < 18_000L) return null
        val cooldown = when (msg.type) {
            CoachEventType.SAFETY_KEY_TRIPPED -> 30_000L
            CoachEventType.HIGH_HEART_RATE -> 90_000L
            CoachEventType.SPEED_SPIKE -> 60_000L
            CoachEventType.STEADY_PACE -> 90_000L
            else -> 0L
        }
        val lastAt = lastEventAtMs[msg.type] ?: Long.MIN_VALUE
        if (nowMs - lastAt < cooldown) return null

        lastAnySpokenAtMs = nowMs
        lastEventAtMs[msg.type] = nowMs
        return msg
    }
}

/**
 * Единый координатор «Локальная нейросеть SA3 + Голосовой тренер + Карта вкусов» в WorkoutForegroundService.
 */
class AudioCoachCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = AppPreferences(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val modelManager = ModelDownloadManager(appContext)
    private val musicEngine = StableAudio3Engine(modelManager)
    private val ruleEngine = CoachRuleEngine()

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    private val ducking = AudioDuckingController(appContext) { ducked ->
        musicEngine.setDuckLevel(if (ducked) 0.24f else 1.0f)
        _state.update { it.copy(isDucked = ducked) }
    }

    private val voiceEngine = CoachVoiceEngine(appContext, ducking) { speaking, cue ->
        _state.update {
            it.copy(
                coachSpeaking = speaking,
                lastCoachCue = cue ?: it.lastCoachCue
            )
        }
    }

    init {
        val s = _state.value
        musicEngine.genre = s.genre
        musicEngine.setVocalMelodyEnabled(s.vocalMelodyEnabled)
        musicEngine.setMasterVolume(s.musicVolume)
        musicEngine.setBpm(s.currentBpm.toFloat())
        musicEngine.onStoppedUnexpectedly = {
            _state.update { it.copy(musicPlaying = false) }
        }
        scope.launch { voiceEngine.initialize(s.coachGender) }
        scope.launch {
            modelManager.state.collectLatest { mState ->
                _state.update { cur ->
                    val nextGen = if (mState is ModelDownloadState.Ready && cur.generationState is MusicGenerationState.NeedsModel) {
                        MusicGenerationState.Idle
                    } else {
                        cur.generationState
                    }
                    cur.copy(modelState = mState, generationState = nextGen)
                }
            }
        }
        scope.launch {
            musicEngine.isPlayingFlow.collectLatest { playing ->
                _state.update { it.copy(musicPlaying = playing) }
            }
        }
        scope.launch {
            musicEngine.generationState.collectLatest { gState ->
                _state.update { cur ->
                    val nextLabel = if (gState is MusicGenerationState.Ready) {
                        gState.trackName
                    } else {
                        cur.currentTrackLabel
                    }
                    cur.copy(
                        generationState = gState,
                        musicPlaying = musicEngine.isPlaying(),
                        currentTrackLabel = nextLabel
                    )
                }
            }
        }
    }

    private fun loadInitialState(): AudioEngineState {
        val genre = prefs.getMusicGenre()
        val vocal = prefs.isMusicVocalEnabled()
        return AudioEngineState(
            musicEnabled = prefs.isMusicEnabled(),
            musicPlaying = false,
            genre = genre,
            vocalMelodyEnabled = vocal,
            musicVolume = prefs.getMusicVolume(),
            currentBpm = genre.defaultBpm,
            hrZone = 2,
            currentTrackLabel = buildTrackLabel(genre, vocal),
            coachEnabled = prefs.isCoachEnabled(),
            coachGender = prefs.getCoachVoiceGender(),
            coachHrLimitBpm = prefs.getCoachHrLimitBpm(),
            nightGenerationOnCharge = prefs.isNightMusicGenEnabled(),
            genreScores = prefs.getGenreTasteScores(),
            vocalLikesBalance = prefs.getVocalTasteBalance(),
            modelState = modelManager.state.value,
            generationState = musicEngine.generationState.value,
            engineNotice = musicEngine.engineNotice
        )
    }

    private fun buildTrackLabel(genre: MusicGenre, vocal: Boolean): String {
        val mode = if (vocal) "мелодия" else "инструментал"
        return "${genre.title} · $mode"
    }

    fun startModelDownload(wifiOnly: Boolean = true) {
        modelManager.startDownload(wifiOnly = wifiOnly)
    }

    fun pauseModelDownload() {
        modelManager.pauseDownload()
    }

    fun deleteLocalModel() {
        musicEngine.stop()
        musicEngine.trimMemory()
        modelManager.deleteModels()
        _state.update {
            it.copy(
                musicPlaying = false,
                generationState = MusicGenerationState.NeedsModel
            )
        }
    }

    fun generateFreshTrack() {
        musicEngine.generateFreshTrackNow()
    }

    fun setGenre(genre: MusicGenre) {
        prefs.setMusicGenre(genre)
        musicEngine.genre = genre
        musicEngine.setBpm(genre.defaultBpm.toFloat())
        _state.update {
            it.copy(
                genre = genre,
                currentBpm = genre.defaultBpm,
                currentTrackLabel = buildTrackLabel(genre, it.vocalMelodyEnabled),
                currentFeedback = TrackFeedback.NONE
            )
        }
    }

    fun setVocalMelodyEnabled(enabled: Boolean) {
        prefs.setMusicVocalEnabled(enabled)
        musicEngine.setVocalMelodyEnabled(enabled)
        _state.update {
            it.copy(
                vocalMelodyEnabled = enabled,
                currentTrackLabel = buildTrackLabel(it.genre, enabled),
                currentFeedback = TrackFeedback.NONE
            )
        }
    }

    fun setMusicVolume(volume: Float) {
        val v = volume.coerceIn(0.1f, 1.0f)
        prefs.setMusicVolume(v)
        musicEngine.setMasterVolume(v)
        _state.update { it.copy(musicVolume = v) }
    }

    fun toggleMusicPlay() {
        if (musicEngine.isPlaying()) {
            musicEngine.stop()
            prefs.setMusicEnabled(false)
            _state.update { it.copy(musicEnabled = false, musicPlaying = false) }
        } else {
            prefs.setMusicEnabled(true)
            musicEngine.start()
            _state.update { it.copy(musicEnabled = true, musicPlaying = musicEngine.isPlaying()) }
        }
    }

    fun nextVariation() {
        musicEngine.nextVariation()
        _state.update { it.copy(currentFeedback = TrackFeedback.NONE) }
    }

    fun recordFeedback(feedback: TrackFeedback) {
        val s = _state.value
        val delta = when (feedback) {
            TrackFeedback.LIKED -> 1
            TrackFeedback.DISLIKED -> -1
            TrackFeedback.NONE -> 0
        }
        if (delta != 0) {
            prefs.adjustGenreTaste(s.genre, delta)
            prefs.adjustVocalTaste(if (s.vocalMelodyEnabled) delta else -delta)
        }
        if (feedback == TrackFeedback.DISLIKED) {
            musicEngine.nextVariation()
        }
        _state.update {
            it.copy(
                currentFeedback = feedback,
                genreScores = prefs.getGenreTasteScores(),
                vocalLikesBalance = prefs.getVocalTasteBalance()
            )
        }
    }

    fun toggleCoachEnabled() {
        val next = !_state.value.coachEnabled
        prefs.setCoachEnabled(next)
        if (!next) voiceEngine.stop()
        _state.update { it.copy(coachEnabled = next) }
    }

    fun setCoachGender(gender: CoachVoiceGender) {
        prefs.setCoachVoiceGender(gender)
        voiceEngine.applyGenderProfile(gender)
        _state.update { it.copy(coachGender = gender) }
    }

    fun setCoachHrLimit(bpm: Int) {
        val clamped = bpm.coerceIn(115, 195)
        prefs.setCoachHrLimitBpm(clamped)
        _state.update { it.copy(coachHrLimitBpm = clamped) }
    }

    fun setNightGenerationOnCharge(enabled: Boolean) {
        prefs.setNightMusicGenEnabled(enabled)
        _state.update { it.copy(nightGenerationOnCharge = enabled) }
    }

    fun previewCoachVoice() {
        val s = _state.value
        val text = if (s.coachGender == CoachVoiceGender.FEMALE) {
            "Привет! Я твой голосовой тренер. Когда музыка играет, я мягко её приглушаю и спокойно подсказываю, если стоит сбавить темп или передохнуть."
        } else {
            "Привет. Я твой голосовой тренер. Во время тренировки я буду следить за пульсом и темпом, мягко приглушая музыку, когда нужен совет."
        }
        scope.launch {
            voiceEngine.speak(CoachMessage(CoachEventType.MANUAL_PREVIEW, text, interruptCurrent = true))
        }
    }

    fun onWorkoutStarted(initialSpeedKmh: Double) {
        ruleEngine.reset()
        val s = _state.value
        val bpm = musicEngine.setSpeedKmh(initialSpeedKmh)
        if (s.musicEnabled && modelManager.isReady()) {
            musicEngine.start()
        }
        _state.update {
            it.copy(
                musicPlaying = musicEngine.isPlaying(),
                currentBpm = bpm
            )
        }
    }

    fun onWorkoutTick(workout: WorkoutState) {
        val s = _state.value
        val bpm = musicEngine.setSpeedKmh(workout.speedKmh)
        val zone = MusicTempoMapper.hrToZone(workout.heartRateBpm, s.coachHrLimitBpm)
        musicEngine.setHeartRateZone(zone)
        if (bpm != s.currentBpm || zone != s.hrZone) {
            _state.update { it.copy(currentBpm = bpm, hrZone = zone) }
        }
        if (s.coachEnabled) {
            val cue = ruleEngine.evaluate(workout, s.coachHrLimitBpm)
            if (cue != null) {
                scope.launch { voiceEngine.speak(cue) }
            }
        }
    }

    fun onIntervalChanged(block: IntervalBlock) {
        if (!_state.value.coachEnabled) return
        val speedText = String.format(Locale.forLanguageTag("ru-RU"), "%.1f", block.speedKmh)
        val msg = CoachMessage(
            CoachEventType.INTERVAL_CHANGE,
            "Новый отрезок: ${block.title}. Комфортная скорость $speedText километров в час."
        )
        scope.launch { voiceEngine.speak(msg) }
    }

    fun onGoalReached(goal: WorkoutGoal) {
        if (!_state.value.coachEnabled) return
        val msg = CoachMessage(
            CoachEventType.GOAL_REACHED,
            "Цель по показателю ${goal.type.label} достигнута. Отличная работа, можно плавно переходить к заминке."
        )
        scope.launch { voiceEngine.speak(msg) }
    }

    fun onWorkoutPaused(paused: Boolean) {
        if (paused) {
            musicEngine.stop()
            voiceEngine.stop()
            _state.update { it.copy(musicPlaying = false) }
        } else if (_state.value.musicEnabled && modelManager.isReady()) {
            musicEngine.start()
            _state.update { it.copy(musicPlaying = musicEngine.isPlaying()) }
        }
    }

    fun onWorkoutStopped() {
        musicEngine.stop()
        musicEngine.trimMemory()
        _state.update { it.copy(musicPlaying = false) }
        if (_state.value.coachEnabled) {
            scope.launch {
                voiceEngine.speak(
                    CoachMessage(
                        CoachEventType.WORKOUT_FINISHED,
                        "Тренировка завершена. Отлично поработал — восстанови дыхание и попей воды."
                    )
                )
            }
        }
    }

    fun release() {
        modelManager.pauseDownload()
        musicEngine.release()
        voiceEngine.release()
        scope.cancel()
    }
}
