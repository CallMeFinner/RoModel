package com.logosforgestudios.romodel.engine.io

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.TimeZone


object CrashLogger {

    private const val TAG = "RoModelCrash"
    private const val MAX_BREADCRUMBS = 80
    private const val MAX_SAVED_LOGS = 20
    const val DOWNLOADS_LOG_NAME = "RoModel-crash-log.txt"
    private const val MAX_DOWNLOADS_LOG_BYTES = 512 * 1024L
    private const val MAX_TRACE_BYTES = 64 * 1024
    private const val EXIT_PREFS = "romodel_crash_logger"
    private const val KEY_LAST_EXIT_TIMESTAMP = "last_exit_timestamp"

    private val breadcrumbs = ArrayDeque<String>(MAX_BREADCRUMBS)
    private val writeLock = Any()
    @Volatile
    private var installed = false
    private var appContext: Context? = null
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    @Synchronized
    fun install(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (installed) return
        installed = true

        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrashFile(
                    context = ctx,
                    title = "UNCAUGHT EXCEPTION on thread '${thread.name}'",
                    throwable = throwable,
                    extraDetails = null
                )
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to save crash log", e)
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
        log("CrashLogger installed")
        runCatching { recordPreviousExit(ctx) }
            .onFailure { Log.e(TAG, "Failed to record previous exit", it) }
    }

    fun downloadsLogPathLabel(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Download/$DOWNLOADS_LOG_NAME"
        } else {
            "Android/data/<package>/files/Download/$DOWNLOADS_LOG_NAME"
        }

    private fun recordPreviousExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val info = am.getHistoricalProcessExitReasons(context.packageName, 0, 1).firstOrNull() ?: return
        val prefs = context.getSharedPreferences(EXIT_PREFS, Context.MODE_PRIVATE)
        if (info.timestamp <= prefs.getLong(KEY_LAST_EXIT_TIMESTAMP, 0L)) return
        prefs.edit().putLong(KEY_LAST_EXIT_TIMESTAMP, info.timestamp).commit()
        val trace = runCatching {
            info.traceInputStream?.use { input ->
                val buffer = ByteArray(MAX_TRACE_BYTES)
                var total = 0
                while (total < buffer.size) {
                    val read = input.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                val bytes = buffer.copyOf(total)
                if (bytes.isNotEmpty()) CrashLogFormat.summarizeExitTrace(bytes) else null
            }
        }.getOrNull()
        val details = buildString {
            appendLine("Previous process exit (ApplicationExitInfo)")
            appendLine("Exit time   : ${CrashLogFormat.formatTimestamp(info.timestamp)}")
            appendLine("Reason      : ${CrashLogFormat.exitReasonName(info.reason)} (${info.reason})")
            appendLine("Status      : ${info.status}")
            appendLine("Importance  : ${info.importance}")
            appendLine("Description : ${info.description ?: "(none)"}")
            appendLine("Process     : ${info.processName} pid=${info.pid}")
            if (!trace.isNullOrBlank()) {
                appendLine("--- Exit trace summary (printable strings) ---")
                appendLine(trace)
            }
        }
        writeCrashFile(context, "PREVIOUS PROCESS EXIT", null, details)
    }


    fun log(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        synchronized(breadcrumbs) {
            if (breadcrumbs.size >= MAX_BREADCRUMBS) breadcrumbs.removeFirst()
            breadcrumbs.addLast("[$ts] $message")
        }
    }


    fun recordError(context: Context, title: String, throwable: Throwable? = null, details: String? = null): File? {
        return runCatching {
            writeCrashFile(context.applicationContext, title, throwable, details)
        }.onFailure {
            Log.e(TAG, "Failed to write error log", it)
        }.getOrNull()
    }


    fun recordNativeVulkanCrash(context: Context, reason: String): File? {
        return recordError(
            context = context,
            title = "NATIVE VULKAN DRIVER CRASH DETECTED (Auto-switched to OpenGL ES)",
            throwable = null,
            details = reason
        )
    }

