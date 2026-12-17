package com.logosforgestudios.romodel.engine.render

import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.StudioScene

object MotionQualityPolicy {
    const val MOTION_WINDOW_MS: Long = 250L
    const val MOTION_DYNAMIC_MIN_SCALE: Float = 0.6f
    const val MOTION_DYNAMIC_MAX_SCALE: Float = 0.85f
    const val IDLE_DYNAMIC_MIN_SCALE: Float = 1.0f
    const val IDLE_DYNAMIC_MAX_SCALE: Float = 1.0f

    fun isMotionActive(nowMs: Long, lastMotionMs: Long): Boolean =
        lastMotionMs > 0L && nowMs - lastMotionMs < MOTION_WINDOW_MS

    fun dynamicMinScale(motionActive: Boolean): Float =
        if (motionActive) MOTION_DYNAMIC_MIN_SCALE else IDLE_DYNAMIC_MIN_SCALE

    fun dynamicMaxScale(motionActive: Boolean): Float =
        if (motionActive) MOTION_DYNAMIC_MAX_SCALE else IDLE_DYNAMIC_MAX_SCALE

    fun absoluteScale(renderScale: Float, dynamicScale: Float): Float =
        renderScale.coerceIn(0.5f, 1.0f) * dynamicScale

    fun overlayDelayFrames(motionActive: Boolean): Int =
        if (motionActive) 2 else 1
}

class OverlayDelayQueue<T> {
    private class Entry<T>(val value: T, val submittedFrame: Long)

    private val queue = ArrayDeque<Entry<T>>()
    private var frameIndex: Long = 0L

    var published: T? = null
        private set

    fun submit(next: T, delayFrames: Int): T? {
        frameIndex++
        val last = queue.lastOrNull()
        if (last == null || last.value !== next) {
            if (published !== next || queue.isNotEmpty()) {
                queue.addLast(Entry(next, frameIndex))
            }
        }
        val delay = delayFrames.coerceAtLeast(0)
        var result: T? = null
        while (queue.isNotEmpty() && frameIndex - queue.first().submittedFrame >= delay) {
            result = queue.removeFirst().value
        }
        if (result != null) {
            published = result
        }
        return result
    }

    fun flush(): T? {
        val last = queue.lastOrNull()?.value ?: return null
        queue.clear()
        published = last
        return last
    }

    fun clear() {
        queue.clear()
        published = null
        frameIndex = 0L
    }
}

object TransformOnlyChange {
    fun isTransformOnly(previous: StudioScene?, next: StudioScene): Boolean {
        if (previous == null || previous === next) return false
        if (previous.postProcess !== next.postProcess) return false
        if (previous.backgroundColor !== next.backgroundColor) return false
        if (previous.ambientColor !== next.ambientColor) return false
        if (previous.nodes.size != next.nodes.size) return false
        for (i in previous.nodes.indices) {
            val a = previous.nodes[i]
            val b = next.nodes[i]
            if (a === b) continue
            if (a.id != b.id || a.name != b.name || a.type != b.type || a.parentId != b.parentId) return false
            if (a.visible != b.visible || a.locked != b.locked) return false
            if (a.mesh !== b.mesh) return false
            if (a.material !== b.material) return false
            if (a.light !== b.light) return false
            if (a.bone !== b.bone) return false
            if (a.metadata !== b.metadata) return false
        }
        return true
    }

    fun lightTransformChanged(previous: StudioScene, next: StudioScene): Boolean {
        if (previous.nodes.size != next.nodes.size) return true
        for (i in previous.nodes.indices) {
            val a = previous.nodes[i]
            val b = next.nodes[i]
            if (b.type == NodeType.LIGHT && a.transform != b.transform) return true
            if (b.type == NodeType.LIGHT && a.visible != b.visible) return true
        }
        return false
    }
}
