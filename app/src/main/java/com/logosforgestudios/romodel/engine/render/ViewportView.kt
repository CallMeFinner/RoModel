package com.logosforgestudios.romodel.engine.render

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import kotlin.math.hypot


@SuppressLint("ClickableViewAccessibility")
@Composable
fun ViewportView(
    scene: StudioScene,
    selectedNodeId: String?,
    shadingMode: ShadingMode,
    interactionMode: InteractionMode,
    gizmoTool: GizmoTool,
    showGrid: Boolean,
    renderer: ViewportRenderer,
    modifier: Modifier = Modifier,
    settings: StudioSettings = StudioSettings(),
    onFpsUpdate: (Int) -> Unit = {},
    onSelectNode: (String?) -> Unit = {},
    onGizmoDrag: (axis: Int, delta: Float, tool: GizmoTool) -> Unit = { _, _, _ -> },
    onGizmoDragEnd: () -> Unit = {},
    onSculptStroke: (nodeId: String, worldHitPos: Vec3) -> Unit = { _, _ -> },
    onSculptStrokeEnd: () -> Unit = {}
) {
    val context = LocalContext.current

    val currentSelectedNodeId by rememberUpdatedState(selectedNodeId)
    val currentInteractionMode by rememberUpdatedState(interactionMode)
    val currentGizmoTool by rememberUpdatedState(gizmoTool)
    val currentSettings by rememberUpdatedState(settings)
    val currentOnFpsUpdate by rememberUpdatedState(onFpsUpdate)
    val currentOnSelectNode by rememberUpdatedState(onSelectNode)
    val currentOnGizmoDrag by rememberUpdatedState(onGizmoDrag)
    val currentOnGizmoDragEnd by rememberUpdatedState(onGizmoDragEnd)
    val currentOnSculptStroke by rememberUpdatedState(onSculptStroke)
    val currentOnSculptStrokeEnd by rememberUpdatedState(onSculptStrokeEnd)

    var filamentFailed by remember(settings.renderEngine) { mutableStateOf(false) }


    SideEffect {
        renderer.updateScene(scene)
        renderer.selectedNodeId = selectedNodeId
        renderer.shadingMode = shadingMode
        renderer.interactionMode = interactionMode
        renderer.gizmoTool = gizmoTool
        renderer.showGrid = showGrid
        renderer.outlineColorHex = settings.outlineColorHex
        renderer.outlineThickness = settings.outlineThickness
        renderer.gizmoSensitivity = settings.gizmoSensitivity
        renderer.orbitSensitivity = settings.orbitSensitivity
        renderer.onFpsUpdate = { fps -> currentOnFpsUpdate(fps) }
    }

    val touchSlop = remember(context) {
        ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(10f)
    }

    val touchController = remember(renderer, touchSlop) {
        ViewportTouchController(
            renderer = renderer,
            touchSlop = touchSlop,
            getSelectedNodeId = { currentSelectedNodeId },
            getInteractionMode = { currentInteractionMode },
            getGizmoTool = { currentGizmoTool },
            getGizmoSensitivity = { currentSettings.gizmoSensitivity },
            getOrbitSensitivity = { currentSettings.orbitSensitivity },
            onSelectNode = { currentOnSelectNode(it) },
            onGizmoDrag = { axis, delta, tool -> currentOnGizmoDrag(axis, delta, tool) },
            onGizmoDragEnd = { currentOnGizmoDragEnd() },
            onSculptStroke = { nodeId, hit -> currentOnSculptStroke(nodeId, hit) },
            onSculptStrokeEnd = { currentOnSculptStrokeEnd() }
        )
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
        FilamentViewportHost(
            scene = scene,
            selectedNodeId = selectedNodeId,
            shadingMode = shadingMode,
            interactionMode = interactionMode,
            gizmoTool = gizmoTool,
            showGrid = showGrid,
            renderer = renderer,
            settings = settings,
            onTouchEvent = { event -> touchController.onTouchEvent(event) },
            onFpsUpdate = { fps -> currentOnFpsUpdate(fps) },
            onFilamentUnavailable = { filamentFailed = true },
            modifier = modifier
        )
    }
}


