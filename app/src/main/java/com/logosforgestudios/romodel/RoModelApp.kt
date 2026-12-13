package com.logosforgestudios.romodel

import android.app.Application
import com.logosforgestudios.romodel.engine.io.CrashLogger
import com.logosforgestudios.romodel.nativebridge.NativeMeshEngine

class RoModelApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Install global .txt crash logger before any native/Vulkan/UI initialization
        CrashLogger.install(this)
        // Trigger early JNI native library check (safe fallback if unavailable)
        NativeMeshEngine.isNativeLoaded
    }
}
