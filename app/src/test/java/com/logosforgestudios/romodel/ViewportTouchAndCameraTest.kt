package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.math.AABB
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.render.OrbitCamera
import com.logosforgestudios.romodel.engine.render.ViewportPointerActions
import com.logosforgestudios.romodel.engine.render.ViewportPointerEngine
import com.logosforgestudios.romodel.engine.render.ViewportPointerSample
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.ui.studio.JoystickCameraMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class ViewportTouchAndCameraTest {

    private class FakeViewportActions : ViewportPointerActions {
        var orbitCalls = 0
        var panCalls = 0
        var zoomCalls = 0
        var lastOrbitDx = 0f
        var lastOrbitDy = 0f
        var lastZoomScale = 1f
        var sculptStrokeCalls = 0
        var sculptBatchCalls = 0
        val sculptHits = ArrayList<Vec3>()
        var sculptStrokeEndCalls = 0
        var gizmoDragCalls = 0
        var gizmoDragDeltaSum = 0f
        var gizmoDragEndCalls = 0
        var currentSelectedNodeId: String? = null
        var currentInteractionMode: InteractionMode = InteractionMode.OBJECT
        var currentGizmoTool: GizmoTool = GizmoTool.MOVE
        var meshHitResult: Vec3? = Vec3(0f, 1f, 0f)
        var pickedAxis: Int = -1

        override fun pickMeshHit(nodeId: String, x: Float, y: Float): Vec3? =
            meshHitResult?.let { Vec3(x, it.y, it.z) }
        override fun pickGizmoAxisAt(x: Float, y: Float): Int = pickedAxis
        override fun setActiveGizmoAxis(axis: Int) = Unit
        override fun computeAxisDragDelta(axis: Int, dx: Float, dy: Float): Float = dx * 0.01f
        override fun pickNodeAt(x: Float, y: Float): String? = null
        override fun orbitCamera(dx: Float, dy: Float) {
            orbitCalls++
            lastOrbitDx = dx
            lastOrbitDy = dy
        }
        override fun panCamera(dx: Float, dy: Float) {
            panCalls++
        }
        override fun zoomCamera(scaleFactor: Float) {
            zoomCalls++
            lastZoomScale = scaleFactor
        }
        override fun getSelectedNodeId(): String? = currentSelectedNodeId
        override fun getInteractionMode(): InteractionMode = currentInteractionMode
        override fun getGizmoTool(): GizmoTool = currentGizmoTool
        override fun getGizmoSensitivity(): Float = 1f
        override fun getOrbitSensitivity(): Float = 1f
        override fun onSelectNode(nodeId: String?) {
            currentSelectedNodeId = nodeId
        }
        override fun onGizmoDrag(axis: Int, delta: Float, tool: GizmoTool) {
            gizmoDragCalls++
            gizmoDragDeltaSum += delta
        }
        override fun onGizmoDragEnd() {
            gizmoDragEndCalls++
        }
        override fun onSculptStroke(nodeId: String, worldHitPos: Vec3) {
            sculptStrokeCalls++
            sculptHits.add(worldHitPos)
        }
        override fun onSculptStrokeBatch(nodeId: String, worldHits: List<Vec3>) {
            sculptBatchCalls++
            sculptStrokeCalls += worldHits.size
            sculptHits.addAll(worldHits)
        }
        override fun onSculptStrokeEnd() {
            sculptStrokeEndCalls++
        }
    }

    @Test
    fun joystickConsumedFingerPlusViewportFingerNeverTriggersPinchZoom() {
        val actions = FakeViewportActions()
        val engine = ViewportPointerEngine(actions, touchSlop = 4f)

        engine.processEvent(
            listOf(
                ViewportPointerSample(
                    id = 1L,
                    x = 100f,
                    y = 900f,
                    pressed = true,
                    changedToDown = true,
                    isConsumed = true
                )
            ),
            eventTimeMs = 100L
        )
        assertEquals(0, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.NONE, engine.mode)

        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 120f, 860f, pressed = true, changedToDown = false, isConsumed = true),
                ViewportPointerSample(2L, 600f, 400f, pressed = true, changedToDown = true, isConsumed = false)
            ),
            eventTimeMs = 120L
        )
        assertEquals(1, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.ORBIT, engine.mode)

        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 140f, 820f, pressed = true, changedToDown = false, isConsumed = true),
                ViewportPointerSample(2L, 650f, 420f, pressed = true, changedToDown = false, isConsumed = false)
            ),
            eventTimeMs = 140L
        )
        assertEquals(1, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.ORBIT, engine.mode)
        assertEquals(1, actions.orbitCalls)
        assertEquals(0, actions.zoomCalls)
        assertEquals(0, actions.panCalls)
    }

    @Test
    fun viewportFingerFirstThenJoystickConsumedFingerStaysInOrbit() {
        val actions = FakeViewportActions()
        val engine = ViewportPointerEngine(actions, touchSlop = 4f)

        engine.processEvent(
            listOf(
                ViewportPointerSample(10L, 500f, 500f, pressed = true, changedToDown = true, isConsumed = false)
            ),
            eventTimeMs = 100L
        )
        assertEquals(1, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.ORBIT, engine.mode)

        engine.processEvent(
            listOf(
                ViewportPointerSample(10L, 530f, 510f, pressed = true, changedToDown = false, isConsumed = false),
                ViewportPointerSample(11L, 90f, 920f, pressed = true, changedToDown = true, isConsumed = true)
            ),
            eventTimeMs = 120L
        )
        assertEquals(1, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.ORBIT, engine.mode)
        assertEquals(0, actions.zoomCalls)
        assertEquals(0, actions.panCalls)
        assertTrue(actions.orbitCalls >= 1)
    }

    @Test
    fun twoUnconsumedViewportFingersTriggerPinchZoomAndSmoothReanchorOnLift() {
        val actions = FakeViewportActions()
        val engine = ViewportPointerEngine(actions, touchSlop = 4f)

        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 400f, 400f, pressed = true, changedToDown = true, isConsumed = false)
            ),
            eventTimeMs = 100L
        )
        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 400f, 400f, pressed = true, changedToDown = false, isConsumed = false),
                ViewportPointerSample(2L, 600f, 400f, pressed = true, changedToDown = true, isConsumed = false)
            ),
            eventTimeMs = 110L
        )
        assertEquals(2, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.TWO_FINGER_NAV, engine.mode)

        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 350f, 400f, pressed = true, changedToDown = false, isConsumed = false),
                ViewportPointerSample(2L, 650f, 400f, pressed = true, changedToDown = false, isConsumed = false)
            ),
            eventTimeMs = 130L
        )
        assertTrue(actions.zoomCalls >= 1)
        assertTrue(actions.lastZoomScale > 1.4f)

        val orbitsBeforeLift = actions.orbitCalls
        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 350f, 400f, pressed = false, changedToDown = false, isConsumed = false),
                ViewportPointerSample(2L, 650f, 400f, pressed = true, changedToDown = false, isConsumed = false)
            ),
            eventTimeMs = 150L
        )
        assertEquals(1, engine.ownedPointerCount)
        assertEquals(ViewportPointerEngine.GestureMode.ORBIT, engine.mode)
        assertEquals(orbitsBeforeLift, actions.orbitCalls)

        engine.processEvent(
            listOf(
                ViewportPointerSample(2L, 660f, 405f, pressed = true, changedToDown = false, isConsumed = false)
            ),
            eventTimeMs = 170L
        )
        assertEquals(orbitsBeforeLift + 1, actions.orbitCalls)
        assertEquals(10f, actions.lastOrbitDx, 0.01f)
        assertEquals(5f, actions.lastOrbitDy, 0.01f)
    }

    @Test
    fun sculptSecondFingerCleanlyEndsSculptStrokeBeforeTwoFingerNav() {
        val actions = FakeViewportActions().apply {
            currentInteractionMode = InteractionMode.SCULPT
            currentSelectedNodeId = "mesh-1"
        }
        val engine = ViewportPointerEngine(actions, touchSlop = 4f)

        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 400f, 400f, pressed = true, changedToDown = true, isConsumed = false)
            ),
            eventTimeMs = 100L
        )
        assertEquals(ViewportPointerEngine.GestureMode.SCULPT, engine.mode)
        assertEquals(0, actions.sculptStrokeCalls)
        assertEquals(0, actions.sculptStrokeEndCalls)

        engine.processEvent(
            listOf(
                ViewportPointerSample(1L, 400f, 400f, pressed = true, changedToDown = false, isConsumed = false),
                ViewportPointerSample(2L, 600f, 400f, pressed = true, changedToDown = true, isConsumed = false)
            ),
            eventTimeMs = 120L
        )
        assertEquals(ViewportPointerEngine.GestureMode.TWO_FINGER_NAV, engine.mode)
        assertEquals(1, actions.sculptBatchCalls)
        assertEquals(1, actions.sculptStrokeCalls)
        assertEquals(1, actions.sculptStrokeEndCalls)
    }


    @Test
    fun scalpStrokeMovesCoalesceUntilFrameFlushAndRemainderFlushesOnRelease() {
        val actions = FakeViewportActions().apply {
            currentInteractionMode = InteractionMode.SCALP
            currentSelectedNodeId = "mesh-1"
        }
        val engine = ViewportPointerEngine(actions, touchSlop = 4f)
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 400f, 400f, pressed = true, changedToDown = true, isConsumed = false)),
            eventTimeMs = 100L
        )
        assertEquals(0, actions.sculptStrokeCalls)
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 410f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 104L
        )
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 420f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 108L
        )
        assertEquals(0, actions.sculptStrokeCalls)
        engine.flushPendingSculptForFrame()
        assertEquals(1, actions.sculptBatchCalls)
        assertEquals(3, actions.sculptStrokeCalls)
        assertEquals(listOf(400f, 410f, 420f), actions.sculptHits.map { it.x })
        engine.flushPendingSculptForFrame()
        assertEquals(1, actions.sculptBatchCalls)
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 430f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 120L
        )
        assertEquals(3, actions.sculptStrokeCalls)
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 440f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 124L
        )
        assertEquals(3, actions.sculptStrokeCalls)
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 440f, 400f, pressed = false, changedToDown = false, isConsumed = false)),
            eventTimeMs = 130L
        )
        assertEquals(2, actions.sculptBatchCalls)
        assertEquals(5, actions.sculptStrokeCalls)
        assertEquals(1, actions.sculptStrokeEndCalls)
    }

    @Test
    fun orbitCameraRejectsNonFiniteInputsAndFramesPortraitAspect() {
        val cam = OrbitCamera()
        val initialYaw = cam.yawDeg
        val initialDist = cam.distance
        val initialTarget = cam.target

        cam.orbit(Float.NaN, Float.POSITIVE_INFINITY)
        cam.pan(Float.NaN, 10f)
        cam.zoom(Float.NaN)
        cam.zoom(-2f)
        cam.moveByJoystick(Float.NaN, 1f, 0f, 0.016f)

        assertEquals(initialYaw, cam.yawDeg, 0.0001f)
        assertEquals(initialDist, cam.distance, 0.0001f)
        assertEquals(initialTarget, cam.target)

        val box = AABB(Vec3(-1f, -1f, -1f), Vec3(1f, 1f, 1f))
        cam.frameAABB(box, aspect = 1.6f)
        val landscapeDist = cam.distance
        cam.frameAABB(box, aspect = 0.5f)
        val portraitDist = cam.distance
        assertTrue(portraitDist > landscapeDist)
    }

    @Test
    fun joystickCameraMathFlyAlongPitchDescendsWhenLookingDown() {
        val delta = JoystickCameraMath.computeMoveDelta(
            yawRad = 0f,
            pitchRad = (30.0 * PI / 180.0).toFloat(),
            forward = 1f,
            strafe = 0f,
            vertical = 0f,
            moveSpeed = 10f,
            dtSec = 1f,
            flyAlongPitch = true
        )
        assertTrue(delta.y < -4.5f)
        assertTrue(delta.z < -8.0f)
    }

    @Test
    fun gizmoDragDeltasCoalesceUntilFrameFlushAndFlushRemainderOnRelease() {
        val actions = FakeViewportActions().apply {
            currentSelectedNodeId = "mesh-1"
            pickedAxis = 0
        }
        val engine = ViewportPointerEngine(actions, touchSlop = 4f)

        engine.processEvent(
            listOf(ViewportPointerSample(1L, 400f, 400f, pressed = true, changedToDown = true, isConsumed = false)),
            eventTimeMs = 100L
        )
        assertEquals(ViewportPointerEngine.GestureMode.GIZMO_DRAG, engine.mode)

        engine.processEvent(
            listOf(ViewportPointerSample(1L, 410f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 104L
        )
        assertEquals(0, actions.gizmoDragCalls)
        engine.flushPendingGizmoDragForFrame()
        assertEquals(1, actions.gizmoDragCalls)
        assertEquals(0.1f, actions.gizmoDragDeltaSum, 0.0001f)
        engine.flushPendingGizmoDragForFrame()
        assertEquals(1, actions.gizmoDragCalls)

        engine.processEvent(
            listOf(ViewportPointerSample(1L, 420f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 108L
        )
        engine.processEvent(
            listOf(ViewportPointerSample(1L, 430f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 112L
        )
        assertEquals(1, actions.gizmoDragCalls)

        engine.processEvent(
            listOf(ViewportPointerSample(1L, 440f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 120L
        )
        assertEquals(1, actions.gizmoDragCalls)
        engine.flushPendingGizmoDragForFrame()
        assertEquals(2, actions.gizmoDragCalls)
        assertEquals(0.4f, actions.gizmoDragDeltaSum, 0.0001f)

        engine.processEvent(
            listOf(ViewportPointerSample(1L, 450f, 400f, pressed = true, changedToDown = false, isConsumed = false)),
            eventTimeMs = 124L
        )
        assertEquals(2, actions.gizmoDragCalls)

        engine.processEvent(
            listOf(ViewportPointerSample(1L, 450f, 400f, pressed = false, changedToDown = false, isConsumed = false)),
            eventTimeMs = 128L
        )
        assertEquals(3, actions.gizmoDragCalls)
        assertEquals(0.5f, actions.gizmoDragDeltaSum, 0.0001f)
        assertEquals(1, actions.gizmoDragEndCalls)
    }
}
