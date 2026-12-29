package com.lokeepace.app.debug

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.lokeepace.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.Locale
import java.util.zip.GZIPOutputStream

object CrashLogger {
    private const val MAX_EVENTS = 200
    private const val MAX_FILES = 15
    private const val MAX_TOTAL_BYTES = 2L * 1024L * 1024L // 2 MB hard cap

    private val eventFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val fileStampFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM_HH-mm-ss_SSS", Locale.US)
    private val exportStampFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM_HH-mm", Locale.US)

    private val ringBuffer = ArrayDeque<String>(MAX_EVENTS)
    private val fileLock = Any()

    @Volatile
    private var logDir: File? = null

    @Volatile
    private var bleDir: File? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installed = false

    @Volatile
    private var latestDiagSnapshotProvider: (() -> String)? = null

    @Volatile
    private var activeBleFile: File? = null

    private fun nowFormatted(): String = LocalDateTime.now().format(eventFormatter)
    private fun fileStamp(): String = LocalDateTime.now().format(fileStampFormatter)
    private fun exportStamp(): String = LocalDateTime.now().format(exportStampFormatter)

    private fun shortVersion(): String =
        BuildConfig.VERSION_NAME.substringBefore(" ").ifBlank { BuildConfig.VERSION_NAME }

    fun setDiagContextProvider(provider: () -> String) {
        latestDiagSnapshotProvider = provider
    }

