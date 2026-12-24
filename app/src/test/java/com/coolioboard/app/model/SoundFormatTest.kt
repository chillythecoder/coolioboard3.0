package com.coolioboard.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SoundFormatTest {

    @Test
    fun `recognizes mp3 extension case-insensitively`() {
        assertEquals(SoundFormat.MP3, SoundFormat.fromExtension("mp3"))
        assertEquals(SoundFormat.MP3, SoundFormat.fromExtension("MP3"))
    }

    @Test
    fun `recognizes wav extension case-insensitively`() {
        assertEquals(SoundFormat.WAV, SoundFormat.fromExtension("wav"))
        assertEquals(SoundFormat.WAV, SoundFormat.fromExtension("WAV"))
    }

    @Test
    fun `rejects unsupported extensions`() {
        assertNull(SoundFormat.fromExtension("ogg"))
        assertNull(SoundFormat.fromExtension(""))
        assertNull(SoundFormat.fromExtension("mp4"))
    }
}