    fun getCrashLogDir(context: Context): File {
        val external = if (Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
            context.getExternalFilesDir("crashlogs")?.takeIf { it.exists() || it.mkdirs() }?.takeIf { it.canWrite() }
        } else {
            null
        }
        val dir = external ?: File(context.filesDir, "crashlogs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listCrashLogs(context: Context): List<File> {
        val dir = getCrashLogDir(context)
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".txt") && f.name != "latest_crash.txt" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun getLatestCrashLog(context: Context): File? {
        val latest = File(getCrashLogDir(context), "latest_crash.txt")
        return if (latest.exists()) latest else null
    }

    fun clearLatestCrash(context: Context) {
        runCatching {
            File(getCrashLogDir(context), "latest_crash.txt").delete()
        }
    }

    private fun writeCrashFile(
        context: Context,
        title: String,
        throwable: Throwable?,
        extraDetails: String?
    ): File {
        val dir = getCrashLogDir(context)
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS", Locale.US).format(Date())
        val reportFile = File(dir, "romodel_crash_$stamp.txt")
        val latestFile = File(dir, "latest_crash.txt")

        val report = buildReport(context, title, throwable, extraDetails)
        synchronized(writeLock) {
            reportFile.writeText(report, Charsets.UTF_8)
            latestFile.writeText(report, Charsets.UTF_8)
            pruneOldLogs(dir)
            runCatching { appendToDownloads(context, report) }
                .onFailure { Log.e(TAG, "Failed to append Downloads crash log", it) }
        }
        Log.e(TAG, "Saved crash report to ${reportFile.absolutePath}")
        return reportFile
    }

    private fun appendToDownloads(context: Context, report: String) {
        val entry = report + "\n"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            var uri: Uri? = null
            var size = 0L
            resolver.query(
                collection,
                arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.SIZE),
                "${MediaStore.Downloads.DISPLAY_NAME} = ?",
                arrayOf(DOWNLOADS_LOG_NAME),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    uri = Uri.withAppendedPath(collection, cursor.getLong(0).toString())
                    size = if (cursor.isNull(1)) 0L else cursor.getLong(1)
                }
            }
            if (uri == null) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, DOWNLOADS_LOG_NAME)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                uri = resolver.insert(collection, values)
                if (uri != null) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(entry.toByteArray(Charsets.UTF_8)) }
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    return
                }
            } else {
                val mode = if (size > MAX_DOWNLOADS_LOG_BYTES) "wt" else "wa"
                val prefix = if (mode == "wt") "[log rotated: previous entries exceeded size cap]\n" else ""
                resolver.openOutputStream(uri, mode)?.use {
                    it.write((prefix + entry).toByteArray(Charsets.UTF_8))
                }
                return
            }
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, DOWNLOADS_LOG_NAME)
        if (file.exists() && file.length() > MAX_DOWNLOADS_LOG_BYTES) {
            file.writeText("[log rotated: previous entries exceeded size cap]\n" + entry, Charsets.UTF_8)
        } else {
            file.appendText(entry, Charsets.UTF_8)
        }
    }

    private fun buildReport(
        context: Context,
        title: String,
        throwable: Throwable?,
        extraDetails: String?
    ): String {
        val sb = StringBuilder(4096)
        val now = CrashLogFormat.formatTimestamp(System.currentTimeMillis())
        val pkgInfo = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val versionName = pkgInfo?.versionName ?: "unknown"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.longVersionCode ?: -1L
        } else {
            @Suppress("DEPRECATION")
            pkgInfo?.versionCode?.toLong() ?: -1L
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val hasVulkan = context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        val hasVulkan11 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x00401000)
        } else false

        sb.appendLine("============================================================")
        sb.appendLine("RoModel Crash Report")
        sb.appendLine("============================================================")
        sb.appendLine("Time        : $now")
        sb.appendLine("Event       : $title")
        sb.appendLine("App Version : $versionName ($versionCode)")
        sb.appendLine("Package     : ${context.packageName}")
        sb.appendLine("Device      : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        sb.appendLine("Hardware    : ${Build.HARDWARE} / Board: ${Build.BOARD}")
        sb.appendLine("Android     : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        sb.appendLine("ABIs        : ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        sb.appendLine("Vulkan HW   : supported=$hasVulkan, v1.1+=$hasVulkan11")
        val renderEngine = runCatching {
            context.getSharedPreferences("romodel_studio_settings", Context.MODE_PRIVATE)
                .getString("renderEngine", null)
        }.getOrNull() ?: "unknown"
        val vulkanPrefs = runCatching {
            context.getSharedPreferences("romodel_vulkan_guard", Context.MODE_PRIVATE)
        }.getOrNull()
        sb.appendLine("RenderEngine: $renderEngine")
        sb.appendLine(
            "VulkanGuard : blacklisted=${vulkanPrefs?.getBoolean("vulkan_blacklisted", false)}," +
                " initInProgress=${vulkanPrefs?.getBoolean("vulkan_init_in_progress", false)}," +
                " strikes=${vulkanPrefs?.getInt("vulkan_consecutive_crashes", 0)}"
        )
        if (memInfo.totalMem > 0) {
            val availMb = memInfo.availMem / (1024 * 1024)
            val totalMb = memInfo.totalMem / (1024 * 1024)
            sb.appendLine("RAM         : ${availMb}MB free / ${totalMb}MB total (lowMemory=${memInfo.lowMemory})")
        }
        sb.appendLine()

        if (!extraDetails.isNullOrBlank()) {
            sb.appendLine("--- Details ---")
            sb.appendLine(CrashLogFormat.redact(extraDetails))
            sb.appendLine()
        }

        if (throwable != null) {
            sb.appendLine("--- Stack Trace ---")
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            sb.appendLine(CrashLogFormat.redact(sw.toString()))
        }

        sb.appendLine("--- Recent Breadcrumbs ---")
        val crumbs = synchronized(breadcrumbs) { breadcrumbs.toList() }
        if (crumbs.isEmpty()) {
            sb.appendLine("(none)")
        } else {
            crumbs.forEach { sb.appendLine(CrashLogFormat.redact(it)) }
        }
        sb.appendLine("============================================================")
        return sb.toString()
    }

    private fun pruneOldLogs(dir: File) {
        val logs = dir.listFiles { f -> f.isFile && f.name.startsWith("romodel_crash_") && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (logs.size > MAX_SAVED_LOGS) {
            logs.drop(MAX_SAVED_LOGS).forEach { runCatching { it.delete() } }
        }
    }
}

object CrashLogFormat {

    private val bearerPattern = Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+")
    private val apiKeyPattern = Regex("sk-[A-Za-z0-9_-]{8,}")
    private val secretParamPattern = Regex("(?i)(token|session|code|key|password|secret)=[^&\\s]+")

    fun redact(text: String): String = text
        .replace(bearerPattern, "Bearer [redacted]")
        .replace(apiKeyPattern, "sk-[redacted]")
        .replace(secretParamPattern) { "${it.groupValues[1]}=[redacted]" }

    fun formatTimestamp(epochMillis: Long): String {
        val manila = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Manila")
        }
        val utc = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = Date(epochMillis)
        return "${manila.format(date)} / ${utc.format(date)}"
    }

    fun summarizeExitTrace(bytes: ByteArray): String {
        val strings = ArrayList<String>()
        val current = StringBuilder()
        fun flush() {
            if (current.length >= 4) strings.add(current.toString())
            current.setLength(0)
        }
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126) current.append(c.toChar()) else flush()
        }
        flush()
        val keywords = listOf(
            "SIGSEGV", "SIGABRT", "SIGBUS", "SEGV_", "null pointer", "FEngine", "JobSystem",
            "vkCmd", "vulkan.adreno", "libfilament", "RenderThread", "fault", "Abort message"
        )
        val picked = LinkedHashSet<String>()
        for (value in strings) {
            val trimmed = value.trim()
            if (trimmed.length < 4) continue
            if (keywords.any { trimmed.contains(it) }) picked.add(trimmed.take(240))
            if (picked.size >= 40) break
        }
        if (picked.isEmpty()) {
            for (value in strings) {
                val trimmed = value.trim()
                if (trimmed.length >= 8 && trimmed.any { it.isLetter() }) picked.add(trimmed.take(240))
                if (picked.size >= 20) break
            }
        }
        return if (picked.isEmpty()) "(no printable trace strings)" else picked.joinToString("\n")
    }

    fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_UNKNOWN -> "UNKNOWN"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "PACKAGE_STATE_CHANGE"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
        else -> "REASON_$reason"
    }
}