private class ViewportTouchController(
    private val renderer: ViewportRenderer,
    private val touchSlop: Float,
    private val getSelectedNodeId: () -> String?,
    private val getInteractionMode: () -> InteractionMode,
    private val getGizmoTool: () -> GizmoTool,
    private val getGizmoSensitivity: () -> Float,
    private val getOrbitSensitivity: () -> Float,
    private val onSelectNode: (String?) -> Unit,
    private val onGizmoDrag: (axis: Int, delta: Float, tool: GizmoTool) -> Unit,
    private val onGizmoDragEnd: () -> Unit,
    private val onSculptStroke: (nodeId: String, worldHitPos: Vec3) -> Unit,
    private val onSculptStrokeEnd: () -> Unit
) {
    private enum class GestureMode {
        NONE,
        ORBIT,
        GIZMO_DRAG,
        SCULPT,
        TWO_FINGER_NAV
    }

    private var mode = GestureMode.NONE
    private var activeGizmoAxis = -1
    private var activeSculptNodeId: String? = null

    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L
    private var movedBeyondSlop = false

    private var lastX = 0f
    private var lastY = 0f

    private var lastMidX = 0f
    private var lastMidY = 0f
    private var lastSpan = 0f

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                downTimeMs = event.eventTime
                movedBeyondSlop = false
                activeGizmoAxis = -1
                activeSculptNodeId = null

                val interaction = getInteractionMode()
                val selId = getSelectedNodeId()
                val tool = getGizmoTool()

                if (interaction == InteractionMode.SCULPT && selId != null) {
                    val hit = renderer.pickMeshHit(selId, event.x, event.y)
                    if (hit != null) {
                        mode = GestureMode.SCULPT
                        activeSculptNodeId = selId
                        movedBeyondSlop = true
                        onSculptStroke(selId, hit)
                        return true
                    }
                }

                if (interaction != InteractionMode.SCULPT && selId != null && tool != GizmoTool.SELECT) {
                    val hitAxis = renderer.pickGizmoAxisAt(event.x, event.y)
                    if (hitAxis != -1) {
                        mode = GestureMode.GIZMO_DRAG
                        activeGizmoAxis = hitAxis
                        renderer.activeGizmoAxis = hitAxis
                        movedBeyondSlop = true
                        return true
                    }
                }

                mode = GestureMode.ORBIT
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    finishSingleFingerActionIfNeeded()
                    mode = GestureMode.TWO_FINGER_NAV
                    movedBeyondSlop = true
                    lastMidX = (event.getX(0) + event.getX(1)) * 0.5f
                    lastMidY = (event.getY(0) + event.getY(1)) * 0.5f
                    lastSpan = hypot(
                        event.getX(1) - event.getX(0),
                        event.getY(1) - event.getY(0)
                    ).coerceAtLeast(1f)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (mode == GestureMode.TWO_FINGER_NAV && event.pointerCount >= 2) {
                    val midX = (event.getX(0) + event.getX(1)) * 0.5f
                    val midY = (event.getY(0) + event.getY(1)) * 0.5f
                    val span = hypot(
                        event.getX(1) - event.getX(0),
                        event.getY(1) - event.getY(0)
                    ).coerceAtLeast(1f)

                    val dx = midX - lastMidX
                    val dy = midY - lastMidY
                    val orbitSens = getOrbitSensitivity().coerceIn(0.2f, 3.0f)
                    if (absVal(dx) > 0.25f || absVal(dy) > 0.25f) {
                        renderer.camera.pan(dx * orbitSens, dy * orbitSens)
                    }
                    if (lastSpan > 1f) {
                        val scale = span / lastSpan
                        if (absVal(scale - 1f) > 0.002f) {
                            renderer.camera.zoom(scale)
                        }
                    }

                    lastMidX = midX
                    lastMidY = midY
                    lastSpan = span
                    return true
                }

                if (event.pointerCount == 1) {
                    val x = event.x
                    val y = event.y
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
                                val hit = renderer.pickMeshHit(nodeId, x, y)
                                if (hit != null) {
                                    onSculptStroke(nodeId, hit)
                                }
                            }
                        }

                        GestureMode.GIZMO_DRAG -> {
                            if (activeGizmoAxis in 0..2) {
                                val tool = getGizmoTool()
                                val delta = if (tool == GizmoTool.ROTATE) {
                                    ((dx - dy) * 0.22f * getGizmoSensitivity()).coerceIn(-10f, 10f)
                                } else {
                                    renderer.computeAxisDragDelta(activeGizmoAxis, dx, dy)
                                }
                                if (absVal(delta) > 1e-5f) {
                                    onGizmoDrag(activeGizmoAxis, delta, tool)
                                }
                            }
                        }

                        GestureMode.ORBIT -> {
                            if (movedBeyondSlop) {
                                val orbitSens = getOrbitSensitivity().coerceIn(0.2f, 3.0f)
                                renderer.camera.orbit(dx * orbitSens, dy * orbitSens)
                            }
                        }

                        else -> Unit
                    }
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (mode == GestureMode.TWO_FINGER_NAV && event.pointerCount <= 2) {

                    mode = GestureMode.NONE
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val isTap = !movedBeyondSlop &&
                    mode == GestureMode.ORBIT &&
                    (event.eventTime - downTimeMs) < 320L

                finishSingleFingerActionIfNeeded()
                mode = GestureMode.NONE

                if (isTap) {
                    val hitNodeId = renderer.pickNodeAt(event.x, event.y)
                    onSelectNode(hitNodeId)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                finishSingleFingerActionIfNeeded()
                mode = GestureMode.NONE
                return true
            }
        }
        return false
    }

    private fun finishSingleFingerActionIfNeeded() {
        if (mode == GestureMode.GIZMO_DRAG) {
            renderer.activeGizmoAxis = -1
            activeGizmoAxis = -1
            onGizmoDragEnd()
        } else if (mode == GestureMode.SCULPT) {
            activeSculptNodeId = null
            onSculptStrokeEnd()
        }
    }

    private fun absVal(v: Float): Float = if (v < 0f) -v else v
}
