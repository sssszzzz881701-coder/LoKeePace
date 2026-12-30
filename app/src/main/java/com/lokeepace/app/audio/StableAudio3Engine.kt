package com.lokeepace.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.MusicGenerationState
import com.lokeepace.app.model.MusicGenre
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Локальный нейросетевой музыкальный движок на базе **Stable Audio 3 Small Music** (Google LiteRT 2.5.0).
 * Полностью заменяет 8-битный процедурный синтез: генерирует студийные 44.1 кГц стерео WAV-треки
 * прямо на телефоне (3 последовательные стадии с плоским профилем памяти ~0.8 ГБ) и воспроизводит их
 * через AudioTrack с плавным приглушением под голос тренера (25 мс вниз / 220 мс вверх).
 *
 * Powered by Stability AI (Stable Audio 3 Community License).
 */
class StableAudio3Engine(
    private val modelManager: ModelDownloadManager
) : LocalMusicEngine {

    override val engineNotice: String =
        "Локальная нейросеть Stable Audio 3 Small Music (44.1 кГц стерео, инструментал). Powered by Stability AI."

    @Volatile override var genre: MusicGenre = MusicGenre.ROCK
    override var onStoppedUnexpectedly: (() -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val genMutex = Mutex()
    private var genJob: Job? = null

    private val _generationState = MutableStateFlow<MusicGenerationState>(MusicGenerationState.Idle)
    val generationState: StateFlow<MusicGenerationState> = _generationState.asStateFlow()

    private val _isPlayingFlow = MutableStateFlow(false)
    val isPlayingFlow: StateFlow<Boolean> = _isPlayingFlow.asStateFlow()

    @Volatile private var targetBpm: Float = 132f
    @Volatile private var hrZone: Int = 2
    @Volatile private var melodicLead: Boolean = true
    @Volatile private var masterVolume: Float = 0.72f
    @Volatile private var targetDuck: Float = 1.0f
    @Volatile private var variationSeed: Int = 1

    @Volatile private var running: Boolean = false
    @Volatile private var currentTrackFile: File? = null
    @Volatile private var nextTrackFile: File? = null
    @Volatile private var tokenizer: SentencePieceBpeTokenizer? = null

    private var audioTrack: AudioTrack? = null
    private var playbackThread: Thread? = null

    override fun setBpm(bpm: Float) {
        targetBpm = bpm.coerceIn(72f, 196f)
    }

    override fun setSpeedKmh(speedKmh: Double): Int {
        val bpm = MusicTempoMapper.kmhToBpm(speedKmh, genre)
        setBpm(bpm.toFloat())
        return bpm
    }

    override fun setDuckLevel(level: Float) {
        targetDuck = level.coerceIn(0.12f, 1.0f)
    }

    override fun setVocalMelodyEnabled(enabled: Boolean) {
        melodicLead = enabled
    }

    override fun setHeartRateZone(zone: Int) {
        hrZone = zone.coerceIn(1, 4)
    }

    override fun setMasterVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
    }

    override fun nextVariation() {
        variationSeed = (variationSeed * 1103515245 + 12345) and 0x7FFFFFFF
        nextTrackFile = null
        if (modelManager.isReady()) {
            triggerGeneration(replaceCurrent = true)
        }
    }

    override fun isPlaying(): Boolean = running

    fun generateFreshTrackNow() {
        if (!modelManager.isReady()) {
            _generationState.value = MusicGenerationState.NeedsModel
            return
        }
        variationSeed = (variationSeed + 1) and 0x7FFFFFFF
        triggerGeneration(replaceCurrent = true)
    }

    @Synchronized
    override fun start() {
        if (running) return
        if (!modelManager.isReady()) {
            _generationState.value = MusicGenerationState.NeedsModel
            return
        }

        // Ищем уже сгенерированный локальный трек для текущего жанра
        val existing = findCachedTrack(genre)
        if (existing != null) {
            currentTrackFile = existing
            startPlaybackThread()
            // Фоново подготовим следующую вариацию, если её нет
            if (nextTrackFile == null) {
                triggerGeneration(replaceCurrent = false)
            }
        } else {
            // Треков этого жанра ещё нет — запускаем локальную генерацию и автостарт по готовности
            triggerGeneration(replaceCurrent = true, autoPlayWhenReady = true)
        }
    }

    @Synchronized
    override fun stop() {
        running = false
        _isPlayingFlow.value = false
        val t = playbackThread
        playbackThread = null
        if (t != null && t !== Thread.currentThread()) {
            runCatching { t.interrupt() }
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

    override fun trimMemory() {
        tokenizer = null
    }

    override fun release() {
        stop()
        genJob?.cancel()
        genJob = null
        tokenizer = null
        scope.cancel()
    }

    private fun findCachedTrack(g: MusicGenre): File? {
        val prefix = "sa3_${g.name.lowercase()}_"
        return modelManager.tracksDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(prefix) && it.name.endsWith(".wav") && it.length() > WAV_HEADER_BYTES + 4096 }
            ?.maxByOrNull { it.lastModified() }
    }

    private fun triggerGeneration(replaceCurrent: Boolean, autoPlayWhenReady: Boolean = false) {
        if (genJob?.isActive == true && !replaceCurrent) return
        if (replaceCurrent) {
            genJob?.cancel()
        }
        val snapGenre = genre
        val snapBpm = targetBpm.toInt()
        val snapZone = hrZone
        val snapMelodic = melodicLead
        val snapSeed = variationSeed

        genJob = scope.launch {
            genMutex.withLock {
                try {
                    if (!modelManager.isReady()) {
                        _generationState.value = MusicGenerationState.NeedsModel
                        return@withLock
                    }
                    val prompt = MusicTempoMapper.buildPrompt(snapGenre, snapBpm, snapZone, snapMelodic, snapSeed)
                    val outFile = File(
                        modelManager.tracksDir,
                        "sa3_${snapGenre.name.lowercase()}_${snapBpm}bpm_${snapSeed % 10000}.wav"
                    )
                    generateTrackWav(
                        prompt = prompt,
                        durationSec = DEFAULT_CLIP_SECONDS,
                        seed = snapSeed.toLong(),
                        outFile = outFile
                    )
                    pruneOldTracks(maxKeep = 12)
                    if (replaceCurrent || currentTrackFile == null) {
                        currentTrackFile = outFile
                    } else {
                        nextTrackFile = outFile
                    }
                    if (autoPlayWhenReady && !running) {
                        startPlaybackThread()
                    }
                    _generationState.value = MusicGenerationState.Ready(
                        trackName = "${snapGenre.title} · $snapBpm BPM",
                        filePath = outFile.absolutePath
                    )
                } catch (_: CancellationException) {
                    _generationState.value = MusicGenerationState.Idle
                } catch (t: Throwable) {
                    CrashLogger.logError("SA3", "Ошибка локальной генерации Stable Audio 3", t)
                    _generationState.value = MusicGenerationState.Error(
                        t.message ?: "Не удалось сгенерировать трек локально"
                    )
                }
            }
        }
    }

    private fun pruneOldTracks(maxKeep: Int) {
        runCatching {
            val files = modelManager.tracksDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".wav") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            if (files.size > maxKeep) {
                files.drop(maxKeep).forEach { f ->
                    if (f != currentTrackFile && f != nextTrackFile) {
                        f.delete()
                    }
                }
            }
        }
    }

    /**
     * Полный 3-стадийный оффлайн-пайплайн Stable Audio 3 Small Music на Google LiteRT 2.5.0:
     * 1) T5Gemma encoder_fp16.tflite -> [1, 256, 768]
     * 2) SA3 Small Music dit_w8a8.tflite (gcond + s416, 8 шагов pingpong rectified flow) -> [1, 256, L]
     * 3) SAME-S dec_w8a8.tflite (s256, тайлинг с TRIM = 16) -> 44.1 кГц стерео WAV на диск.
     */
    private suspend fun generateTrackWav(
        prompt: String,
        durationSec: Float,
        seed: Long,
        outFile: File
    ) {
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val startedMs = System.currentTimeMillis()
        CrashLogger.event("SA3", "Старт генерации (${durationSec.toInt()} с, $threads потоков): $prompt")

        // Stage 0: Токенизация
        _generationState.value = MusicGenerationState.Generating(stage = "Токенизация промпта", progress = 0.05f)
        val tok = tokenizer ?: SentencePieceBpeTokenizer.load(modelManager.tokenizerFile()).also { tokenizer = it }
        val (tokenIds, tokenMaskInt) = tok.encode(prompt, COND_TOKENS)
        val tokenMaskFloat = FloatArray(COND_TOKENS) { tokenMaskInt[it].toFloat() }

        // Stage 1: T5Gemma Encoder (закрываем сразу после получения hidden)
        _generationState.value = MusicGenerationState.Generating(stage = "Кодирование стиля (T5Gemma)", progress = 0.14f)
        val t5Hidden = runT5Encoder(tokenIds, tokenMaskInt, threads)

        // Stage 2: DiT Pingpong Rectified Flow (8 шагов)
        val latentLen = ceil(durationSec.toDouble() * SAMPLE_RATE / SAMPLES_PER_LATENT).toInt().coerceIn(48, 1292)
        val latents = runDitSampler(
            t5Hidden = t5Hidden,
            t5MaskFloat = tokenMaskFloat,
            durationSec = durationSec,
            latentLen = latentLen,
            seed = seed,
            threads = threads
        )

        // Stage 3: SAME-S Decoder с тайлингом TRIM = 16 -> 44.1 kHz Stereo PCM WAV
        _generationState.value = MusicGenerationState.Generating(stage = "Декодирование аудио (44.1 кГц)", progress = 0.86f)
        val tmpWav = File(outFile.parentFile, "${outFile.name}.tmp")
        decodeLatentsToWav(latents, latentLen, threads, tmpWav)
        if (outFile.exists()) outFile.delete()
        if (!tmpWav.renameTo(outFile)) {
            throw IllegalStateException("Не удалось сохранить сгенерированный WAV")
        }

        val elapsedSec = (System.currentTimeMillis() - startedMs) / 1000f
        CrashLogger.event("SA3", "Трек готов за ${"%.1f".format(elapsedSec)} с -> ${outFile.name}")
    }

    private fun buildLiteRtOptions(threads: Int, cacheName: String): CompiledModel.Options {
        val cacheFile = File(modelManager.cacheDir, cacheName)
        return CompiledModel.Options(Accelerator.CPU).apply {
            cpuOptions = CompiledModel.CpuOptions(
                numThreads = threads,
                xnnPackFlags = 0x23,
                xnnPackWeightCachePath = cacheFile.absolutePath
            )
        }
    }

    private fun runT5Encoder(ids: IntArray, mask: IntArray, threads: Int): FloatArray {
        val options = buildLiteRtOptions(threads, "t5gemma_fp16.xnnwc")
        val model = CompiledModel.create(modelManager.encoderFile().absolutePath, options)
        var inputs: List<TensorBuffer> = emptyList()
        var outputs: List<TensorBuffer> = emptyList()
        try {
            inputs = model.createInputBuffers()
            outputs = model.createOutputBuffers()
            inputs[0].writeInt(ids)
            inputs[1].writeInt(mask)
            model.run(inputs, outputs)
            return outputs[0].readFloat()
        } finally {
            inputs.forEach { runCatching { it.close() } }
            outputs.forEach { runCatching { it.close() } }
            runCatching { model.close() }
        }
    }

    private suspend fun runDitSampler(
        t5Hidden: FloatArray,
        t5MaskFloat: FloatArray,
        durationSec: Float,
        latentLen: Int,
        seed: Long,
        threads: Int
    ): FloatArray {
        // Выбираем ближайший ранг с гарантированно уникальными размерами всех 7 входов (пропускаем s192, где 64+192 == 256)
        val rung = SAFE_DIT_RUNGS.firstOrNull { it >= latentLen } ?: 1292
        val sigName = "s$rung"

        val options = buildLiteRtOptions(threads, "sa3_dit_w8a8.xnnwc")
        val model = CompiledModel.create(modelManager.ditFile().absolutePath, options)
        var gcondIn: List<TensorBuffer> = emptyList()
        var gcondOut: List<TensorBuffer> = emptyList()
        var ditIn: List<TensorBuffer> = emptyList()
        var ditOut: List<TensorBuffer> = emptyList()

        try {
            gcondIn = model.createInputBuffers("gcond")
            gcondOut = model.createOutputBuffers("gcond")
            ditIn = model.createInputBuffers(sigName)
            ditOut = model.createOutputBuffers(sigName)

            // Безопасный биндинг 7 входов DiT по точным размерам буферов (не зависит от порядка subgraph-входов)
            val sizeX = LATENT_CHANNELS * rung
            val sizeLocal = (LATENT_CHANNELS + 1) * rung
            val sizeT5Hidden = COND_TOKENS * T5_HIDDEN_DIM
            val sizeAttnMask = MEM_TOKENS + rung

            var idxX = -1
            var idxGc = -1
            var idxT5Hidden = -1
            var idxT5Mask = -1
            var idxSeconds = -1
            var idxLocal = -1
            var idxAttnMask = -1

            val detectedSizes = IntArray(ditIn.size)
            ditIn.forEachIndexed { idx, buf ->
                val sz = runCatching { buf.readFloat().size }.getOrDefault(-1)
                detectedSizes[idx] = sz
                when (sz) {
                    sizeX -> idxX = idx
                    GCOND_DIM -> idxGc = idx
                    sizeT5Hidden -> idxT5Hidden = idx
                    COND_TOKENS -> idxT5Mask = idx
                    1 -> idxSeconds = idx
                    sizeLocal -> idxLocal = idx
                    sizeAttnMask -> idxAttnMask = idx
                }
            }
            CrashLogger.event("SA3", "DiT $sigName inputs=${detectedSizes.joinToString(",")}")
            require(
                idxX >= 0 && idxGc >= 0 && idxT5Hidden >= 0 && idxT5Mask >= 0 &&
                    idxSeconds >= 0 && idxLocal >= 0 && idxAttnMask >= 0
            ) {
                "Неожиданная структура входов DiT для $sigName"
            }

            // Постоянные входы записываем один раз до цикла
            ditIn[idxT5Hidden].writeFloat(t5Hidden)
            ditIn[idxT5Mask].writeFloat(t5MaskFloat)
            ditIn[idxSeconds].writeFloat(floatArrayOf(durationSec))
            ditIn[idxLocal].writeFloat(FloatArray(sizeLocal)) // нули для text-to-audio

            val attnMask = FloatArray(sizeAttnMask) { i ->
                if (i < MEM_TOKENS + latentLen) 0f else -1e9f
            }
            ditIn[idxAttnMask].writeFloat(attnMask)

            // Расписание Pingpong Rectified Flow (anchor = -6.2, end = 2.0, steps = 8)
            val steps = DIT_STEPS
            val sigmas = FloatArray(steps + 1) { i ->
                val u = 1.0 - i.toDouble() / steps.toDouble()
                when {
                    u <= 0.0 -> 0f
                    u >= 1.0 -> 1f
                    else -> {
                        val logSnr = 2.0 - u * (2.0 - (-6.2))
                        (1.0 / (1.0 + exp(logSnr))).toFloat()
                    }
                }
            }
            sigmas[0] = 1f
            sigmas[steps] = 0f

            val rng = Random(seed)
            val x = FloatArray(LATENT_CHANNELS * latentLen) { nextGaussian(rng) }
            val xPadded = FloatArray(sizeX)
            val secArr = floatArrayOf(durationSec)

            for (step in 0 until steps) {
                currentCoroutineContext().ensureActive()
                val progress = 0.20f + (step.toFloat() / steps.toFloat()) * 0.64f
                _generationState.value = MusicGenerationState.Generating(
                    stage = "Синтез музыки (шаг ${step + 1} из $steps)",
                    progress = progress
                )

                val tc = sigmas[step]
                val tn = sigmas[step + 1]

                // Вычисляем adaLN global conditioning через gcond
                gcondIn[0].writeFloat(secArr)
                gcondIn[1].writeFloat(floatArrayOf(tc))
                model.run(gcondIn, gcondOut, "gcond")
                val gc = gcondOut[0].readFloat()

                // Паддинг x [256, L] -> [256, R]
                xPadded.fill(0f)
                for (c in 0 until LATENT_CHANNELS) {
                    System.arraycopy(x, c * latentLen, xPadded, c * rung, latentLen)
                }

                ditIn[idxX].writeFloat(xPadded)
                ditIn[idxGc].writeFloat(gc)
                model.run(ditIn, ditOut, sigName)
                val vPadded = ditOut[0].readFloat()

                // Обновление шага Pingpong Rectified Flow
                val keepStepNoise = step < steps - 1 && tn > 0f
                val oneMinusTn = 1f - tn
                for (c in 0 until LATENT_CHANNELS) {
                    val srcOff = c * rung
                    val dstOff = c * latentLen
                    for (tIdx in 0 until latentLen) {
                        val idx = dstOff + tIdx
                        val v = vPadded[srcOff + tIdx]
                        val denoised = x[idx] - tc * v
                        x[idx] = if (keepStepNoise) {
                            oneMinusTn * denoised + tn * nextGaussian(rng)
                        } else {
                            denoised
                        }
                    }
                }
            }
            return x
        } finally {
            gcondIn.forEach { runCatching { it.close() } }
            gcondOut.forEach { runCatching { it.close() } }
            ditIn.forEach { runCatching { it.close() } }
            ditOut.forEach { runCatching { it.close() } }
            runCatching { model.close() }
        }
    }

    /**
     * Декодирование латентов SAME-S (`dec_w8a8.tflite`) с тайлингом по 256 латентов и перекрытием TRIM = 16.
     * Пишет напрямую 16-bit interleaved stereo PCM 44.1 кГц в WAV-файл.
     */
    private suspend fun decodeLatentsToWav(
        latents: FloatArray,
        latentLen: Int,
        threads: Int,
        outFile: File
    ) {
        val options = buildLiteRtOptions(threads, "same_s_dec_w8a8.xnnwc")
        val model = CompiledModel.create(modelManager.decoderFile().absolutePath, options)
        var decIn: List<TensorBuffer> = emptyList()
        var decOut: List<TensorBuffer> = emptyList()

        try {
            val chunkRung = 256
            val trim = SAME_S_DECODER_TRIM // 16 латентов перекрытия для SAME-S
            val hop = chunkRung - 2 * trim // 224 латента
            val sigName = "s$chunkRung"

            decIn = model.createInputBuffers(sigName)
            decOut = model.createOutputBuffers(sigName)
            val chunkBuf = FloatArray(LATENT_CHANNELS * chunkRung)

            var totalPcmBytes = 0L
            BufferedOutputStream(FileOutputStream(outFile), 64 * 1024).use { bos ->
                // Заглушка WAV-заголовка (44 байта), перезапишем точным размером в конце
                bos.write(ByteArray(WAV_HEADER_BYTES))

                var start = 0
                while (start < latentLen) {
                    val end = (start + chunkRung).coerceAtMost(latentLen)
                    val validLen = end - start

                    // Копируем [256, validLen], хвост заполняем повтором последнего фрейма
                    for (c in 0 until LATENT_CHANNELS) {
                        val srcBase = c * latentLen
                        val dstBase = c * chunkRung
                        System.arraycopy(latents, srcBase + start, chunkBuf, dstBase, validLen)
                        if (validLen < chunkRung) {
                            val lastVal = latents[srcBase + end - 1]
                            for (k in validLen until chunkRung) {
                                chunkBuf[dstBase + k] = lastVal
                            }
                        }
                    }

                    decIn[0].writeFloat(chunkBuf)
                    model.run(decIn, decOut, sigName)
                    val planar = decOut[0].readFloat() // [1, 2, chunkRung * 4096]
                    val samplesPerChannel = chunkRung * SAMPLES_PER_LATENT

                    val keepStartLat = if (start == 0) 0 else trim
                    val keepEndLat = if (end >= latentLen) validLen else (chunkRung - trim)
                    val sFrom = keepStartLat * SAMPLES_PER_LATENT
                    val sTo = (keepEndLat * SAMPLES_PER_LATENT).coerceAtMost(samplesPerChannel)

                    val frameCount = (sTo - sFrom).coerceAtLeast(0)
                    if (frameCount > 0) {
                        val pcmBytes = ByteArray(frameCount * 4)
                        var bp = 0
                        for (s in sFrom until sTo) {
                            val l = (planar[s].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                            val r = (planar[samplesPerChannel + s].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                            pcmBytes[bp++] = (l.toInt() and 0xFF).toByte()
                            pcmBytes[bp++] = ((l.toInt() ushr 8) and 0xFF).toByte()
                            pcmBytes[bp++] = (r.toInt() and 0xFF).toByte()
                            pcmBytes[bp++] = ((r.toInt() ushr 8) and 0xFF).toByte()
                        }
                        bos.write(pcmBytes)
                        totalPcmBytes += pcmBytes.size
                    }

                    if (end >= latentLen) break
                    start += hop
                }
                bos.flush()
            }

            writeWavHeader(outFile, totalPcmBytes, SAMPLE_RATE, channels = 2, bitsPerSample = 16)
        } finally {
            decIn.forEach { runCatching { it.close() } }
            decOut.forEach { runCatching { it.close() } }
            runCatching { model.close() }
        }
    }

    private fun writeWavHeader(file: File, pcmDataBytes: Long, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val header = ByteBuffer.allocate(WAV_HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt((36L + pcmDataBytes).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataBytes.toInt())
        }.array()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    @Synchronized
    private fun startPlaybackThread() {
        if (running) return
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(16_384)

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
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return
        }

        audioTrack = track
        running = true
        _isPlayingFlow.value = true
        runCatching { track.play() }

        playbackThread = Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            playbackLoop(track)
        }, "LoKeePace-SA3-Player").also { it.start() }
    }

    private fun playbackLoop(track: AudioTrack) {
        val invSr = 1f / SAMPLE_RATE.toFloat()
        val duckDown = 1f - exp(-invSr / 0.025f)
        val duckUp = 1f - exp(-invSr / 0.220f)
        var smoothDuck = targetDuck

        val rawBytes = ByteArray(4096) // 1024 стерео-фрейма
        val outShorts = ShortArray(2048)

        while (running) {
            val file = currentTrackFile
            if (file == null || !file.exists() || file.length() <= WAV_HEADER_BYTES) {
                try {
                    Thread.sleep(150)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            try {
                FileInputStream(file).use { fis ->
                    var skipped = 0L
                    while (skipped < WAV_HEADER_BYTES) {
                        val s = fis.skip(WAV_HEADER_BYTES - skipped)
                        if (s <= 0) break
                        skipped += s
                    }
                    val totalPcmFrames = ((file.length() - WAV_HEADER_BYTES) / 4L).coerceAtLeast(1L)
                    var playedFrames = 0L
                    val fadeFrames = (SAMPLE_RATE * 0.35f).toLong() // 350 мс плавный вход/выход

                    while (running) {
                        val read = fis.read(rawBytes)
                        if (read <= 0) break
                        val frames = read / 4
                        val gain = masterVolume

                        for (f in 0 until frames) {
                            val td = targetDuck
                            smoothDuck += (td - smoothDuck) * if (td < smoothDuck) duckDown else duckUp

                            val edgeEnv = when {
                                playedFrames < fadeFrames -> playedFrames.toFloat() / fadeFrames.toFloat()
                                totalPcmFrames - playedFrames < fadeFrames ->
                                    ((totalPcmFrames - playedFrames).coerceAtLeast(0L)).toFloat() / fadeFrames.toFloat()
                                else -> 1f
                            }
                            val scale = gain * smoothDuck * edgeEnv

                            val bi = f * 4
                            val lRaw = ((rawBytes[bi + 1].toInt() shl 8) or (rawBytes[bi].toInt() and 0xFF)).toShort()
                            val rRaw = ((rawBytes[bi + 3].toInt() shl 8) or (rawBytes[bi + 2].toInt() and 0xFF)).toShort()
                            outShorts[f * 2] = (lRaw * scale).toInt().coerceIn(-32768, 32767).toShort()
                            outShorts[f * 2 + 1] = (rRaw * scale).toInt().coerceIn(-32768, 32767).toShort()
                            playedFrames++
                        }

                        val written = runCatching {
                            track.write(outShorts, 0, frames * 2, AudioTrack.WRITE_BLOCKING)
                        }.getOrDefault(-1)

                        if (written == AudioTrack.ERROR_DEAD_OBJECT || written < 0) {
                            running = false
                            _isPlayingFlow.value = false
                onStoppedUnexpectedly?.invoke()
                            return
                        }
                    }
                }

                // Бесшовно переходим к следующему сгенерированному треку и запускаем фоновую генерацию нового
                val upcoming = nextTrackFile
                if (upcoming != null && upcoming.exists()) {
                    currentTrackFile = upcoming
                    nextTrackFile = null
                }
                if (running && modelManager.isReady() && nextTrackFile == null) {
                    variationSeed = (variationSeed + 1) and 0x7FFFFFFF
                    triggerGeneration(replaceCurrent = false)
                }
            } catch (t: Throwable) {
                CrashLogger.logError("SA3", "Ошибка воспроизведения локального WAV", t)
                running = false
                _isPlayingFlow.value = false
                onStoppedUnexpectedly?.invoke()
                break
            }
        }
    }

    private fun nextGaussian(rng: Random): Float {
        var u1 = rng.nextDouble()
        if (u1 < 1e-12) u1 = 1e-12
        val u2 = rng.nextDouble()
        return (sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)).toFloat()
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val SAMPLES_PER_LATENT = 4096
        private const val LATENT_CHANNELS = 256
        private const val COND_TOKENS = 256
        private const val T5_HIDDEN_DIM = 768
        private const val GCOND_DIM = 6144
        private const val MEM_TOKENS = 64
        private const val DIT_STEPS = 8
        private const val SAME_S_DECODER_TRIM = 16
        private const val WAV_HEADER_BYTES = 44
        private const val DEFAULT_CLIP_SECONDS = 30f

        // Ранги без коллизии размеров входов (s192 исключён, т.к. 64+192 == 256 == COND_TOKENS)
        private val SAFE_DIT_RUNGS = intArrayOf(48, 96, 416, 704, 1056, 1292)
    }
}
