package com.logosforgestudios.romodel.engine.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import android.view.ViewConfiguration
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.ScalpPaintMode
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import kotlin.math.abs
import kotlin.math.hypot

data class ViewportPointerSample(
    val id: Long,
    val x: Float,
    val y: Float,
    val pressed: Boolean,
    val changedToDown: Boolean,
    val isConsumed: Boolean
)

interface ViewportPointerActions {
    fun pickMeshHit(nodeId: String, x: Float, y: Float): Vec3?
    fun pickGizmoAxisAt(x: Float, y: Float): Int
    fun setActiveGizmoAxis(axis: Int)
    fun computeAxisDragDelta(axis: Int, dx: Float, dy: Float): Float
    fun pickNodeAt(x: Float, y: Float): String?
    fun orbitCamera(dx: Float, dy: Float)
    fun panCamera(dx: Float, dy: Float)
    fun zoomCamera(scaleFactor: Float)
    fun getSelectedNodeId(): String?
    fun getInteractionMode(): InteractionMode
    fun getGizmoTool(): GizmoTool
    fun getGizmoSensitivity(): Float
    fun getOrbitSensitivity(): Float
    fun onSelectNode(nodeId: String?)
    fun onGizmoDrag(axis: Int, delta: Float, tool: GizmoTool)
    fun onGizmoDragEnd()
    fun onSculptStroke(nodeId: String, worldHitPos: Vec3)
    fun onSculptStrokeEnd()
    fun onBrushCursor(nodeId: String?, x: Float, y: Float, worldHitPos: Vec3?) {}
}

