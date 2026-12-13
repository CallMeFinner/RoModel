package com.logosforgestudios.romodel.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.logosforgestudios.romodel.engine.math.Vec3
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class JoystickInput(
    val forward: Float = 0f,
    val strafe: Float = 0f,
    val vertical: Float = 0f,
    val isActive: Boolean = false
)

@Composable
fun RobloxJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    knobSize: Dp = 44.dp,
    deadZone: Float = 0.08f,
    showVerticalControls: Boolean = false,
    onInputChanged: (JoystickInput) -> Unit = {},
    onMoveFrame: (forward: Float, strafe: Float, vertical: Float, dtSec: Float) -> Unit
) {
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val outerRadiusPx = with(density) { (size / 2).toPx() }
    val knobRadiusPx = with(density) { (knobSize / 2).toPx() }
    val maxTravelPx = (outerRadiusPx - knobRadiusPx * 0.65f).coerceAtLeast(1f)
    val safeDeadZone = deadZone.coerceIn(0f, 0.95f)

    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var forward by remember { mutableFloatStateOf(0f) }
    var strafe by remember { mutableFloatStateOf(0f) }
    var upHeld by remember { mutableStateOf(false) }
    var downHeld by remember { mutableStateOf(false) }

    val vertical = (if (upHeld) 1f else 0f) + (if (downHeld) -1f else 0f)

    val latestOnMoveFrame by rememberUpdatedState(onMoveFrame)
    val latestOnInputChanged by rememberUpdatedState(onInputChanged)

    val isActive = isDragging || vertical != 0f

    fun resetAll() {
        isDragging = false
        knobOffset = Offset.Zero
        forward = 0f
        strafe = 0f
        upHeld = false
        downHeld = false
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                resetAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            resetAll()
        }
    }

    LaunchedEffect(forward, strafe, vertical, isActive) {
        latestOnInputChanged(
            JoystickInput(
                forward = forward,
                strafe = strafe,
                vertical = vertical,
                isActive = isActive
            )
        )
    }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = now
            if (dtSec > 0f && (forward != 0f || strafe != 0f || vertical != 0f)) {
                latestOnMoveFrame(forward, strafe, vertical, dtSec)
            }
        }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val baseFillColor = surfaceColor.copy(alpha = if (isDragging) 0.72f else 0.56f)
    val ringBorderColor = if (isDragging) accentColor.copy(alpha = 0.90f) else outlineColor.copy(alpha = 0.65f)
    val chevronColor = onSurfaceColor.copy(alpha = if (isDragging) 0.65f else 0.36f)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .pointerInput(maxTravelPx, safeDeadZone) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val center = Offset(this.size.width / 2f, this.size.height / 2f)

                        fun updateFromPointer(pos: Offset) {
                            val dx = pos.x - center.x
                            val dy = pos.y - center.y
                            val dist = hypot(dx, dy)
                            val clampedDist = dist.coerceAtMost(maxTravelPx)
                            val scale = if (dist > 1e-4f) clampedDist / dist else 0f
                            val cx = dx * scale
                            val cy = dy * scale
                            knobOffset = Offset(cx, cy)

                            val normMag = (clampedDist / maxTravelPx).coerceIn(0f, 1f)
                            if (normMag < safeDeadZone) {
                                strafe = 0f
                                forward = 0f
                            } else {
                                val rescaled = (normMag - safeDeadZone) / (1f - safeDeadZone)
                                val dirX = if (dist > 1e-4f) dx / dist else 0f
                                val dirY = if (dist > 1e-4f) dy / dist else 0f
                                strafe = (dirX * rescaled).coerceIn(-1f, 1f)
                                forward = (-dirY * rescaled).coerceIn(-1f, 1f)
                            }
                        }

                        try {
                            isDragging = true
                            down.consume()
                            updateFromPointer(down.position)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    break
                                }
                                change.consume()
                                if (!change.pressed) {
                                    break
                                }
                                updateFromPointer(change.position)
                            }
                        } finally {
                            isDragging = false
                            knobOffset = Offset.Zero
                            forward = 0f
                            strafe = 0f
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerR = this.size.minDimension / 2f - 2.dp.toPx()

                drawCircle(
                    color = baseFillColor,
                    radius = outerR,
                    center = center
                )

                drawCircle(
                    color = ringBorderColor,
                    radius = outerR,
                    center = center,
                    style = Stroke(width = 1.8.dp.toPx())
                )

                drawCircle(
                    color = onSurfaceColor.copy(alpha = 0.12f),
                    radius = outerR * 0.55f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                val arrowDist = outerR * 0.78f
                val arrowSize = 4.5.dp.toPx()
                drawChevron(center + Offset(0f, -arrowDist), arrowSize, 0f, chevronColor)
                drawChevron(center + Offset(0f, arrowDist), arrowSize, 180f, chevronColor)
                drawChevron(center + Offset(-arrowDist, 0f), arrowSize, -90f, chevronColor)
                drawChevron(center + Offset(arrowDist, 0f), arrowSize, 90f, chevronColor)

                val knobCenter = center + knobOffset
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            onSurfaceColor.copy(alpha = if (isDragging) 0.90f else 0.70f),
                            if (isDragging) accentColor.copy(alpha = 0.80f) else outlineColor.copy(alpha = 0.75f)
                        ),
                        center = knobCenter - Offset(knobRadiusPx * 0.2f, knobRadiusPx * 0.2f),
                        radius = knobRadiusPx * 1.25f
                    ),
                    radius = knobRadiusPx,
                    center = knobCenter
                )
                drawCircle(
                    color = if (isDragging) accentColor else onSurfaceColor.copy(alpha = 0.50f),
                    radius = knobRadiusPx,
                    center = knobCenter,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        if (showVerticalControls) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HoldButton(
                    label = "▲",
                    activeColor = accentColor,
                    surfaceColor = surfaceColor,
                    onSurfaceColor = onSurfaceColor,
                    onHoldChange = { held -> upHeld = held }
                )
                HoldButton(
                    label = "▼",
                    activeColor = accentColor,
                    surfaceColor = surfaceColor,
                    onSurfaceColor = onSurfaceColor,
                    onHoldChange = { held -> downHeld = held }
                )
            }
        }
    }
}

