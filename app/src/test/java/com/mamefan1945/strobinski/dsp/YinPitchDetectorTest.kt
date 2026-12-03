package com.mamefan1945.strobinski.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class YinPitchDetectorTest {
    // Match the production analysis stream after 4:1 decimation.
    private val detector = YinPitchDetector(sampleRate = 12_000)

    private fun tone(frequency: Double, harmonics: Boolean = false): FloatArray {
        val n = 4_096
        return FloatArray(n) { i ->
            val t = i.toDouble() / 12_000.0
            val fundamental = sin(2.0 * PI * frequency * t) * if (harmonics) 0.18 else 0.8
            val overtone = if (harmonics) sin(4.0 * PI * frequency * t) * 0.65 + sin(6.0 * PI * frequency * t) * 0.3 else 0.0
            (fundamental + overtone).toFloat()
        }
    }

    @Test fun detectsConcertA() {
        val result = detector.estimate(tone(440.0))
        assertNotNull(result)
        assertEquals(440.0, result!!.frequencyHz, 0.15)
    }

    @Test fun detectsLowBassFundamental() {
        val result = detector.estimate(tone(41.203, harmonics = true))
        assertNotNull(result)
        assertEquals(41.203, result!!.frequencyHz, 0.25)
    }

    @Test fun detectsHarmonicDominantSignalWithoutOctaveError() {
        val result = detector.estimate(tone(110.0, harmonics = true))
        assertNotNull(result)
        assertTrue("Expected fundamental, got ${result!!.frequencyHz}", kotlin.math.abs(result.frequencyHz - 110.0) < 0.5)
    }
}
