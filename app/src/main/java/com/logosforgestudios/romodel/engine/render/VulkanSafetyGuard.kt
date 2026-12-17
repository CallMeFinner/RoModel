package com.logosforgestudios.romodel.engine.render

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.logosforgestudios.romodel.engine.io.CrashLogger

object VulkanSafetyGuard {

    private const val TAG = "VulkanSafetyGuard"
    private const val PREFS_NAME = "romodel_vulkan_guard"
    private const val KEY_INIT_IN_PROGRESS = "vulkan_init_in_progress"
    private const val KEY_VULKAN_BLACKLISTED = "vulkan_blacklisted"
    private const val KEY_BLACKLIST_REASON = "vulkan_blacklist_reason"
    private const val KEY_BUILD_FINGERPRINT = "last_os_fingerprint"
    private const val KEY_CONSECUTIVE_CRASHES = "vulkan_consecutive_crashes"

    private const val VULKAN_VERSION_1_1 = 0x00401000
    const val BLACKLIST_CRASH_THRESHOLD = 2
    const val HEALTHY_FRAME_COUNT = 90

    private val KNOWN_UNSTABLE_HARDWARE = listOf(
        "mt65", "mt67", "powervr", "rogue", "mali-t", "mali-4"
    )

    private val ADRENO_6XX_BOARDS = listOf(
        "bengal", "khaje", "holi", "blair", "sm4250", "sm4350", "sm4375",
        "sm4450", "sm6115", "sm6125", "sm6150", "sm6225", "sm6250",
        "sm6350", "sm6375", "sm7125", "sm7150", "sm7225", "sm7250",
        "sm7325", "sm7450"
    )

    fun isAdreno6xxClass(
        hardware: String?,
        board: String?,
        product: String?,
        socModel: String?,
        device: String?
    ): Boolean {
        val identity = listOf(hardware, board, product, socModel, device)
            .joinToString(" ") { it.orEmpty() }
            .lowercase()
        if (identity.contains("adreno") && Regex("""adreno\D{0,8}6\d{2}""").containsMatchIn(identity)) {
            return true
        }
        return ADRENO_6XX_BOARDS.any { identity.contains(it) }
    }

    fun isVulkanSafeModeDevice(): Boolean = isAdreno6xxClass(
        hardware = Build.HARDWARE,
        board = Build.BOARD,
        product = Build.PRODUCT,
        socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else null,
        device = Build.DEVICE
    )

    fun crashBlacklistThreshold(safeModeClass: Boolean): Int =
        if (safeModeClass) 1 else BLACKLIST_CRASH_THRESHOLD

    fun shouldBlacklistForCrashCount(consecutiveCrashes: Int): Boolean =
        consecutiveCrashes >= BLACKLIST_CRASH_THRESHOLD

    fun shouldBlacklistForCrashCount(consecutiveCrashes: Int, safeModeClass: Boolean): Boolean =
        consecutiveCrashes >= crashBlacklistThreshold(safeModeClass)

    fun shouldBlacklistForSwapChainFailure(presentedFrames: Int): Boolean =
        presentedFrames < HEALTHY_FRAME_COUNT

    fun shouldAllowVulkan(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val savedFingerprint = prefs.getString(KEY_BUILD_FINGERPRINT, null)
        if (savedFingerprint != null && savedFingerprint != Build.FINGERPRINT) {
            prefs.edit()
                .putBoolean(KEY_VULKAN_BLACKLISTED, false)
                .putBoolean(KEY_INIT_IN_PROGRESS, false)
                .putInt(KEY_CONSECUTIVE_CRASHES, 0)
                .putString(KEY_BUILD_FINGERPRINT, Build.FINGERPRINT)
                .commit()
        }

        if (prefs.getBoolean(KEY_INIT_IN_PROGRESS, false)) {
            val crashes = prefs.getInt(KEY_CONSECUTIVE_CRASHES, 0) + 1
            val safeModeClass = isVulkanSafeModeDevice()
            val threshold = crashBlacklistThreshold(safeModeClass)
            val blacklistNow = shouldBlacklistForCrashCount(crashes, safeModeClass)
            val reason = "Previous launch terminated during Filament Vulkan initialization (strike $crashes/$threshold" +
                (if (safeModeClass) ", Adreno 6xx safe-mode class" else "") +
                ") on ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT}, hw=${Build.HARDWARE}, board=${Build.BOARD})."
            Log.e(TAG, reason)
            prefs.edit()
                .putBoolean(KEY_INIT_IN_PROGRESS, false)
                .putInt(KEY_CONSECUTIVE_CRASHES, crashes)
                .putBoolean(KEY_VULKAN_BLACKLISTED, blacklistNow)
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

    fun beginVulkanInit(context: Context) {
        CrashLogger.log("Attempting Filament Vulkan Engine.create()")
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INIT_IN_PROGRESS, true)
            .putString(KEY_BUILD_FINGERPRINT, Build.FINGERPRINT)
            .commit()
    }

    fun markVulkanHealthy(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INIT_IN_PROGRESS, false) || prefs.getInt(KEY_CONSECUTIVE_CRASHES, 0) > 0) {
            prefs.edit()
                .putBoolean(KEY_INIT_IN_PROGRESS, false)
                .putInt(KEY_CONSECUTIVE_CRASHES, 0)
                .commit()
            CrashLogger.log("Filament Vulkan initialized cleanly")
        }
    }

    fun markGracefulExit(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INIT_IN_PROGRESS, false)) {
            prefs.edit().putBoolean(KEY_INIT_IN_PROGRESS, false).commit()
        }
    }

    fun markVulkanFailed(context: Context, error: Throwable) {
        val reason = "Vulkan Engine.create() threw ${error.javaClass.simpleName}: ${error.message}"
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INIT_IN_PROGRESS, false)
            .putInt(KEY_CONSECUTIVE_CRASHES, BLACKLIST_CRASH_THRESHOLD)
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
            .putInt(KEY_CONSECUTIVE_CRASHES, 0)
            .remove(KEY_BLACKLIST_REASON)
            .commit()
        CrashLogger.log("Vulkan blacklist manually reset")
    }
}