class ViewportPointerEngine(
    private val actions: ViewportPointerActions,
    private val touchSlop: Float = 12f
) {
    companion object {
        const val GIZMO_FLUSH_INTERVAL_MS = 12L
    }

    enum class GestureMode {
        NONE,
        ORBIT,
        GIZMO_DRAG,
        SCULPT,
        TWO_FINGER_NAV
    }

    var mode: GestureMode = GestureMode.NONE
        private set

    private val ownedPointers = LinkedHashMap<Long, Offset>()
    private var activeGizmoAxis = -1
    private var activeSculptNodeId: String? = null
    private var primaryPointerId: Long = -1L

    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L
    private var movedBeyondSlop = false

    private var lastX = 0f
    private var lastY = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f
    private var lastSpan = 0f
    private var pendingSculptHit: Vec3? = null
    private var lastSculptFlushMs = -1000L
    private var pendingGizmoDelta = 0f
    private var pendingGizmoAxis = -1
    private var pendingGizmoTool: GizmoTool = GizmoTool.MOVE
    private var lastGizmoFlushMs = -1000L
    private var lastEventTimeMs = 0L

    val ownedPointerCount: Int
        get() = ownedPointers.size

    fun processEvent(samples: List<ViewportPointerSample>, eventTimeMs: Long): Set<Long> {
        lastEventTimeMs = eventTimeMs
        val consumedIds = HashSet<Long>()
        val prevCount = ownedPointers.size
        var endedPrimaryTapPos: Offset? = null
        var anyAdded = false
        var anyRemoved = false

        for (s in samples) {
            val isOwned = ownedPointers.containsKey(s.id)
            if (s.pressed) {
                if (isOwned) {
                    ownedPointers[s.id] = Offset(s.x, s.y)
                    consumedIds.add(s.id)
                } else if (s.changedToDown && !s.isConsumed) {
                    ownedPointers[s.id] = Offset(s.x, s.y)
                    consumedIds.add(s.id)
                    anyAdded = true
                }
            } else if (isOwned) {
                if (s.id == primaryPointerId) {
                    endedPrimaryTapPos = Offset(s.x, s.y)
                }
                ownedPointers.remove(s.id)
                consumedIds.add(s.id)
                anyRemoved = true
            }
        }

        val currentCount = ownedPointers.size

        if (prevCount == 0 && currentCount == 1) {
            val entry = ownedPointers.entries.first()
            primaryPointerId = entry.key
            val pos = entry.value
            downX = pos.x
            downY = pos.y
            lastX = pos.x
            lastY = pos.y
            downTimeMs = eventTimeMs
            movedBeyondSlop = false
            activeGizmoAxis = -1
            activeSculptNodeId = null

            val interaction = actions.getInteractionMode()
            val selId = actions.getSelectedNodeId()
            val tool = actions.getGizmoTool()

            if ((interaction == InteractionMode.SCULPT || interaction == InteractionMode.SCALP) && selId != null) {
                val hit = actions.pickMeshHit(selId, pos.x, pos.y)
                if (hit != null) {
                    mode = GestureMode.SCULPT
                    activeSculptNodeId = selId
                    movedBeyondSlop = true
                    pendingSculptHit = null
                    lastSculptFlushMs = eventTimeMs
                    actions.onBrushCursor(selId, pos.x, pos.y, hit)
                    actions.onSculptStroke(selId, hit)
                    return consumedIds
                } else {
                    actions.onBrushCursor(null, pos.x, pos.y, null)
                }
            }

            if (interaction != InteractionMode.SCULPT && interaction != InteractionMode.SCALP && selId != null && tool != GizmoTool.SELECT) {
                val hitAxis = actions.pickGizmoAxisAt(pos.x, pos.y)
                if (hitAxis != -1) {
                    mode = GestureMode.GIZMO_DRAG
                    activeGizmoAxis = hitAxis
                    pendingGizmoDelta = 0f
                    pendingGizmoAxis = -1
                    lastGizmoFlushMs = eventTimeMs - GIZMO_FLUSH_INTERVAL_MS
                    actions.setActiveGizmoAxis(hitAxis)
                    movedBeyondSlop = true
                    return consumedIds
                }
            }

            mode = GestureMode.ORBIT
            return consumedIds
        }

        if (currentCount >= 2) {
            val iter = ownedPointers.values.iterator()
            val p0 = iter.next()
            val p1 = iter.next()
            val midX = (p0.x + p1.x) * 0.5f
            val midY = (p0.y + p1.y) * 0.5f
            val span = hypot(p1.x - p0.x, p1.y - p0.y).coerceAtLeast(1f)

            if (mode != GestureMode.TWO_FINGER_NAV || anyAdded || anyRemoved) {
                finishSingleFingerActionIfNeeded()
                mode = GestureMode.TWO_FINGER_NAV
                movedBeyondSlop = true
                lastMidX = midX
                lastMidY = midY
                lastSpan = span
                return consumedIds
            }

            val dx = midX - lastMidX
            val dy = midY - lastMidY
            val orbitSens = actions.getOrbitSensitivity().coerceIn(0.2f, 3.0f)
            if (abs(dx) > 0.25f || abs(dy) > 0.25f) {
                actions.panCamera(dx * orbitSens, dy * orbitSens)
            }
            if (lastSpan > 1f) {
                val scale = span / lastSpan
                if (abs(scale - 1f) > 0.002f) {
                    actions.zoomCamera(scale)
                }
            }
            lastMidX = midX
            lastMidY = midY
            lastSpan = span
            return consumedIds
        }

        if (currentCount == 1 && prevCount >= 2) {
            val entry = ownedPointers.entries.first()
            primaryPointerId = entry.key
            lastX = entry.value.x
            lastY = entry.value.y
            movedBeyondSlop = true
            mode = GestureMode.ORBIT
            return consumedIds
        }

        if (currentCount == 1 && prevCount == 1) {
            val entry = ownedPointers.entries.first()
            val x = entry.value.x
            val y = entry.value.y
            val dx = x - lastX
            val dy = y - lastY
            lastX = x
            lastY = y

            if (!movedBeyondSlop && hypot(x - downX, y - downY) > touchSlop) {
                movedBeyondSlop = true
            }

            when (mode) {
                GestureMode.SCULPT -> {
                    val nodeId = activeSculptNodeId
                    if (nodeId != null) {
                        val hit = actions.pickMeshHit(nodeId, x, y)
                        actions.onBrushCursor(if (hit != null) nodeId else null, x, y, hit)
                        if (hit != null) {
                            if (eventTimeMs - lastSculptFlushMs >= GIZMO_FLUSH_INTERVAL_MS) {
                                pendingSculptHit = null
                                lastSculptFlushMs = eventTimeMs
                                actions.onSculptStroke(nodeId, hit)
                            } else {
                                pendingSculptHit = hit
                            }
                        }
                    }
                }
                GestureMode.GIZMO_DRAG -> {
                    if (activeGizmoAxis in 0..2) {
                        val tool = actions.getGizmoTool()
                        val delta = if (tool == GizmoTool.ROTATE) {
                            ((dx - dy) * 0.22f * actions.getGizmoSensitivity()).coerceIn(-10f, 10f)
                        } else {
                            actions.computeAxisDragDelta(activeGizmoAxis, dx, dy)
                        }
                        if (abs(delta) > 1e-5f) {
                            if (pendingGizmoAxis != activeGizmoAxis || pendingGizmoTool != tool) {
                                flushPendingGizmoDrag(eventTimeMs)
                                pendingGizmoAxis = activeGizmoAxis
                                pendingGizmoTool = tool
                            }
                            pendingGizmoDelta += delta
                            if (eventTimeMs - lastGizmoFlushMs >= GIZMO_FLUSH_INTERVAL_MS) {
                                flushPendingGizmoDrag(eventTimeMs)
                            }
                        }
                    }
                }
                GestureMode.ORBIT -> {
                    if (movedBeyondSlop) {
                        val orbitSens = actions.getOrbitSensitivity().coerceIn(0.2f, 3.0f)
                        actions.orbitCamera(dx * orbitSens, dy * orbitSens)
                    }
                }
                else -> Unit
            }
            return consumedIds
        }

        if (currentCount == 0 && prevCount > 0) {
            val isTap = prevCount == 1 &&
                !movedBeyondSlop &&
                mode == GestureMode.ORBIT &&
                (eventTimeMs - downTimeMs) < 320L
            val tapPos = endedPrimaryTapPos ?: Offset(lastX, lastY)

            finishSingleFingerActionIfNeeded()
            mode = GestureMode.NONE
            primaryPointerId = -1L

            val tapMode = actions.getInteractionMode()
            if (isTap && tapMode != InteractionMode.SCALP && tapMode != InteractionMode.SCULPT) {
                val hitNodeId = actions.pickNodeAt(tapPos.x, tapPos.y)
                actions.onSelectNode(hitNodeId)
            }
        }

        return consumedIds
    }

    fun cancelAll() {
        finishSingleFingerActionIfNeeded()
        actions.onBrushCursor(null, lastX, lastY, null)
        ownedPointers.clear()
        mode = GestureMode.NONE
        primaryPointerId = -1L
        movedBeyondSlop = false
    }

    private fun flushPendingGizmoDrag(eventTimeMs: Long) {
        if (pendingGizmoAxis in 0..2 && abs(pendingGizmoDelta) > 1e-5f) {
            actions.onGizmoDrag(pendingGizmoAxis, pendingGizmoDelta, pendingGizmoTool)
            lastGizmoFlushMs = eventTimeMs
        }
        pendingGizmoDelta = 0f
        pendingGizmoAxis = -1
    }

    private fun finishSingleFingerActionIfNeeded() {
        if (mode == GestureMode.GIZMO_DRAG) {
            flushPendingGizmoDrag(lastEventTimeMs)
            actions.setActiveGizmoAxis(-1)
            activeGizmoAxis = -1
            actions.onGizmoDragEnd()
        } else if (mode == GestureMode.SCULPT) {
            val nodeId = activeSculptNodeId
            val pending = pendingSculptHit
            if (nodeId != null && pending != null) {
                actions.onSculptStroke(nodeId, pending)
            }
            pendingSculptHit = null
            activeSculptNodeId = null
            actions.onBrushCursor(null, lastX, lastY, null)
            actions.onSculptStrokeEnd()
        }
    }
}