@Composable
private fun HoldButton(
    label: String,
    activeColor: Color,
    surfaceColor: Color,
    onSurfaceColor: Color,
    onHoldChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnHoldChange by rememberUpdatedState(onHoldChange)
    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                latestOnHoldChange(false)
            }
        }
    }
    Surface(
        shape = CircleShape,
        color = if (pressed) activeColor.copy(alpha = 0.80f) else surfaceColor.copy(alpha = 0.68f),
        modifier = Modifier
            .size(34.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    try {
                        down.consume()
                        pressed = true
                        latestOnHoldChange(true)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) break
                            change.consume()
                            if (!change.pressed) break
                        }
                    } finally {
                        pressed = false
                        latestOnHoldChange(false)
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(2.dp)) {
            Text(
                text = label,
                color = onSurfaceColor.copy(alpha = if (pressed) 1f else 0.85f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawChevron(
    tip: Offset,
    size: Float,
    angleDeg: Float,
    color: Color
) {
    val rad = Math.toRadians(angleDeg.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()

    fun rot(x: Float, y: Float): Offset = Offset(
        tip.x + x * cosA - y * sinA,
        tip.y + x * sinA + y * cosA
    )

    val p0 = rot(-size, size * 0.85f)
    val p1 = rot(0f, -size * 0.5f)
    val p2 = rot(size, size * 0.85f)

    val path = Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
    }
    drawPath(path = path, color = color, style = Stroke(width = 1.8.dp.toPx()))
}

object JoystickCameraMath {

    fun computeMoveDelta(
        yawRad: Float,
        pitchRad: Float = 0f,
        forward: Float,
        strafe: Float,
        vertical: Float = 0f,
        moveSpeed: Float = 6.0f,
        dtSec: Float,
        flyAlongPitch: Boolean = false
    ): Vec3 {
        if (!yawRad.isFinite() || !pitchRad.isFinite() || !forward.isFinite() ||
            !strafe.isFinite() || !vertical.isFinite() || !moveSpeed.isFinite() ||
            !dtSec.isFinite() || dtSec <= 0f
        ) {
            return Vec3.ZERO
        }
        val cosP = if (flyAlongPitch) cos(pitchRad) else 1f
        val fwdX = -sin(yawRad) * cosP
        val fwdY = if (flyAlongPitch) -sin(pitchRad) else 0f
        val fwdZ = -cos(yawRad) * cosP

        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        val step = moveSpeed * dtSec
        return Vec3(
            x = (fwdX * forward + rightX * strafe) * step,
            y = (fwdY * forward + vertical) * step,
            z = (fwdZ * forward + rightZ * strafe) * step
        )
    }
}
