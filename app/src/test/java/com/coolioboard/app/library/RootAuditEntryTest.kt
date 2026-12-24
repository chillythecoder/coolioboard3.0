package com.coolioboard.app.library

import com.coolioboard.app.root.RootAuditEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RootAuditEntryTest {

    @Test
    fun `entries with no undo command are still valid and skippable`() {
        val entry = RootAuditEntry(
            command = "dumpsys audio",
            undoCommand = null,
            succeeded = true,
            output = "ok",
            timestampMillis = 1_700_000_000_000
        )
        assertEquals("dumpsys audio", entry.command)
        assertTrue(entry.undoCommand == null)
    }

    @Test
    fun `grant and revoke pair uses the matching permission string`() {
        val pkg = "com.coolioboard.app.debug"
        val grant = RootAuditEntry(
            command = "pm grant $pkg android.permission.CAPTURE_AUDIO_OUTPUT",
            undoCommand = "pm revoke $pkg android.permission.CAPTURE_AUDIO_OUTPUT",
            succeeded = true,
            output = "",
            timestampMillis = 0
        )
        val grantPermission = grant.command.substringAfterLast(" ")
        val undoPermission = grant.undoCommand!!.substringAfterLast(" ")
        assertEquals(grantPermission, undoPermission)
    }
}
