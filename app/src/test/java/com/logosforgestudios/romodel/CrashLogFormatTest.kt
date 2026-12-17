package com.logosforgestudios.romodel

import android.app.ApplicationExitInfo
import com.logosforgestudios.romodel.engine.io.CrashLogFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogFormatTest {

    @Test
    fun redactRemovesSecrets() {
        val out = CrashLogFormat.redact(
            "Authorization: Bearer abc.def-123 key=sk-1234567890abcdef https://x.test/?session=zzz&token=yyy"
        )
        assertFalse(out.contains("abc.def-123"))
        assertFalse(out.contains("1234567890abcdef"))
        assertFalse(out.contains("zzz"))
        assertFalse(out.contains("yyy"))
        assertTrue(out.contains("[redacted]"))
    }

    @Test
    fun timestampShowsManilaAndUtc() {
        val out = CrashLogFormat.formatTimestamp(0L)
        assertTrue(out.contains("1970-01-01 08:00:00"))
        assertTrue(out.contains("1970-01-01 00:00:00"))
    }

    @Test
    fun exitTraceSummaryExtractsKeyFramesFromBinary() {
        val binary = byteArrayOf(0, 1, 2) +
            "SIGSEGV".toByteArray() + byteArrayOf(0, 16) +
            "SEGV_MAPERR null pointer dereference".toByteArray() + byteArrayOf(1, 2) +
            "FEngine::loop".toByteArray() + byteArrayOf(0) +
            "qglinternal::vkCmdPipelineBarrier".toByteArray() + byteArrayOf(3) +
            "/vendor/lib64/hw/vulkan.adreno.so".toByteArray() + byteArrayOf(0, 0) +
            "random register junk here".toByteArray()
        val out = CrashLogFormat.summarizeExitTrace(binary)
        assertTrue(out.contains("SIGSEGV"))
        assertTrue(out.contains("vkCmdPipelineBarrier"))
        assertTrue(out.contains("vulkan.adreno"))
        assertFalse(out.contains("random register"))
        assertTrue(out.all { it.code in 10..126 })
    }

    @Test
    fun exitReasonNamesDistinguishCrashFromUserExit() {
        assertEquals("CRASH_NATIVE", CrashLogFormat.exitReasonName(ApplicationExitInfo.REASON_CRASH_NATIVE))
        assertEquals("CRASH", CrashLogFormat.exitReasonName(ApplicationExitInfo.REASON_CRASH))
        assertEquals("USER_REQUESTED", CrashLogFormat.exitReasonName(ApplicationExitInfo.REASON_USER_REQUESTED))
        assertEquals("REASON_999", CrashLogFormat.exitReasonName(999))
    }
}
