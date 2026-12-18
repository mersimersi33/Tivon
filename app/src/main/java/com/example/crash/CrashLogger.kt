package com.example.crash

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.media3.common.PlaybackException
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CrashLogItem(
    val file: File,
    val fileName: String,
    val timestampMs: Long,
    val sizeBytes: Long,
    val preview: String
)

object CrashLogger {

    private const val LOG_DIR_NAME = "logs"
    private const val DEDUP_WINDOW_MS = 5_000L

    private var defaultHandler: Thread.UncaughtExceptionHandler? = null
    private lateinit var appContext: Context

    private val dedupLock = Any()
    private var lastErrorKey: String? = null
    private var lastErrorTimestampMs: Long = 0L

    fun init(context: Context) {
        appContext = context.applicationContext
        val currentDefault = Thread.getDefaultUncaughtExceptionHandler()
        if (currentDefault !is IpTvExceptionHandler) {
            defaultHandler = currentDefault
            Thread.setDefaultUncaughtExceptionHandler(IpTvExceptionHandler())
        }
    }

    private class IpTvExceptionHandler : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            try {
                writeLog(
                    type = "KRİTİK ÇÖKME (UncaughtException)",
                    threadName = thread.name,
                    throwable = throwable
                )
            } catch (_: Throwable) {
                // Avoid secondary crash inside uncaught handler
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun logPlayerError(
        context: Context,
        message: String,
        throwable: Throwable? = null,
        streamUrl: String? = null,
        errorCode: String? = null
    ) {
        if (!::appContext.isInitialized) {
            appContext = context.applicationContext
        }
        val resolvedUrl = streamUrl?.takeIf { it.isNotBlank() } ?: extractUrlFromMessage(message)
        val resolvedCode = errorCode?.takeIf { it.isNotBlank() }
            ?: (throwable as? PlaybackException)?.errorCodeName
            ?: throwable?.javaClass?.simpleName
            ?: message
        val dedupKey = "${resolvedUrl.orEmpty()}|$resolvedCode"
        val nowMs = System.currentTimeMillis()

        synchronized(dedupLock) {
            if (dedupKey == lastErrorKey && (nowMs - lastErrorTimestampMs) < DEDUP_WINDOW_MS) {
                return
            }
            lastErrorKey = dedupKey
            lastErrorTimestampMs = nowMs
        }

        try {
            writeLog(
                type = "OYNATICI HATASI",
                threadName = Thread.currentThread().name,
                throwable = throwable,
                extraMessage = message
            )
        } catch (e: Exception) {
            Log.e("TivonCrashLogger", "Hata kaydı yazılamadı", e)
        }
    }

    private fun extractUrlFromMessage(message: String): String? {
        val start = message.indexOf('(')
        val end = message.indexOf(')', start + 1)
        if (start >= 0 && end > start + 1) {
            val candidate = message.substring(start + 1, end).trim()
            if (candidate.contains("://")) return candidate
        }
        return null
    }

    private fun writeLog(
        type: String,
        threadName: String,
        throwable: Throwable?,
        extraMessage: String? = null
    ) {
        val dir = getCrashDir(appContext)
        if (!dir.exists()) dir.mkdirs()

        val now = Date()
        val fileFmt = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US)
        val displayFmt = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale("tr", "TR"))
        val logFile = File(dir, "Tivon_Hata_${fileFmt.format(now)}.txt")

        val stackTrace = if (throwable != null) {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            sw.toString()
        } else {
            "Yığın izi (Stack Trace) bulunmuyor."
        }

        val packageInfo = runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }.getOrNull()
        val versionName = packageInfo?.versionName ?: "1.0"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo?.longVersionCode ?: 1L
        } else {
            @Suppress("DEPRECATION")
            (packageInfo?.versionCode ?: 1).toLong()
        }

        val report = buildString {
            appendLine("==========================================")
            appendLine("Uygulama: Tivon")
            appendLine("Sürüm: $versionName ($versionCode)")
            appendLine("Kayıt Türü: $type")
            appendLine("Tarih / Saat: ${displayFmt.format(now)}")
            appendLine("Cihaz Modeli: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android Sürümü: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("İş Parçacığı (Thread): $threadName")
            if (!extraMessage.isNullOrBlank()) {
                appendLine("Detay Mesajı: $extraMessage")
            }
            appendLine("==========================================")
            appendLine()
            appendLine("HATA YIĞINI (STACK TRACE):")
            appendLine(stackTrace)
        }

        logFile.writeText(report, Charsets.UTF_8)
    }

    fun getCrashDir(context: Context): File {
        return context.getExternalFilesDir(LOG_DIR_NAME)
            ?: File(context.filesDir, LOG_DIR_NAME)
    }

    private fun getAllLogDirs(context: Context): List<File> {
        val dirs = LinkedHashSet<File>()
        context.getExternalFilesDir(LOG_DIR_NAME)?.let { dirs.add(it) }
        dirs.add(File(context.filesDir, LOG_DIR_NAME))
        return dirs.toList()
    }

    fun listCrashLogs(context: Context): List<CrashLogItem> {
        return getAllLogDirs(context)
            .filter { it.exists() }
            .flatMap { dir ->
                dir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }?.toList().orEmpty()
            }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val preview = runCatching {
                    file.bufferedReader().useLines { lines ->
                        lines.take(8).joinToString("\n")
                    }
                }.getOrDefault("")
                CrashLogItem(
                    file = file,
                    fileName = file.name,
                    timestampMs = file.lastModified(),
                    sizeBytes = file.length(),
                    preview = preview
                )
            }
    }

    fun readCrashLog(file: File): String {
        return runCatching { file.readText(Charsets.UTF_8) }
            .getOrElse { "Kayıt dosyası okunamadı: ${it.localizedMessage}" }
    }

    fun deleteCrashLog(file: File): Boolean {
        return runCatching { file.delete() }.getOrDefault(false)
    }

    fun clearAllLogs(context: Context) {
        getAllLogDirs(context).forEach { dir ->
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    fun createShareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Tivon Çökme Kaydı - ${file.name}")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
