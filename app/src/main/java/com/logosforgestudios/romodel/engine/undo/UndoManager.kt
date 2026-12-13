package com.logosforgestudios.romodel.engine.undo

import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.AnimationClip
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.VfxEmitterRecord

data class SceneSnapshot(
    val label: String,
    val nodes: List<SceneNode>,
    val clips: List<AnimationClip>,
    val activeClipId: String? = null,
    val ambientColor: FloatArray = floatArrayOf(0.18f, 0.20f, 0.24f),
    val backgroundColor: FloatArray = floatArrayOf(0.157f, 0.165f, 0.180f),
    val postProcess: PostProcessSettings = PostProcessSettings(),
    val vfxEmitters: List<VfxEmitterRecord> = emptyList()
)

class UndoManager(
    initialMaxSteps: Int = DEFAULT_MAX_STEPS
) {
    private var maxSteps: Int = initialMaxSteps.coerceIn(5, 250)
    private val undoStack = ArrayDeque<SceneSnapshot>()
    private val redoStack = ArrayDeque<SceneSnapshot>()
    private var lastPushLabel: String? = null
    private var lastPushTimeMs: Long = 0L

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    val undoLabel: String?
        get() = undoStack.lastOrNull()?.label

    val redoLabel: String?
        get() = redoStack.lastOrNull()?.label

    val historyLimit: Int
        get() = maxSteps

    fun setMaxSteps(limit: Int) {
        maxSteps = limit.coerceIn(5, 250)
        trimToLimit(undoStack)
        trimToLimit(redoStack)
    }

    fun pushSnapshot(
        label: String,
        scene: StudioScene,
        coalesceWindowMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (coalesceWindowMs > 0L &&
            label == lastPushLabel &&
            undoStack.isNotEmpty() &&
            (nowMs - lastPushTimeMs) in 0L..coalesceWindowMs
        ) {
            lastPushTimeMs = nowMs
            redoStack.clear()
            return
        }
        val snapshot = createSnapshot(label, scene)
        undoStack.addLast(snapshot)
        trimToLimit(undoStack)
        redoStack.clear()
        lastPushLabel = label
        lastPushTimeMs = nowMs
    }

    fun pushSnapshot(
        label: String,
        nodes: List<SceneNode>,
        clips: List<AnimationClip>
    ) {
        val snapshot = SceneSnapshot(
            label = label,
            nodes = nodes.map { it.deepCopy() },
            clips = clips.map { deepCopyClip(it) }
        )
        undoStack.addLast(snapshot)
        trimToLimit(undoStack)
        redoStack.clear()
        lastPushLabel = label
        lastPushTimeMs = System.currentTimeMillis()
    }

    fun undo(scene: StudioScene): StudioScene? {
        if (undoStack.isEmpty()) return null
        val target = undoStack.removeLast()
        val redoEntry = createSnapshot(target.label, scene)
        redoStack.addLast(redoEntry)
        trimToLimit(redoStack)
        lastPushLabel = null
        lastPushTimeMs = 0L
        return applySnapshot(scene, target)
    }

    fun redo(scene: StudioScene): StudioScene? {
        if (redoStack.isEmpty()) return null
        val target = redoStack.removeLast()
        val undoEntry = createSnapshot(target.label, scene)
        undoStack.addLast(undoEntry)
        trimToLimit(undoStack)
        lastPushLabel = null
        lastPushTimeMs = 0L
        return applySnapshot(scene, target)
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        lastPushLabel = null
        lastPushTimeMs = 0L
    }

    private fun applySnapshot(base: StudioScene, snapshot: SceneSnapshot): StudioScene =
        base.copy(
            nodes = snapshot.nodes,
            clips = snapshot.clips,
            activeClipId = snapshot.activeClipId,
            ambientColor = snapshot.ambientColor.copyOf(),
            backgroundColor = snapshot.backgroundColor.copyOf(),
            postProcess = snapshot.postProcess.deepCopy(),
            vfxEmitters = snapshot.vfxEmitters.map {
                it.copy(position = Vec3(it.position.x, it.position.y, it.position.z))
            }
        )

    private fun trimToLimit(stack: ArrayDeque<SceneSnapshot>) {
        val limit = maxSteps.coerceAtLeast(1)
        while (stack.size > limit) {
            stack.removeFirst()
        }
    }

    private fun createSnapshot(label: String, scene: StudioScene): SceneSnapshot =
        SceneSnapshot(
            label = label,
            nodes = scene.nodes.map { it.deepCopy() },
            clips = scene.clips.map { deepCopyClip(it) },
            activeClipId = scene.activeClipId,
            ambientColor = scene.ambientColor.copyOf(),
            backgroundColor = scene.backgroundColor.copyOf(),
            postProcess = scene.postProcess.deepCopy(),
            vfxEmitters = scene.vfxEmitters.map {
                it.copy(position = Vec3(it.position.x, it.position.y, it.position.z))
            }
        )

    private fun deepCopyClip(clip: AnimationClip): AnimationClip = clip.copy(
        tracks = clip.tracks.map { track ->
            track.copy(
                keyframes = track.keyframes.map { kf ->
                    kf.copy(value = Vec3(kf.value.x, kf.value.y, kf.value.z))
                }
            )
        }
    )

    companion object {
        const val DEFAULT_MAX_STEPS = 50
    }
}
