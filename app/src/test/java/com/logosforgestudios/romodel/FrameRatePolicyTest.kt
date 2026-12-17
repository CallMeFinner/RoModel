package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.render.DisplayModeOption
import com.logosforgestudios.romodel.engine.render.FramePacer
import com.logosforgestudios.romodel.engine.render.FrameRatePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameRatePolicyTest {

    private val modes = listOf(
        DisplayModeOption(1, 1080, 2400, 60f),
        DisplayModeOption(2, 1080, 2400, 90f),
        DisplayModeOption(3, 1080, 2400, 120f),
        DisplayModeOption(4, 720, 1600, 144f)
    )

    @Test
    fun unlimitedSelectsHighestRefreshAtCurrentResolution() {
        val selected = FrameRatePolicy.selectMode(0, modes, 1080, 2400)
        assertEquals(3, selected?.modeId)
        assertEquals(120f, FrameRatePolicy.desiredSurfaceFrameRate(0, modes, 1080, 2400), 0.001f)
    }

    @Test
    fun cappedTargetsSelectCoveringMode() {
        assertEquals(1, FrameRatePolicy.selectMode(60, modes, 1080, 2400)?.modeId)
        assertEquals(2, FrameRatePolicy.selectMode(90, modes, 1080, 2400)?.modeId)
        assertEquals(3, FrameRatePolicy.selectMode(120, modes, 1080, 2400)?.modeId)
        assertEquals(90f, FrameRatePolicy.desiredSurfaceFrameRate(90, modes, 1080, 2400), 0.001f)
    }

    @Test
    fun sixtyHertzPanelStaysAtSixty() {
        val panelModes = listOf(DisplayModeOption(1, 1080, 2400, 60f))
        assertEquals(60f, FrameRatePolicy.desiredSurfaceFrameRate(0, panelModes, 1080, 2400), 0.001f)
        assertEquals(1, FrameRatePolicy.selectMode(0, panelModes, 1080, 2400)?.modeId)
    }

    @Test
    fun missingModesFallBackToMaxRequest() {
        assertEquals(
            FrameRatePolicy.FALLBACK_MAX_REFRESH_RATE,
            FrameRatePolicy.desiredSurfaceFrameRate(0, emptyList(), 1080, 2400),
            0.001f
        )
    }

    @Test
    fun unlimitedPacerNeverSkips() {
        val pacer = FramePacer()
        var rendered = 0
        for (frame in 0 until 240) {
            if (pacer.shouldRender(0, frame * 4_166_667L)) rendered++
        }
        assertEquals(240, rendered)
    }

    @Test
    fun ninetyTargetOn120HzDisplayAveragesNinety() {
        val pacer = FramePacer()
        var rendered = 0
        for (frame in 0 until 120) {
            if (pacer.shouldRender(90, frame * 8_333_333L)) rendered++
        }
        assertTrue("rendered=$rendered", rendered in 88..92)
    }

    @Test
    fun oneTwentyTargetOn120HzDisplayDoesNotHalve() {
        val pacer = FramePacer()
        var rendered = 0
        for (frame in 0 until 120) {
            val jittered = frame * 8_333_333L - if (frame % 3 == 0) 200_000L else 0L
            if (pacer.shouldRender(120, jittered)) rendered++
        }
        assertTrue("rendered=$rendered", rendered >= 118)
    }

    @Test
    fun sixtyTargetOn120HzDisplayAveragesSixty() {
        val pacer = FramePacer()
        var rendered = 0
        for (frame in 0 until 120) {
            if (pacer.shouldRender(60, frame * 8_333_333L)) rendered++
        }
        assertTrue("rendered=$rendered", rendered in 59..61)
    }

    @Test
    fun measuredFpsRoundsInsteadOfTruncating() {
        assertEquals(61, FrameRatePolicy.measuredFps(61, 1_000_000_000L))
        assertEquals(120, FrameRatePolicy.measuredFps(78, 650_000_000L))
        assertEquals(0, FrameRatePolicy.measuredFps(0, 650_000_000L))
    }
}
