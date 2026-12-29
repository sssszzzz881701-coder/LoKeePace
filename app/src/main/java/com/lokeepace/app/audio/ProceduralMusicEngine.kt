package com.lokeepace.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.lokeepace.app.model.MusicGenre
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * Компактный самодостаточный процедурный синтезатор демо-музыки для LoKeePace v0.3.0.
 * Чистый Android AudioTrack (mono PCM_16BIT), zero-allocation в аудио-цикле.
 * Меняет BPM без искажения тональности, реагирует на зону пульса и плавно приглушается при речи тренера.
 */
class ProceduralMusicEngine {

    companion object {
        const val DEMO_SYNTH_DISCLAIMER =
            "Демо-синтез на телефоне · реальный вокал подключится через ACE-Step 1.5"

        private const val BLOCK_FRAMES = 512

        // Предвычисленная таблица MIDI -> Гц (0 вызовов pow() в аудио-цикле)
        private val MIDI_HZ = FloatArray(128) { midi ->
            440f * 2f.pow((midi - 69) / 12f)
        }

        private val ROCK_ROOTS = intArrayOf(40, 43, 45, 43)      // E2 G2 A2 G2
        private val HARD_ROOTS = intArrayOf(38, 41, 43, 40)      // D2 F2 G2 E2
        private val POP_ROOTS  = intArrayOf(48, 55, 57, 53)      // C3 G3 A3 F3
        private val DNB_ROOTS  = intArrayOf(41, 41, 44, 43)      // F2 F2 Ab2 G2

        private val LEAD_ROCK = intArrayOf(12, -1, 15, 12, 14, -1, 12, -1, 15, 17, 15, -1, 14, -1, 12, -1)
        private val LEAD_POP  = intArrayOf(12, 16, 19, -1, 16, -1, 14, 12, 14, 17, 21, -1, 19, -1, 16, -1)
        private val LEAD_DNB  = intArrayOf(19, -1, -1, 15, 17, -1, 12, -1, 19, -1, 22, 19, 17, -1, 15, -1)

        private const val KICK_ROCK     = 0b0001_0000_0001_0101
        private const val KICK_ROCK_HI  = 0b0101_0000_0101_0101
        private const val KICK_HARD     = 0b0001_0010_0001_0011
        private const val KICK_HARD_DBL = 0b1111_0111_1111_0111
        private const val KICK_POP      = 0b0001_0001_0001_0001
        private const val KICK_DNB      = 0b0000_0100_0000_0001

        private const val SNARE_STD = 0b0001_0000_0001_0000
        private const val SNARE_DNB = 0b0001_0000_0001_0000
        private const val HH_8TH    = 0b0101_0101_0101_0101
        private const val HH_16TH   = 0b1111_1111_1111_1111

        fun kmhToBpm(speedKmh: Float, genre: MusicGenre): Int {
            if (speedKmh <= 0.4f) return genre.defaultBpm
            val t = ((speedKmh - 2.5f) / 11.5f).coerceIn(0f, 1f)
            val bpm = when (genre) {
                MusicGenre.ROCK          -> 112f + t * 56f
                MusicGenre.HARD_ROCK     -> 124f + t * 54f
                MusicGenre.POP           -> 110f + t * 52f
                MusicGenre.DRUM_AND_BASS -> 158f + t * 18f
            }
            return bpm.toInt()
        }

        fun hrToZone(hrBpm: Int, hrLimit: Int): Int {
            if (hrBpm <= 0) return 2
            val ratio = hrBpm.toFloat() / hrLimit.coerceAtLeast(120).toFloat()
            return when {
                ratio >= 1.00f -> 5
                ratio >= 0.88f -> 4
                ratio >= 0.74f -> 3
                ratio >= 0.60f -> 2
                else -> 1
            }
        }

        private fun midiToHz(midi: Int): Float = MIDI_HZ[midi.coerceIn(0, 127)]

        private fun fastSin(p: Float): Float {
            val x = p * 2f - 1f
            val y = 4f * x * (1f - abs(x))
            return y + 0.225f * (y * abs(y) - y)
        }

        private fun fastTanh(x: Float): Float {
            val u = x.coerceIn(-3f, 3f)
            val u2 = u * u
            return u * (27f + u2) / (27f + 9f * u2)
        }
    }

