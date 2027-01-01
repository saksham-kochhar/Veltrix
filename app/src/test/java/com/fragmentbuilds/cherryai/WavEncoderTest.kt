package com.fragmentbuilds.cherryai

import com.fragmentbuilds.cherryai.voice.WavEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WavEncoderTest {
    @Test fun writesPcmWaveHeader() {
        val wav = WavEncoder.encode(shortArrayOf(1, -1))
        assertEquals(48, wav.size) // 44-byte header + 2 samples of 2 bytes
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("fmt ", String(wav, 12, 4))
        assertEquals("data", String(wav, 36, 4))
        assertTrue(wav[40].toInt() == 4)
    }
}
