package com.logosforgestudios.romodel.engine.render

data class DisplayModeOption(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float
)

object FrameRatePolicy {
    const val UNLIMITED_TARGET_FPS = 0
    const val FALLBACK_MAX_REFRESH_RATE = 120f

    fun selectMode(
        targetFps: Int,
        modes: List<DisplayModeOption>,
        currentWidth: Int,
        currentHeight: Int
    ): DisplayModeOption? {
        val validModes = modes.filter { it.refreshRate.isFinite() && it.refreshRate > 0f }
        if (validModes.isEmpty()) return null
        val sameResolution = validModes.filter {
            it.physicalWidth == currentWidth && it.physicalHeight == currentHeight
        }
        val pool = sameResolution.ifEmpty { validModes }
        if (targetFps <= UNLIMITED_TARGET_FPS) {
            return pool.maxWithOrNull(
                compareBy<DisplayModeOption> { it.refreshRate }
                    .thenBy { it.physicalWidth.toLong() * it.physicalHeight.toLong() }
            )
        }
        val covering = pool.filter { it.refreshRate >= targetFps - 0.5f }
        return covering.minWithOrNull(
            compareBy<DisplayModeOption> { it.refreshRate }
                .thenByDescending { it.physicalWidth.toLong() * it.physicalHeight.toLong() }
        ) ?: pool.maxWithOrNull(
            compareBy<DisplayModeOption> { it.refreshRate }
                .thenBy { it.physicalWidth.toLong() * it.physicalHeight.toLong() }
        )
    }

    fun desiredSurfaceFrameRate(
        targetFps: Int,
        modes: List<DisplayModeOption>,
        currentWidth: Int,
        currentHeight: Int
    ): Float {
        if (targetFps > UNLIMITED_TARGET_FPS) return targetFps.toFloat()
        return selectMode(targetFps, modes, currentWidth, currentHeight)?.refreshRate
            ?: FALLBACK_MAX_REFRESH_RATE
    }

    fun measuredFps(frameCount: Int, elapsedNs: Long): Int {
        if (frameCount <= 0 || elapsedNs <= 0L) return 0
        val scaled = frameCount.toLong() * 1_000_000_000L
        return ((scaled + elapsedNs / 2L) / elapsedNs).toInt().coerceAtLeast(1)
    }
}

class FramePacer {
    private var nextDeadlineNs = 0L
    private var activeTargetFps = FrameRatePolicy.UNLIMITED_TARGET_FPS

    fun reset() {
        nextDeadlineNs = 0L
        activeTargetFps = FrameRatePolicy.UNLIMITED_TARGET_FPS
    }

    fun shouldRender(targetFps: Int, frameTimeNanos: Long): Boolean {
        if (targetFps <= FrameRatePolicy.UNLIMITED_TARGET_FPS) {
            reset()
            return true
        }
        if (targetFps != activeTargetFps) {
            activeTargetFps = targetFps
            nextDeadlineNs = 0L
        }
        val intervalNs = 1_000_000_000L / targetFps
        if (nextDeadlineNs == 0L || frameTimeNanos > nextDeadlineNs + intervalNs) {
            nextDeadlineNs = frameTimeNanos + intervalNs
            return true
        }
        if (frameTimeNanos + FRAME_TOLERANCE_NS < nextDeadlineNs) return false
        nextDeadlineNs += intervalNs
        if (nextDeadlineNs <= frameTimeNanos) {
            nextDeadlineNs = frameTimeNanos + intervalNs
        }
        return true
    }

    private companion object {
        const val FRAME_TOLERANCE_NS = 1_000_000L
    }
}