    @Volatile var genre: MusicGenre = MusicGenre.ROCK
    @Volatile private var targetBpm: Float = 128f
    @Volatile private var targetDuck: Float = 1f
    @Volatile private var vocalEnabled: Boolean = true
    @Volatile private var hrZone: Int = 2
    @Volatile private var overloadDropEnabled: Boolean = true
    @Volatile private var masterGain: Float = 0.72f
    @Volatile private var patternSeedOffset: Int = 0
    @Volatile private var running: Boolean = false
    var onStoppedUnexpectedly: (() -> Unit)? = null

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun setBpm(bpm: Float) {
        targetBpm = bpm.coerceIn(75f, 200f)
    }

    fun setSpeedKmh(speedKmh: Float): Int {
        val bpm = kmhToBpm(speedKmh, genre)
        targetBpm = bpm.toFloat()
        return bpm
    }

    fun setDuckLevel(level: Float) {
        targetDuck = level.coerceIn(0.05f, 1f)
    }

    fun setVocalMelodyEnabled(enabled: Boolean) {
        vocalEnabled = enabled
    }

    fun setHeartRateZone(zone: Int) {
        hrZone = zone.coerceIn(1, 5)
    }

    fun setMasterVolume(volume: Float) {
        masterGain = volume.coerceIn(0f, 1f)
    }

    fun nextVariation() {
        patternSeedOffset = (patternSeedOffset + 1) and 3
    }

    fun isPlaying(): Boolean = running

