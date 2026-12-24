package app.murmur

import app.murmur.ui.clock
import app.murmur.ui.peaks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class WavTest {

    private fun tone(frames: Int, rate: Int = 8000, channels: Int = 1): FloatArray {
        val out = FloatArray(frames * channels)
        for (i in 0 until frames) {
            val v = (0.6 * sin(2 * PI * 440.0 * i / rate)).toFloat()
            for (c in 0 until channels) out[i * channels + c] = v
        }
        return out
    }

    @Test
    fun writesAndReadsBackSixteenBitPcm() {
        val samples = tone(800)
        val bytes = WavFile.toWav16(samples, 8000, 1)
        val wav = WavFile.parse(bytes)
        assertEquals(8000, wav.sampleRate)
        assertEquals(1, wav.channels)
        assertEquals(16, wav.bitsPerSample)
        assertEquals(800, wav.frames())
        assertEquals(0.1, wav.durationSeconds(), 0.0001)
        assertEquals(samples[100], wav.samples[100], 0.001f)
    }

    @Test
    fun stereoStaysInterleaved() {
        val wav = WavFile.parse(WavFile.toWav16(tone(400, channels = 2), 16000, 2))
        assertEquals(2, wav.channels)
        assertEquals(400, wav.frames())
        assertEquals(800, wav.samples.size)
    }

    @Test
    fun sliceKeepsOnlyTheRequestedFrames() {
        val samples = tone(1000)
        val cut = WavFile.slice(samples, 1, 200, 600)
        assertEquals(400, cut.size)
        assertEquals(samples[200], cut[0], 0.0001f)
        assertEquals(samples[599], cut[399], 0.0001f)
    }

    @Test
    fun sliceClampsOutOfRangeValues() {
        val samples = tone(100)
        assertEquals(0, WavFile.slice(samples, 1, -50, -10).size)
        assertEquals(100, WavFile.slice(samples, 1, 0, 9999).size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFilesThatAreNotWav() {
        WavFile.parse(ByteArray(100) { 7 })
    }

    @Test
    fun peaksFollowTheEnvelope() {
        val quiet = FloatArray(1000) { 0.1f }
        val loud = FloatArray(1000) { 0.9f }
        val mixed = quiet + loud
        val p = peaks(mixed, 1, 10)
        assertEquals(10, p.size)
        assertTrue(p[0] < 0.2f)
        assertTrue(p[9] > 0.8f)
    }

    @Test
    fun clockFormatsSeconds() {
        assertEquals("0:03.5", clock(3.5))
        assertEquals("1:05.0", clock(65.0))
    }
}
