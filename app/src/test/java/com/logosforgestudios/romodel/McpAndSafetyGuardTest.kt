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
