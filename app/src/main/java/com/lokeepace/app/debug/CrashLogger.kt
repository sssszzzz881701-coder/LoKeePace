package com.lokeepace.app.debug

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.lokeepace.app.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

object CrashLogger {
    private const val MAX_EVENTS = 50
    private const val MAX_FILES = 15

    private val ringBuffer = ArrayDeque<String>(MAX_EVENTS)

    @Volatile
    private var logDir: File? = null

    @Volatile
    private var installed = false

    private fun nowFormatted(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private fun fileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    fun install(context: Context) {
        val appCtx = context.applicationContext
        logDir = File(appCtx.getExternalFilesDir(null) ?: appCtx.filesDir, "crash_logs").apply { mkdirs() }
        pruneOldFiles()
        if (installed) return
        installed = true

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeReport("FATAL", "Uncaught on thread=${thread.name}", throwable) }
            previous?.uncaughtException(thread, throwable)
        }
        event("APP", "CrashLogger активен (${BuildConfig.VERSION_NAME})")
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
        runCatching { writeReport("ERROR", "[$tag] $message", error) }
    }

    fun listLogs(): List<File> =
        logDir?.listFiles { f -> f.isFile && f.extension == "log" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun readLog(file: File): String = runCatching { file.readText() }.getOrDefault("Не удалось прочитать файл")

    fun clearLogs() {
        listLogs().forEach { runCatching { it.delete() } }
    }

    fun exportDiagnosticSnapshot(): File? = runCatching {
        writeReport("DIAG", "Ручной снимок диагностики", null)
    }.getOrNull()

    fun shareLog(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "LoKeePace Log: ${file.name}")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Отправить лог LoKeePace"))
        }.onFailure {
            event("SHARE", "Share failed: ${it.message}")
        }
    }

    fun exportToDocuments(context: Context, file: File): Result<String> = runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/LoKeePace/logs")
            }
        }
        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
            ?: error("MediaStore вернул null")
        resolver.openOutputStream(uri)?.use { out ->
            out.write(file.readBytes())
        } ?: error("Не удалось открыть поток записи")
        "Documents/LoKeePace/logs/${file.name}"
    }

    private fun writeReport(level: String, summary: String, throwable: Throwable?): File {
        val dir = logDir ?: error("CrashLogger not installed")
        val sw = StringWriter()
        throwable?.printStackTrace(PrintWriter(sw))
        val eventsSnapshot = synchronized(this) { ringBuffer.joinToString("\n") }

        val content = buildString {
            appendLine("=== LoKeePace $level Report ===")
            appendLine("Time:    ${nowFormatted()}")
            appendLine("Version: ${BuildConfig.VERSION_NAME} (code=${BuildConfig.VERSION_CODE})")
            appendLine("Device:  ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("OS:      Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Summary: $summary")
            if (throwable != null) {
                appendLine()
                appendLine("--- Stacktrace ---")
                appendLine(sw.toString())
            }
            appendLine()
            appendLine("--- Last $MAX_EVENTS Events ---")
            appendLine(eventsSnapshot)
        }
        val outFile = File(dir, "lokeepace_${level.lowercase(Locale.US)}_${fileStamp()}.log")
        outFile.writeText(content)
        pruneOldFiles()
        return outFile
    }

    private fun pruneOldFiles() {
        val files = listLogs()
        if (files.size > MAX_FILES) {
            files.drop(MAX_FILES).forEach { runCatching { it.delete() } }
        }
    }
}