@Composable
fun ViewportView(
    scene: StudioScene,
    selectedNodeId: String?,
    shadingMode: ShadingMode,
    interactionMode: InteractionMode,
    gizmoTool: GizmoTool,
    showGrid: Boolean,
    renderer: ViewportRenderer,
    settings: StudioSettings = StudioSettings(),
    onSelectNode: (String?) -> Unit,
    onGizmoDrag: (axis: Int, delta: Float, tool: GizmoTool) -> Unit,
    onGizmoDragEnd: () -> Unit,
    onSculptStroke: (nodeId: String, worldHitPos: Vec3) -> Unit,
    onSculptStrokeEnd: () -> Unit,
    scalpSelectedFaces: Set<Int> = emptySet(),
    scalpSelectionNodeId: String? = null,
    scalpPaintMode: ScalpPaintMode = ScalpPaintMode.SELECT,
    brushRadius: Float = 0f,
    onFpsUpdate: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filamentFailed by remember(settings.renderEngine) { mutableStateOf(false) }

    val currentSelectedNodeId by rememberUpdatedState(selectedNodeId)
    val currentInteractionMode by rememberUpdatedState(interactionMode)
    val currentGizmoTool by rememberUpdatedState(gizmoTool)
    val currentSettings by rememberUpdatedState(settings)
    val currentOnSelectNode by rememberUpdatedState(onSelectNode)
    val currentOnGizmoDrag by rememberUpdatedState(onGizmoDrag)
    val currentOnGizmoDragEnd by rememberUpdatedState(onGizmoDragEnd)
    val currentOnSculptStroke by rememberUpdatedState(onSculptStroke)
    val currentOnSculptStrokeEnd by rememberUpdatedState(onSculptStrokeEnd)
    val currentOnFpsUpdate by rememberUpdatedState(onFpsUpdate)
    val currentBrushRadius by rememberUpdatedState(brushRadius)
    val brushCursor = remember { mutableStateOf<Pair<Offset, Float>?>(null) }

    LaunchedEffect(interactionMode) {
        if (interactionMode != InteractionMode.SCULPT && interactionMode != InteractionMode.SCALP) {
            brushCursor.value = null
        }
    }

    SideEffect {
        renderer.updateScene(scene)
        renderer.selectedNodeId = selectedNodeId
        renderer.interactionMode = interactionMode
        renderer.gizmoTool = gizmoTool
        renderer.gizmoSensitivity = settings.gizmoSensitivity
    }

    val touchSlop = remember(context) {
        ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(10f)
    }

    val pointerEngine = remember(renderer, touchSlop) {
        ViewportPointerEngine(
            actions = object : ViewportPointerActions {
                override fun pickMeshHit(nodeId: String, x: Float, y: Float): Vec3? =
                    renderer.pickMeshHit(nodeId, x, y)
                override fun pickGizmoAxisAt(x: Float, y: Float): Int =
                    renderer.pickGizmoAxisAt(x, y)
                override fun setActiveGizmoAxis(axis: Int) {
                    renderer.activeGizmoAxis = axis
                }
                override fun computeAxisDragDelta(axis: Int, dx: Float, dy: Float): Float =
                    renderer.computeAxisDragDelta(axis, dx, dy)
                override fun pickNodeAt(x: Float, y: Float): String? =
                    renderer.pickNodeAt(x, y)
                override fun orbitCamera(dx: Float, dy: Float) =
                    renderer.camera.orbit(dx, dy)
                override fun panCamera(dx: Float, dy: Float) =
                    renderer.camera.pan(dx, dy)
                override fun zoomCamera(scaleFactor: Float) =
                    renderer.camera.zoom(scaleFactor)
                override fun getSelectedNodeId(): String? = currentSelectedNodeId
                override fun getInteractionMode(): InteractionMode = currentInteractionMode
                override fun getGizmoTool(): GizmoTool = currentGizmoTool
                override fun getGizmoSensitivity(): Float = currentSettings.gizmoSensitivity
                override fun getOrbitSensitivity(): Float = currentSettings.orbitSensitivity
                override fun onSelectNode(nodeId: String?) = currentOnSelectNode(nodeId)
                override fun onGizmoDrag(axis: Int, delta: Float, tool: GizmoTool) =
                    currentOnGizmoDrag(axis, delta, tool)
                override fun onGizmoDragEnd() = currentOnGizmoDragEnd()
                override fun onSculptStroke(nodeId: String, worldHitPos: Vec3) =
                    currentOnSculptStroke(nodeId, worldHitPos)
                override fun onSculptStrokeEnd() = currentOnSculptStrokeEnd()
                override fun onBrushCursor(nodeId: String?, x: Float, y: Float, worldHitPos: Vec3?) {
                    brushCursor.value = if (nodeId != null && worldHitPos != null && currentBrushRadius > 0f) {
                        val radiusPx = renderer.brushCursorRadiusPx(nodeId, worldHitPos, currentBrushRadius)
                        if (radiusPx > 0f) Offset(x, y) to radiusPx.coerceIn(6f, 1200f) else null
                    } else {
                        null
                    }
                }
            },
            touchSlop = touchSlop
        )
    }

    val viewportTouchModifier = Modifier.pointerInput(pointerEngine) {
        awaitPointerEventScope {
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val samples = event.changes.map { ch ->
                        ViewportPointerSample(
                            id = ch.id.value,
                            x = ch.position.x,
                            y = ch.position.y,
                            pressed = ch.pressed,
                            changedToDown = ch.pressed && !ch.previousPressed,
                            isConsumed = ch.isConsumed
                        )
                    }
                    val eventTimeMs = event.changes.firstOrNull()?.uptimeMillis ?: System.currentTimeMillis()
                    val hover = event.changes.firstOrNull { !it.pressed }
                    if (hover != null && event.changes.none { it.pressed } && pointerEngine.ownedPointerCount == 0) {
                        val modeNow = currentInteractionMode
                        val selNow = currentSelectedNodeId
                        if ((modeNow == InteractionMode.SCULPT || modeNow == InteractionMode.SCALP) && selNow != null && currentBrushRadius > 0f) {
                            val hit = renderer.pickMeshHit(selNow, hover.position.x, hover.position.y)
                            brushCursor.value = if (hit != null) {
                                val radiusPx = renderer.brushCursorRadiusPx(selNow, hit, currentBrushRadius)
                                if (radiusPx > 0f) hover.position to radiusPx.coerceIn(6f, 1200f) else null
                            } else {
                                null
                            }
                        } else {
                            brushCursor.value = null
                        }
                    }
                    val consumedIds = pointerEngine.processEvent(samples, eventTimeMs)
                    if (consumedIds.isNotEmpty()) {
                        for (ch in event.changes) {
                            if (consumedIds.contains(ch.id.value)) {
                                ch.consume()
                            }
                        }
                    }
                }
            } finally {
                pointerEngine.cancelAll()
            }
        }
    }

    if (filamentFailed) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "3D Viewport unavailable on this device",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
        FilamentViewportHost(
            scene = scene,
            selectedNodeId = selectedNodeId,
            shadingMode = shadingMode,
            interactionMode = interactionMode,
            gizmoTool = gizmoTool,
            showGrid = showGrid,
            renderer = renderer,
            settings = settings,
            scalpSelectedFaces = scalpSelectedFaces,
            scalpSelectionNodeId = scalpSelectionNodeId,
            scalpPaintMode = scalpPaintMode,
            onFpsUpdate = { fps -> currentOnFpsUpdate(fps) },
            onFilamentUnavailable = { filamentFailed = true },
            modifier = Modifier.fillMaxSize().then(viewportTouchModifier)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val cursor = brushCursor.value
                    if (cursor != null) {
                        val center = cursor.first
                        val radiusPx = cursor.second
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.55f),
                            radius = radiusPx,
                            center = center,
                            style = Stroke(width = 4f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f),
                            radius = radiusPx,
                            center = center,
                            style = Stroke(width = 2f)
                        )
                        drawCircle(
                            color = Color(0xFF2DD4BF),
                            radius = 3.5f,
                            center = center
                        )
                    }
                }
        )
        }
    }
}
