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
    fun exitReasonNamesDistinguishCrashFromUserExit() {
        assertEquals("CRASH_NATIVE", CrashLogFormat.exitReasonName(ApplicationExitInfo.REASON_CRASH_NATIVE))
        assertEquals("CRASH", CrashLogFormat.exitReasonName(ApplicationExitInfo.REASON_CRASH))
        assertEquals("USER_REQUESTED", CrashLogFormat.exitReasonName(ApplicationExitInfo.REASON_USER_REQUESTED))
        assertEquals("REASON_999", CrashLogFormat.exitReasonName(999))
    }
}
