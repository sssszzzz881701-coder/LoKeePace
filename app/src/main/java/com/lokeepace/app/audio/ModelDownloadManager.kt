package com.lokeepace.app.audio

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.ModelDownloadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ModelFileSpec(
    val id: String,
    val relativePath: String,
    val url: String,
    val expectedBytes: Long
)

/**
 * Менеджер скачивания и хранения локальной нейросети Stable Audio 3 Small Music (1.12 GiB).
 * Сохраняет веса в app-specific хранилище (`getExternalFilesDir("models/sa3-small-music")`),
 * поддерживает докачку HTTP Range с ручной обработкой редиректов HF CDN, проверку Wi-Fi (unmetered)
 * и проверку свободного места StatFs.
 */
class ModelDownloadManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadMutex = Mutex()
    private var downloadJob: Job? = null
    @Volatile private var activeConnection: HttpURLConnection? = null

    private val _state = MutableStateFlow<ModelDownloadState>(ModelDownloadState.NotDownloaded)
    val state: StateFlow<ModelDownloadState> = _state.asStateFlow()

    val modelDir: File by lazy {
        val base = context.getExternalFilesDir("models") ?: File(context.filesDir, "models")
        File(base, "sa3-small-music").apply { mkdirs() }
    }

    val cacheDir: File by lazy {
        File(context.cacheDir, "sa3_xnnpack").apply { mkdirs() }
    }

    val tracksDir: File by lazy {
        val base = context.getExternalFilesDir("generated_tracks") ?: File(context.filesDir, "generated_tracks")
        base.apply { mkdirs() }
    }

    init {
        refreshState()
    }

    fun encoderFile(): File = File(modelDir, "encoder_fp16.tflite")
    fun ditFile(): File = File(modelDir, "dit_w8a8.tflite")
    fun decoderFile(): File = File(modelDir, "dec_w8a8.tflite")
    fun tokenizerFile(): File = File(modelDir, "tokenizer.model")

    fun isReady(): Boolean = FILES.all { spec ->
        val f = File(modelDir, spec.relativePath)
        f.exists() && f.length() == spec.expectedBytes
    }

    fun refreshState() {
        if (downloadJob?.isActive == true) return
        if (isReady()) {
            _state.value = ModelDownloadState.Ready(
                totalBytes = TOTAL_BYTES,
                modelLabel = "Stable Audio 3 Small Music (LiteRT w8a8)"
            )
        } else {
            val existing = computeDownloadedBytes()
            if (existing > 0L) {
                _state.value = ModelDownloadState.Paused(
                    downloadedBytes = existing,
                    totalBytes = TOTAL_BYTES
                )
            } else {
                _state.value = ModelDownloadState.NotDownloaded
            }
        }
    }

    fun startDownload(wifiOnly: Boolean = true) {
        if (downloadJob?.isActive == true) return
        if (isReady()) {
            refreshState()
            return
        }
        downloadJob = scope.launch {
            downloadMutex.withLock {
                try {
                    if (wifiOnly && !isUnmeteredNetwork()) {
                        _state.value = ModelDownloadState.Failed(
                            reason = "Подключись к Wi-Fi (веса занимают 1.12 ГБ) или повтори позже.",
                            resumable = true
                        )
                        return@withLock
                    }

                    val alreadyHave = computeDownloadedBytes()
                    val needBytes = (TOTAL_BYTES - alreadyHave).coerceAtLeast(0L) + 250L * 1024L * 1024L
                    val availBytes = availableSpaceBytes(modelDir)
                    if (availBytes < needBytes) {
                        val needMb = (needBytes / (1024 * 1024)).toInt()
                        val availMb = (availBytes / (1024 * 1024)).toInt()
                        _state.value = ModelDownloadState.Failed(
                            reason = "Недостаточно памяти: нужно ~$needMb МБ, свободно $availMb МБ.",
                            resumable = true
                        )
                        return@withLock
                    }

                    CrashLogger.event("MODEL", "Старт загрузки Stable Audio 3 Small Music (${TOTAL_BYTES / (1024 * 1024)} МБ)")

                    var completedBeforeCurrent = 0L
                    for (spec in FILES) {
                        currentCoroutineContext().ensureActive()
                        val target = File(modelDir, spec.relativePath)
                        if (target.exists() && target.length() == spec.expectedBytes) {
                            completedBeforeCurrent += spec.expectedBytes
                            continue
                        }

                        val part = File(modelDir, "${spec.relativePath}.part")
                        var partLen = if (part.exists()) part.length() else 0L
                        if (partLen > spec.expectedBytes) {
                            part.delete()
                            partLen = 0L
                        }

                        downloadSingleFile(
                            spec = spec,
                            part = part,
                            target = target,
                            startOffset = partLen,
                            completedBeforeCurrent = completedBeforeCurrent
                        )
                        completedBeforeCurrent += spec.expectedBytes
                    }

                    _state.value = ModelDownloadState.Verifying
                    if (isReady()) {
                        _state.value = ModelDownloadState.Ready(
                            totalBytes = TOTAL_BYTES,
                            modelLabel = "Stable Audio 3 Small Music (LiteRT w8a8)"
                        )
                        CrashLogger.event("MODEL", "Stable Audio 3 Small Music загружена и проверена")
                    } else {
                        _state.value = ModelDownloadState.Failed(
                            reason = "Проверка размеров файлов не прошла. Нажми «Повторить».",
                            resumable = true
                        )
                    }
                } catch (_: CancellationException) {
                    _state.value = ModelDownloadState.Paused(
                        downloadedBytes = computeDownloadedBytes(),
                        totalBytes = TOTAL_BYTES
                    )
                } catch (t: Throwable) {
                    if (downloadJob?.isCancelled == true) {
                        _state.value = ModelDownloadState.Paused(
                            downloadedBytes = computeDownloadedBytes(),
                            totalBytes = TOTAL_BYTES
                        )
                    } else {
                        CrashLogger.logError("MODEL", "Ошибка загрузки весов SA3", t)
                        _state.value = ModelDownloadState.Failed(
                            reason = t.message ?: "Сбой сети при загрузке весов",
                            resumable = true
                        )
                    }
                }
            }
        }
    }

    fun pauseDownload() {
        downloadJob?.cancel()
        downloadJob = null
        runCatching { activeConnection?.disconnect() }
        activeConnection = null
    }

    fun deleteModels() {
        pauseDownload()
        scope.launch {
            downloadMutex.withLock {
                runCatching {
                    modelDir.listFiles()?.forEach { it.delete() }
                    cacheDir.listFiles()?.forEach { it.delete() }
                    tracksDir.listFiles()?.forEach { it.delete() }
                }
                _state.value = ModelDownloadState.NotDownloaded
                CrashLogger.event("MODEL", "Локальные веса Stable Audio 3 и кэш удалены")
            }
        }
    }

    private fun openConnectionWithRedirects(initialUrl: String, offset: Long): Pair<HttpURLConnection, Int> {
        var currentUrl = URL(initialUrl)
        repeat(6) {
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "LoKeePace-Android/0.4.0")
                if (offset > 0L) {
                    setRequestProperty("Range", "bytes=$offset-")
                }
            }
            activeConnection = conn
            val code = conn.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Пустой редирект HTTP $code")
                }
                currentUrl = URL(currentUrl, location)
            } else {
                return conn to code
            }
        }
        throw IllegalStateException("Слишком много редиректов при скачивании весов")
    }

    private suspend fun downloadSingleFile(
        spec: ModelFileSpec,
        part: File,
        target: File,
        startOffset: Long,
        completedBeforeCurrent: Long
    ) {
        var offset = startOffset
        val (conn, code) = openConnectionWithRedirects(spec.url, offset)

        try {
            val append = when (code) {
                HttpURLConnection.HTTP_PARTIAL -> true
                HttpURLConnection.HTTP_OK -> {
                    offset = 0L
                    false
                }
                416 -> {
                    if (part.length() == spec.expectedBytes) {
                        if (target.exists()) target.delete()
                        part.renameTo(target)
                        return
                    }
                    part.delete()
                    throw IllegalStateException("Сервер отклонил Range (416), повтори загрузку.")
                }
                else -> throw IllegalStateException("HTTP $code при скачивании ${spec.relativePath}")
            }

            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var fileBytes = offset
                    var lastEmitMs = 0L
                    var bytesInWindow = 0L
                    var windowStartMs = System.currentTimeMillis()
                    var speedBps = 0L

                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        fileBytes += read
                        bytesInWindow += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 300L) {
                            val dt = (now - windowStartMs).coerceAtLeast(1L)
                            if (dt >= 600L) {
                                speedBps = (bytesInWindow * 1000L) / dt
                                bytesInWindow = 0L
                                windowStartMs = now
                            }
                            _state.value = ModelDownloadState.Downloading(
                                currentFileName = spec.relativePath,
                                downloadedBytes = (completedBeforeCurrent + fileBytes).coerceAtMost(TOTAL_BYTES),
                                totalBytes = TOTAL_BYTES,
                                bytesPerSec = speedBps
                            )
                            lastEmitMs = now
                        }
                    }
                    output.fd.sync()
                }
            }

            if (part.length() != spec.expectedBytes) {
                throw IllegalStateException(
                    "Неполный файл ${spec.relativePath}: ${part.length()} из ${spec.expectedBytes} байт"
                )
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                throw IllegalStateException("Не удалось сохранить ${spec.relativePath}")
            }
        } finally {
            activeConnection = null
            conn.disconnect()
        }
    }

    private fun computeDownloadedBytes(): Long {
        var total = 0L
        for (spec in FILES) {
            val f = File(modelDir, spec.relativePath)
            val part = File(modelDir, "${spec.relativePath}.part")
            total += when {
                f.exists() -> f.length().coerceAtMost(spec.expectedBytes)
                part.exists() -> part.length().coerceAtMost(spec.expectedBytes)
                else -> 0L
            }
        }
        return total
    }

    private fun isUnmeteredNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun availableSpaceBytes(dir: File): Long {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    companion object {
        private const val HF_COMMIT = "30cb2644da54bfa63275d1bc7f1fa67fc718680f"
        private const val HF_BASE = "https://huggingface.co/stabilityai/stable-audio-3-optimized/resolve/$HF_COMMIT"

        val FILES: List<ModelFileSpec> = listOf(
            ModelFileSpec(
                id = "tokenizer",
                relativePath = "tokenizer.model",
                url = "$HF_BASE/tokenizer.model",
                expectedBytes = 4_241_003L
            ),
            ModelFileSpec(
                id = "decoder",
                relativePath = "dec_w8a8.tflite",
                url = "$HF_BASE/tflite/same-s/dec_w8a8.tflite",
                expectedBytes = 94_092_016L
            ),
            ModelFileSpec(
                id = "dit",
                relativePath = "dit_w8a8.tflite",
                url = "$HF_BASE/tflite/sa3-sm-music/dit_w8a8.tflite",
                expectedBytes = 539_350_360L
            ),
            ModelFileSpec(
                id = "encoder",
                relativePath = "encoder_fp16.tflite",
                url = "$HF_BASE/tflite/t5gemma/encoder_fp16.tflite",
                expectedBytes = 563_818_608L
            )
        )

        val TOTAL_BYTES: Long = FILES.sumOf { it.expectedBytes } // 1,201,501,987 (~1.12 GiB)
    }
}