    @Synchronized
    fun start() {
        if (running) return
        val nativeSr = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
        val sampleRate = if (nativeSr in 22050..96000) nativeSr else 44100
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BLOCK_FRAMES * 2)
        val bufBytes = (minBytes * 4).coerceAtLeast(BLOCK_FRAMES * 2 * 4)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return
        }

        audioTrack = track
        running = true
        runCatching { track.play() }

        audioThread = Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            renderLoop(track, sampleRate)
        }, "LoKeePace-Synth").also { it.start() }
    }

    @Synchronized
    fun stop() {
        running = false
        val t = audioThread
        audioThread = null
        if (t != null && t !== Thread.currentThread()) {
            try {
                t.join(500)
            } catch (_: InterruptedException) {
            }
        }
        val track = audioTrack
        audioTrack = null
        if (track != null) {
            runCatching {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            }
            runCatching { track.release() }
        }
    }

    fun release() {
        stop()
    }

    private fun renderLoop(track: AudioTrack, sr: Int) {
        val invSr = 1f / sr
        val pcm = ShortArray(BLOCK_FRAMES)

        val duckDown = 1f - exp(-invSr / 0.025f)
        val duckUp = 1f - exp(-invSr / 0.220f)
        val bpmSmoothAlpha = 1f - exp(-invSr / 0.080f)
        val vocalAlpha = 1f - exp(-invSr / 0.050f)

        val kickAmpDec = exp(-invSr / 0.120f)
        val kickPitDec = exp(-invSr / 0.028f)
        val snrBodyDec = exp(-invSr / 0.055f)
        val snrNoisDec = exp(-invSr / 0.095f)
        val hhDec = exp(-invSr / 0.022f)
        val bassDec = exp(-invSr / 0.180f)
        val leadDec = exp(-invSr / 0.240f)

        var smoothBpm = targetBpm
        var smoothDuck = targetDuck
        var smoothVocal = if (vocalEnabled) 1f else 0f
        var stepPhase = 0f
        var stepIdx = 0
        var barIdx = 0

        var kickPhase = 0f; var kickFreq = 50f; var kickEnv = 0f
        var snrPhase = 0f; var snrBodyEnv = 0f; var snrNoisEnv = 0f
        var hhEnv = 0f
        var bassPhase = 0f; var bassFreq = 82.4f; var bassEnv = 0f
        var ch1Phase = 0f; var ch2Phase = 0f; var ch3Phase = 0f
        var ch1Freq = 164.8f; var ch2Freq = 246.9f; var ch3Freq = 329.6f
        var leadPhase = 0f; var leadFreq = 329.6f; var leadEnv = 0f; var vibPhase = 0f
        var prevNoise = 0f; var lpfBass = 0f; var lpfCh = 0f; var lpfLeadFast = 0f; var lpfLeadSlow = 0f
        var rng = 0x12345678

        while (running) {
            val g = genre
            val z = hrZone
            val dropMode = overloadDropEnabled && z == 5
            val tgtBpm = targetBpm
            val tgtDuck = targetDuck
            val tgtVocal = if (vocalEnabled && !dropMode) 1f else 0f
            val gain = masterGain
            val seedShift = patternSeedOffset

            val roots = when (g) {
                MusicGenre.ROCK          -> ROCK_ROOTS
                MusicGenre.HARD_ROCK     -> HARD_ROOTS
                MusicGenre.POP           -> POP_ROOTS
                MusicGenre.DRUM_AND_BASS -> DNB_ROOTS
            }
            val drive = when (g) {
                MusicGenre.ROCK          -> 2.1f
                MusicGenre.HARD_ROCK     -> if (dropMode) 1.4f else 3.4f
                MusicGenre.POP           -> 1.0f
                MusicGenre.DRUM_AND_BASS -> 1.4f
            }
            val chCutoff = when {
                dropMode                      -> 0.045f
                g == MusicGenre.DRUM_AND_BASS -> 0.065f
                g == MusicGenre.POP           -> if (z >= 4) 0.24f else 0.16f
                g == MusicGenre.HARD_ROCK     -> if (z >= 4) 0.34f else 0.26f
                else                          -> if (z >= 4) 0.28f else 0.20f
            }

            for (i in 0 until BLOCK_FRAMES) {
                smoothBpm += (tgtBpm - smoothBpm) * bpmSmoothAlpha
                smoothDuck += (tgtDuck - smoothDuck) * (if (tgtDuck < smoothDuck) duckDown else duckUp)
                smoothVocal += (tgtVocal - smoothVocal) * vocalAlpha

                stepPhase += (smoothBpm / 60f) * 4f * invSr
                if (stepPhase >= 1f) {
                    stepPhase -= 1f
                    val bit = 1 shl stepIdx
                    val root = roots[(barIdx + seedShift) and 3] + if (seedShift >= 2) 2 else 0

                    val kickMask = when (g) {
                        MusicGenre.ROCK          -> if (z >= 4) KICK_ROCK_HI else KICK_ROCK
                        MusicGenre.HARD_ROCK     -> if (z >= 4 && !dropMode) KICK_HARD_DBL else KICK_HARD
                        MusicGenre.POP           -> KICK_POP
                        MusicGenre.DRUM_AND_BASS -> KICK_DNB
                    }
                    if ((kickMask and bit) != 0) {
                        kickPhase = 0f
                        kickFreq = if (g == MusicGenre.HARD_ROCK) 172f else 142f
                        kickEnv = 1f
                    }

                    val snareMask = if (g == MusicGenre.DRUM_AND_BASS) SNARE_DNB else SNARE_STD
                    if (!dropMode && z >= 2 && (snareMask and bit) != 0) {
                        snrPhase = 0f
                        snrBodyEnv = if (g == MusicGenre.HARD_ROCK) 0.95f else 0.68f
                        snrNoisEnv = if (g == MusicGenre.HARD_ROCK) 0.95f else 0.75f
                    }

                    val hhMask = if (z >= 4 || g == MusicGenre.DRUM_AND_BASS) HH_16TH else HH_8TH
                    if (!dropMode && z >= 2 && (hhMask and bit) != 0) {
                        hhEnv = if ((stepIdx and 1) == 0) 0.45f else 0.22f
                    }

                    val triggerBass = when (g) {
                        MusicGenre.ROCK, MusicGenre.HARD_ROCK -> (stepIdx and 1) == 0
                        MusicGenre.POP -> stepIdx % 4 == 0 || stepIdx == 14
                        MusicGenre.DRUM_AND_BASS -> stepIdx == 0 || stepIdx == 6 || stepIdx == 10
                    }
                    if (triggerBass) {
                        val octShift = if (g == MusicGenre.ROCK && (stepIdx == 6 || stepIdx == 14)) 12 else 0
                        bassFreq = midiToHz(root + octShift - if (g == MusicGenre.DRUM_AND_BASS) 12 else 0)
                        bassEnv = 1f
                    }
                    ch1Freq = midiToHz(root + 12)
                    ch2Freq = midiToHz(root + (if (g == MusicGenre.POP) 16 else 19))
                    ch3Freq = midiToHz(root + (if (g == MusicGenre.POP) 19 else 24))

                    val leadPattern = when (g) {
                        MusicGenre.POP -> LEAD_POP
                        MusicGenre.DRUM_AND_BASS -> LEAD_DNB
                        else -> LEAD_ROCK
                    }
                    val interval = leadPattern[(stepIdx + seedShift * 2) and 15]
                    if (interval >= 0) {
                        leadFreq = midiToHz(root + interval)
                        leadEnv = 1f
                    }

                    stepIdx = (stepIdx + 1) and 15
                    if (stepIdx == 0) barIdx = (barIdx + 1) and 3
                }

                var r = rng
                r = r xor (r shl 13); r = r xor (r ushr 17); r = r xor (r shl 5)
                rng = r
                val noise = (r ushr 8) * (1f / 8388608f) - 1f
                val hpNoise = (noise - prevNoise) * 0.5f
                prevNoise = noise

                kickFreq = 48f + (kickFreq - 48f) * kickPitDec
                kickPhase += kickFreq * invSr; if (kickPhase >= 1f) kickPhase -= 1f
                val kick = fastSin(kickPhase) * kickEnv
                kickEnv *= kickAmpDec

                snrPhase += 190f * invSr; if (snrPhase >= 1f) snrPhase -= 1f
                val snare = fastSin(snrPhase) * snrBodyEnv * 0.5f + hpNoise * snrNoisEnv * 0.55f
                snrBodyEnv *= snrBodyDec; snrNoisEnv *= snrNoisDec

                val hh = hpNoise * hhEnv * 0.22f
                hhEnv *= hhDec

                bassPhase += bassFreq * invSr; if (bassPhase >= 1f) bassPhase -= 1f
                val rawBass = if (g == MusicGenre.DRUM_AND_BASS || dropMode) {
                    fastSin(bassPhase) * 0.85f + fastSin((bassPhase * 2f) % 1f) * 0.15f
                } else {
                    (bassPhase * 2f - 1f) * 0.55f + fastSin(bassPhase) * 0.45f
                }
                lpfBass += (rawBass - lpfBass) * 0.14f
                val bass = lpfBass * bassEnv * (if (dropMode) 0.55f else 0.46f)
                bassEnv *= bassDec

                ch1Phase += ch1Freq * invSr; if (ch1Phase >= 1f) ch1Phase -= 1f
                ch2Phase += ch2Freq * invSr; if (ch2Phase >= 1f) ch2Phase -= 1f
                ch3Phase += ch3Freq * invSr; if (ch3Phase >= 1f) ch3Phase -= 1f
                val rawCh = (ch1Phase * 2f - 1f + ch2Phase * 2f - 1f + ch3Phase * 2f - 1f) * 0.22f
                lpfCh += (rawCh - lpfCh) * chCutoff
                val chords = fastTanh(lpfCh * drive) * (if (g == MusicGenre.HARD_ROCK) 0.38f else 0.28f)

                vibPhase += 5.5f * invSr; if (vibPhase >= 1f) vibPhase -= 1f
                val vib = 1f + 0.004f * fastSin(vibPhase)
                leadPhase += leadFreq * vib * invSr; if (leadPhase >= 1f) leadPhase -= 1f
                val tri = 1f - 4f * abs(leadPhase - 0.5f)
                val rawLead = (tri * 0.7f + (leadPhase * 2f - 1f) * 0.3f) * leadEnv
                lpfLeadFast += (rawLead - lpfLeadFast) * 0.22f
                lpfLeadSlow += (rawLead - lpfLeadSlow) * 0.045f
                val lead = (lpfLeadFast - lpfLeadSlow) * 0.52f * smoothVocal
                leadEnv *= leadDec

                val mix = (kick * 0.72f + snare * 0.50f + hh + bass + chords + lead) * gain * smoothDuck
                pcm[i] = (fastTanh(mix) * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }

            val written = runCatching {
                track.write(pcm, 0, BLOCK_FRAMES, AudioTrack.WRITE_BLOCKING)
            }.getOrDefault(-1)
            if (written == AudioTrack.ERROR_DEAD_OBJECT || written < 0) {
                running = false
                onStoppedUnexpectedly?.invoke()
                break
            }
        }
    }
}