    fun install(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        val root = appCtx.getExternalFilesDir(null) ?: appCtx.filesDir
        logDir = File(root, "crash_logs").apply { mkdirs() }
        bleDir = File(root, "ble_logs").apply { mkdirs() }
        pruneOldFiles()
        if (installed) return
        installed = true

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeReport("crash", "Uncaught on thread=${thread.name}", throwable) }
            previous?.uncaughtException(thread, throwable)
        }
        event("APP", "CrashLogger активен v${shortVersion()} (code=${BuildConfig.VERSION_CODE})")
    }

    @Synchronized
    fun event(tag: String, message: String) {
        val line = "[${nowFormatted()}] [$tag] $message"
        if (ringBuffer.size >= MAX_EVENTS) ringBuffer.removeFirst()
        ringBuffer.addLast(line)
    }

    fun logError(tag: String, message: String, error: Throwable? = null) {
        val errText = if (error != null) ": ${error.javaClass.simpleName}: ${error.message}" else ""
        event(tag, "$message$errText")
        runCatching { writeReport("error", "[$tag] $message", error) }
    }

    fun logBlePacket(direction: String, uuid: String, hexPayload: String, note: String = "") {
        val dir = bleDir ?: return
        synchronized(fileLock) {
            runCatching {
                val target = activeBleFile ?: File(dir, "${fileStamp()}_v${shortVersion()}_ble.jsonl").also {
                    activeBleFile = it
                }
                if (target.length() > 512L * 1024L) {
                    compressAndRotateBleLocked(target)
                    activeBleFile = File(dir, "${fileStamp()}_v${shortVersion()}_ble.jsonl")
                }
                val active = activeBleFile ?: return@runCatching
                val cleanNote = note.replace("\"", "'")
                val line = "{\"t\":\"${nowFormatted()}\",\"dir\":\"$direction\",\"uuid\":\"$uuid\",\"hex\":\"$hexPayload\",\"note\":\"$cleanNote\"}\n"
                active.appendText(line)
            }
        }
    }

    fun rotateAndCompressBleLog(): File? {
        synchronized(fileLock) {
            val current = activeBleFile ?: return null
            if (!current.exists() || current.length() == 0L) return null
            activeBleFile = null
            return runCatching { compressAndRotateBleLocked(current) }.getOrNull()
        }
    }

    private fun compressAndRotateBleLocked(src: File): File {
        val gz = File(src.parentFile, "${src.name}.gz")
        FileInputStream(src).use { input ->
            GZIPOutputStream(BufferedOutputStream(FileOutputStream(gz))).use { out ->
                input.copyTo(out)
            }
        }
        src.delete()
        pruneOldFiles()
        return gz
    }

    fun listLogs(): List<File> {
        val crash = logDir?.listFiles { f ->
            f.isFile && (f.extension == "log" || f.extension == "gz" || f.extension == "jsonl")
        }?.toList().orEmpty()
        val ble = bleDir?.listFiles { f ->
            f.isFile && (f.extension == "gz" || f.extension == "jsonl")
        }?.toList().orEmpty()
        return (crash + ble).sortedByDescending { it.lastModified() }
    }

    fun readLog(file: File): String = runCatching {
        if (file.extension == "gz") {
            "Сжатый BLE-дамп (${file.length() / 1024} КБ). Нажмите «Сохранить в Download» или «Поделиться»."
        } else {
            file.readText()
        }
    }.getOrDefault("Не удалось прочитать файл")

    fun clearLogs() {
        synchronized(fileLock) {
            activeBleFile = null
            listLogs().forEach { runCatching { it.delete() } }
        }
    }

    suspend fun exportDiagnosticSnapshotAsync(): File? = withContext(Dispatchers.IO) {
        runCatching { writeReport("diag", "Ручной снимок диагностики", null) }.getOrNull()
    }

    fun shareLog(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = if (file.extension == "gz") "application/gzip" else "text/plain"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Отправить ${file.name}")
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            event("SHARE", "Share failed: ${it.message}")
        }
    }

    /**
     * One-tap export into public Download/LoKeePace/ folder via MediaStore.Downloads.
     * Filename format: DD.MM_HH-MM_v0.2.2_<type>.log (or .jsonl.gz)
     */
    fun exportToDownloads(context: Context, file: File): Result<String> = runCatching {
        val typeTag = when {
            file.name.contains("_crash") -> "crash"
            file.name.contains("_error") -> "error"
            file.name.contains("_ble") -> "ble"
            else -> "diag"
        }
        val ext = when {
            file.name.endsWith(".jsonl.gz") -> "jsonl.gz"
            file.name.endsWith(".jsonl") -> "jsonl"
            file.name.endsWith(".gz") -> "gz"
            else -> "log"
        }
        val displayName = "${exportStamp()}_v${shortVersion()}_${typeTag}.$ext"
        val mime = if (ext.endsWith("gz")) "application/gzip" else "text/plain"

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LoKeePace")
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val uri = resolver.insert(collection, values) ?: error("MediaStore вернул null")
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(file).use { input -> input.copyTo(out) }
        } ?: error("Не удалось открыть поток записи")
        "Download/LoKeePace/$displayName"
    }

    private fun readBatterySummary(): String {
        val ctx = appContext ?: return "n/a"
        return runCatching {
            val bm = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val powerSave = pm?.isPowerSaveMode == true
            "${pct}% (PowerSave=$powerSave)"
        }.getOrDefault("n/a")
    }

    private fun writeReport(typeTag: String, summary: String, throwable: Throwable?): File {
        synchronized(fileLock) {
            val dir = logDir ?: error("CrashLogger not installed")
            val sw = StringWriter()
            throwable?.printStackTrace(PrintWriter(sw))
            val eventsSnapshot = synchronized(this) { ringBuffer.joinToString("\n") }
            val extraContext = runCatching { latestDiagSnapshotProvider?.invoke().orEmpty() }.getOrDefault("")

            val content = buildString {
                appendLine("=== LoKeePace ${typeTag.uppercase(Locale.US)} ===")
                appendLine("Time:    ${nowFormatted()}")
                appendLine("Version: ${BuildConfig.VERSION_NAME} (code=${BuildConfig.VERSION_CODE})")
                appendLine("Device:  ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                appendLine("OS:      Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Battery: ${readBatterySummary()}")
                if (extraContext.isNotBlank()) {
                    appendLine("Context: $extraContext")
                }
                appendLine("Summary: $summary")
                if (throwable != null) {
                    appendLine()
                    appendLine("--- Stacktrace ---")
                    appendLine(sw.toString())
                }
                appendLine()
                appendLine("--- Last Events (${MAX_EVENTS} max) ---")
                appendLine(eventsSnapshot)
            }
            val outFile = File(dir, "${fileStamp()}_v${shortVersion()}_${typeTag}.log")
            outFile.writeText(content)
            pruneOldFiles()
            return outFile
        }
    }

    private fun pruneOldFiles() {
        val files = listLogs()
        var total = files.sumOf { it.length() }
        files.forEachIndexed { idx, file ->
            if (idx >= MAX_FILES || total > MAX_TOTAL_BYTES) {
                if (file != activeBleFile) {
                    total -= file.length()
                    runCatching { file.delete() }
                }
            }
        }
    }
}
