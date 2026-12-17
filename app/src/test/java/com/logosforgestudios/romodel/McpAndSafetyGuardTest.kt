package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.mcp.RoModelMcpServer
import com.logosforgestudios.romodel.engine.render.VulkanSafetyGuard
import com.logosforgestudios.romodel.engine.scene.FilamentQuality
import com.logosforgestudios.romodel.engine.scene.FilamentShadowType
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpAndSafetyGuardTest {

    @Test
    fun vulkanSafetyGuardUsesTwoStrikeThreshold() {
        assertFalse(VulkanSafetyGuard.shouldBlacklistForCrashCount(0))
        assertFalse(VulkanSafetyGuard.shouldBlacklistForCrashCount(1))
        assertTrue(VulkanSafetyGuard.shouldBlacklistForCrashCount(2))
        assertTrue(VulkanSafetyGuard.shouldBlacklistForCrashCount(3))
    }

    @Test
    fun adreno6xxClassDetectionCoversBengalAndRejectsNewer() {
        assertTrue(VulkanSafetyGuard.isAdreno6xxClass("qcom", "bengal", "OP5B16L1", "SM6225", "OP5B16L1"))
        assertTrue(VulkanSafetyGuard.isAdreno6xxClass("qcom", "khaje", null, null, null))
        assertTrue(VulkanSafetyGuard.isAdreno6xxClass(null, null, null, "Adreno (TM) 610", null))
        assertFalse(VulkanSafetyGuard.isAdreno6xxClass("qcom", "kalama", null, "SM8550", null))
        assertFalse(VulkanSafetyGuard.isAdreno6xxClass(null, null, null, "Adreno (TM) 730", null))
        assertFalse(VulkanSafetyGuard.isAdreno6xxClass("mt6895", "mt6895", null, null, null))
    }

    @Test
    fun safeModeClassBlacklistsAfterOneInitCrash() {
        assertEquals(1, VulkanSafetyGuard.crashBlacklistThreshold(true))
        assertEquals(2, VulkanSafetyGuard.crashBlacklistThreshold(false))
        assertFalse(VulkanSafetyGuard.shouldBlacklistForCrashCount(0, true))
        assertTrue(VulkanSafetyGuard.shouldBlacklistForCrashCount(1, true))
        assertFalse(VulkanSafetyGuard.shouldBlacklistForCrashCount(1, false))
        assertTrue(VulkanSafetyGuard.shouldBlacklistForCrashCount(2, false))
    }

    @Test
    fun vulkanSafeCopyDisablesBarrierHeavyFeaturesOnly() {
        val safe = PostProcessSettings(
            showSkybox = true,
            bloomEnabled = true,
            ssaoEnabled = true,
            ssrEnabled = true,
            screenSpaceRefraction = true,
            shadowType = FilamentShadowType.PCSS,
            msaaEnabled = true,
            msaaSampleCount = 4,
            taaEnabled = true,
            hdrQuality = FilamentQuality.ULTRA
        ).vulkanSafeCopy()
        assertFalse(safe.showSkybox)
        assertFalse(safe.bloomEnabled)
        assertFalse(safe.ssaoEnabled)
        assertFalse(safe.ssrEnabled)
        assertFalse(safe.screenSpaceRefraction)
        assertEquals(FilamentShadowType.PCF, safe.shadowType)
        assertFalse(safe.msaaEnabled)
        assertEquals(0, safe.msaaSampleCount)
        assertFalse(safe.taaEnabled)
        assertFalse(safe.ditheringEnabled)
        assertFalse(safe.guardBandEnabled)
        assertEquals(FilamentQuality.LOW, safe.hdrQuality)
        assertEquals(FilamentQuality.LOW, safe.colorGradingQuality)
        assertTrue(safe.enabled)
        assertTrue(safe.shadowingEnabled)
        assertTrue(safe.fxaaEnabled)
    }

    @Test
    fun vulkanSwapChainFailureOnlyBlacklistsBeforeHealthyFrames() {
        assertTrue(VulkanSafetyGuard.shouldBlacklistForSwapChainFailure(0))
        assertTrue(VulkanSafetyGuard.shouldBlacklistForSwapChainFailure(VulkanSafetyGuard.HEALTHY_FRAME_COUNT - 1))
        assertFalse(VulkanSafetyGuard.shouldBlacklistForSwapChainFailure(VulkanSafetyGuard.HEALTHY_FRAME_COUNT))
        assertFalse(VulkanSafetyGuard.shouldBlacklistForSwapChainFailure(VulkanSafetyGuard.HEALTHY_FRAME_COUNT + 500))
    }

    @Test
    fun mcpAddObjectTypeValidationRejectsUnknownTypes() {
        assertTrue(RoModelMcpServer.isKnownAddObjectType("cube"))
        assertTrue(RoModelMcpServer.isKnownAddObjectType(" Box "))
        assertTrue(RoModelMcpServer.isKnownAddObjectType("emptygroup"))
        assertTrue(RoModelMcpServer.isKnownAddObjectType("r15rig"))
        assertFalse(RoModelMcpServer.isKnownAddObjectType("not_a_real_type"))
        assertFalse(RoModelMcpServer.isKnownAddObjectType(""))
    }

    @Test
    fun mcpSessionCodeAndUrlNormalizationAreSafe() {
        val code = RoModelMcpServer.generateSessionCode(8)
        assertEquals(8, code.length)
        assertTrue(code.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })

        assertEquals("https://example.com", RoModelMcpServer.normalizeBaseUrl("wss://example.com/"))
        assertEquals("http://localhost:8080", RoModelMcpServer.normalizeBaseUrl("ws://localhost:8080/"))
        assertEquals(
            "https://example.com/mcp/ABC123",
            RoModelMcpServer.buildPublicUrl("https://example.com/", "abc123")
        )
    }
}
