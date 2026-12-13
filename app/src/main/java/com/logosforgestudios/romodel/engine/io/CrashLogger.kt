package com.logosforgestudios.romodel.engine.io

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Global crash logger for RoModel.
 *
 * Captures uncaught Kotlin/Java exceptions AND native Vulkan init crash-loop events,
 * writing human-readable `.txt` crash reports to:
 *   Android/data/com.logosforgestudios.romodel/files/crashlogs/romodel_crash_<timestamp>.txt
 * (falling back to internal filesDir/crashlogs if external storage is unavailable),
 * plus a `latest_crash.txt` copy for quick sharing or viewing inside Settings.
 */
object CrashLogger {

    private const val TAG = "RoModelCrash"
    private const val MAX_BREADCRUMBS = 80
    private const val MAX_SAVED_LOGS = 20

    private val breadcrumbs = ArrayDeque<String>(MAX_BREADCRUMBS)
    @Volatile
    private var installed = false
    private var appContext: Context? = null
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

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
    }

    /** Record an in-app breadcrumb (e.g., backend init, keyframe action, file import). */
    fun log(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        synchronized(breadcrumbs) {
            if (breadcrumbs.size >= MAX_BREADCRUMBS) breadcrumbs.removeFirst()
            breadcrumbs.addLast("[$ts] $message")
        }
    }

    /** Manually save a handled error or native crash report to a `.txt` file. */
    fun recordError(context: Context, title: String, throwable: Throwable? = null, details: String? = null): File? {
        return runCatching {
            writeCrashFile(context.applicationContext, title, throwable, details)
        }.onFailure {
            Log.e(TAG, "Failed to write error log", it)
        }.getOrNull()
    }

    /** Called by VulkanSafetyGuard when a previous launch crashed natively during Vulkan init. */
    fun recordNativeVulkanCrash(context: Context, reason: String): File? {
        return recordError(
            context = context,
            title = "NATIVE VULKAN DRIVER CRASH DETECTED (Auto-switched to OpenGL ES)",
            throwable = null,
            details = reason
        )
    }

    fun getCrashLogDir(context: Context): File {
        val external = context.getExternalFilesDir("crashlogs")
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
        return if (latest.exists()) latest else listCrashLogs(context).firstOrNull()
    }

    private fun writeCrashFile(
        context: Context,
        title: String,
        throwable: Throwable?,
        extraDetails: String?
    ): File {
        val dir = getCrashLogDir(context)
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val reportFile = File(dir, "romodel_crash_$stamp.txt")
        val latestFile = File(dir, "latest_crash.txt")

        val report = buildReport(context, title, throwable, extraDetails)
        reportFile.writeText(report, Charsets.UTF_8)
        latestFile.writeText(report, Charsets.UTF_8)
        pruneOldLogs(dir)
        Log.e(TAG, "Saved crash report to ${reportFile.absolutePath}")
        return reportFile
    }

    private fun buildReport(
        context: Context,
        title: String,
        throwable: Throwable?,
        extraDetails: String?
    ): String {
        val sb = StringBuilder(4096)
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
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
        if (memInfo.totalMem > 0) {
            val availMb = memInfo.availMem / (1024 * 1024)
            val totalMb = memInfo.totalMem / (1024 * 1024)
            sb.appendLine("RAM         : ${availMb}MB free / ${totalMb}MB total (lowMemory=${memInfo.lowMemory})")
        }
        sb.appendLine()

        if (!extraDetails.isNullOrBlank()) {
            sb.appendLine("--- Details ---")
            sb.appendLine(extraDetails)
            sb.appendLine()
        }

        if (throwable != null) {
            sb.appendLine("--- Stack Trace ---")
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            sb.appendLine(sw.toString())
        }

        sb.appendLine("--- Recent Breadcrumbs ---")
        val crumbs = synchronized(breadcrumbs) { breadcrumbs.toList() }
        if (crumbs.isEmpty()) {
            sb.appendLine("(none)")
        } else {
            crumbs.forEach { sb.appendLine(it) }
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
