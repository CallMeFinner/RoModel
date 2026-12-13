package com.logosforgestudios.romodel.engine.render

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.logosforgestudios.romodel.engine.io.CrashLogger

/**
 * Prevents native Vulkan driver crash loops on Android devices with broken/incomplete
 * Vulkan ICDs (common on older Mali, PowerVR, Exynos, and Android < 10 devices).
 *
 * How it works:
 * 1. Pre-flight check: verifies Android API >= 29 (Android 10) and Vulkan 1.1+ hardware level >= 1.
 * 2. Synchronous crash canary: before calling `Engine.create(Engine.Backend.VULKAN)`,
 *    call [beginVulkanInit]. That synchronously commits a flag to SharedPreferences.
 *    Once the first Filament frame renders cleanly, call [markVulkanHealthy].
 * 3. If the Vulkan driver causes a native SIGSEGV/SIGABRT (which Kotlin try/catch cannot intercept),
 *    the canary remains set on next launch — [shouldAllowVulkan] detects it, logs a `.txt` crash
 *    report via [CrashLogger], blacklists Vulkan for this device, and forces OpenGL ES instead.
 */
object VulkanSafetyGuard {

    private const val TAG = "VulkanSafetyGuard"
    private const val PREFS_NAME = "romodel_vulkan_guard"
    private const val KEY_INIT_IN_PROGRESS = "vulkan_init_in_progress"
    private const val KEY_VULKAN_BLACKLISTED = "vulkan_blacklisted"
    private const val KEY_BLACKLIST_REASON = "vulkan_blacklist_reason"
    private const val KEY_BUILD_FINGERPRINT = "last_os_fingerprint"

    private const val VULKAN_VERSION_1_1 = 0x00401000

    private val KNOWN_UNSTABLE_HARDWARE = listOf(
        "mt65", "mt67", "powervr", "rogue", "mali-t", "mali-4"
    )

    /**
     * Returns true only if Vulkan is safe to attempt on this device.
     * Automatically detects prior native crashes and falls back to OpenGL ES.
     */
    fun shouldAllowVulkan(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // If the user received a system/driver OTA update, give Vulkan a fresh chance
        val savedFingerprint = prefs.getString(KEY_BUILD_FINGERPRINT, null)
        if (savedFingerprint != null && savedFingerprint != Build.FINGERPRINT) {
            prefs.edit()
                .putBoolean(KEY_VULKAN_BLACKLISTED, false)
                .putBoolean(KEY_INIT_IN_PROGRESS, false)
                .putString(KEY_BUILD_FINGERPRINT, Build.FINGERPRINT)
                .commit()
        }

        // Detect unfinished Vulkan init from previous launch => native driver crash!
        if (prefs.getBoolean(KEY_INIT_IN_PROGRESS, false)) {
            val reason = "Previous launch crashed natively during Filament Vulkan initialization on " +
                "${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT}, hw=${Build.HARDWARE})."
            Log.e(TAG, reason)
            prefs.edit()
                .putBoolean(KEY_INIT_IN_PROGRESS, false)
                .putBoolean(KEY_VULKAN_BLACKLISTED, true)
                .putString(KEY_BLACKLIST_REASON, reason)
                .putString(KEY_BUILD_FINGERPRINT, Build.FINGERPRINT)
                .commit()
            CrashLogger.recordNativeVulkanCrash(context, reason)
            return false
        }

        if (prefs.getBoolean(KEY_VULKAN_BLACKLISTED, false)) {
            val reason = prefs.getString(KEY_BLACKLIST_REASON, "Vulkan previously crashed on this device")
            CrashLogger.log("Vulkan skipped (blacklisted): $reason")
            return false
        }

        // Pre-flight OS & hardware capability checks
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            CrashLogger.log("Vulkan skipped: Android API ${Build.VERSION.SDK_INT} < 29 (using OpenGL ES)")
            return false
        }

        val pm = context.packageManager
        val hasLevel1 = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL, 1)
        val hasVulkan11 = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, VULKAN_VERSION_1_1)
        if (!hasLevel1 || !hasVulkan11) {
            CrashLogger.log("Vulkan skipped: hardware level1=$hasLevel1, v1.1+=$hasVulkan11 (using OpenGL ES)")
            return false
        }

        val hwLower = "${Build.HARDWARE} ${Build.BOARD} ${Build.PRODUCT}".lowercase()
        if (KNOWN_UNSTABLE_HARDWARE.any { hwLower.contains(it) }) {
            CrashLogger.log("Vulkan skipped: known unstable mobile GPU/SoC ($hwLower)")
            return false
        }

        return true
    }

    /**
     * MUST be called immediately before `Engine.create(Engine.Backend.VULKAN)`.
     * Uses `.commit()` synchronously so the flag survives an instant native SIGSEGV.
     */
    fun beginVulkanInit(context: Context) {
        CrashLogger.log("Attempting Filament Vulkan Engine.create()")
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INIT_IN_PROGRESS, true)
            .putString(KEY_BUILD_FINGERPRINT, Build.FINGERPRINT)
            .commit()
    }

    /**
     * Call after the first Vulkan frame renders cleanly (or if Vulkan threw a Kotlin exception
     * and fell back to OpenGL ES cleanly).
     */
    fun markVulkanHealthy(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INIT_IN_PROGRESS, false)) {
            prefs.edit().putBoolean(KEY_INIT_IN_PROGRESS, false).apply()
            CrashLogger.log("Filament Vulkan initialized cleanly")
        }
    }

    /** Call if Engine.create(VULKAN) throws a caught Kotlin/JNI exception. */
    fun markVulkanFailed(context: Context, error: Throwable) {
        val reason = "Vulkan Engine.create() threw ${error.javaClass.simpleName}: ${error.message}"
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INIT_IN_PROGRESS, false)
            .putBoolean(KEY_VULKAN_BLACKLISTED, true)
            .putString(KEY_BLACKLIST_REASON, reason)
            .putString(KEY_BUILD_FINGERPRINT, Build.FINGERPRINT)
            .commit()
        CrashLogger.recordError(context, "VULKAN INIT FAILED (Fallback to OpenGL ES)", error, reason)
    }

    fun isVulkanBlacklisted(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_VULKAN_BLACKLISTED, false)

    fun resetVulkanBlacklist(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VULKAN_BLACKLISTED, false)
            .putBoolean(KEY_INIT_IN_PROGRESS, false)
            .remove(KEY_BLACKLIST_REASON)
            .commit()
        CrashLogger.log("Vulkan blacklist manually reset")
    }
}
