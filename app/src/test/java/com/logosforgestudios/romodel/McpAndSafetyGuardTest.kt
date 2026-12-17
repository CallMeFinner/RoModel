package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.mcp.RoModelMcpServer
import com.logosforgestudios.romodel.engine.render.VulkanSafetyGuard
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
